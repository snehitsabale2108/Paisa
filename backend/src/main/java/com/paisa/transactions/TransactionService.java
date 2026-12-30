package com.paisa.transactions;

import com.paisa.accounts.AccountService;
import com.paisa.budgets.BudgetService;
import com.paisa.categories.CategoryService;
import com.paisa.common.ApiException;
import com.paisa.common.Dates;
import com.paisa.insights.AnomalyService;
import com.paisa.ml.MlClient;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TransactionService {

    private static final LocalDate START = LocalDate.of(1970, 1, 1);
    private static final LocalDate END = LocalDate.of(2999, 12, 31);

    private final TransactionRepository transactions;
    private final AccountService accounts;
    private final CategoryService categories;
    private final Categorizer categorizer;
    private final BudgetService budgets;
    private final AnomalyService anomalies;

    public TransactionService(TransactionRepository transactions, AccountService accounts, CategoryService categories,
                              Categorizer categorizer, BudgetService budgets, AnomalyService anomalies) {
        this.transactions = transactions;
        this.accounts = accounts;
        this.categories = categories;
        this.categorizer = categorizer;
        this.budgets = budgets;
        this.anomalies = anomalies;
    }

    public record Filter(String q, String type, Long accountId, Long categoryId, LocalDate from, LocalDate to) {

        Filter clean() {
            return new Filter(q == null ? "" : q.trim(), type == null ? "" : type, accountId == null ? 0L : accountId,
                    categoryId == null ? 0L : categoryId, from == null ? START : from, to == null ? END : to);
        }
    }

    public record TransactionPage(List<Transaction> items, long total, BigDecimal moneyIn, BigDecimal moneyOut, int page, int size) {
    }

    public TransactionPage search(Long userId, Filter filter, int page, int size) {
        Filter f = filter.clean();
        long total = 0;
        BigDecimal in = BigDecimal.ZERO;
        BigDecimal out = BigDecimal.ZERO;
        for (TransactionRepository.TypeTotal t : transactions.searchTotals(userId, f.from(), f.to(), f.type(), f.accountId(),
                f.categoryId(), f.q())) {
            total += t.getEntries();
            if ("INCOME".equals(t.getType())) {
                in = t.getTotal();
            } else if ("EXPENSE".equals(t.getType())) {
                out = t.getTotal();
            }
        }
        return new TransactionPage(all(userId, f, size, page * size), total, in, out, page, size);
    }

    private List<Transaction> all(Long userId, Filter f, int size, int skip) {
        return transactions.search(userId, f.from(), f.to(), f.type(), f.accountId(), f.categoryId(), f.q(), size, skip);
    }

    public List<Transaction> export(Long userId, Filter filter) {
        return all(userId, filter.clean(), 50_000, 0);
    }

    public Transaction owned(Long id, Long userId) {
        return transactions.findByIdAndUserId(id, userId).orElseThrow(() -> ApiException.notFound("The transaction"));
    }

    @Transactional
    public Transaction create(Long userId, TransactionInput in, String source) {
        Transaction t = new Transaction();
        t.setUserId(userId);
        t.setSource(source);
        fill(t, in, userId);
        if (t.getCategoryId() == null && !"TRANSFER".equals(t.getType())) {
            categorizer.suggestOne(userId, text(t), t.getType()).ifPresent(s -> {
                t.setCategoryId(s.categoryId());
                t.setCategorySource("AI");
            });
        }
        Transaction saved = transactions.save(t);
        if (in.suggestedCategoryId() != null) {
            categorizer.learn(userId, saved.getId(), text(saved), in.suggestedCategoryId(), saved.getCategoryId());
        }
        afterChange(saved);
        return saved;
    }

    @Transactional
    public Transaction update(Long userId, Long id, TransactionInput in) {
        Transaction t = owned(id, userId);
        Long before = t.getCategoryId();
        fill(t, in, userId);
        Transaction saved = transactions.save(t);
        if (!"TRANSFER".equals(saved.getType())) {
            categorizer.learn(userId, saved.getId(), text(saved), before, saved.getCategoryId());
        }
        afterChange(saved);
        return saved;
    }

    public void delete(Long userId, Long id) {
        transactions.deleteById(owned(id, userId).getId());
    }

    /** Sorts everything that was added while the ML service was off. */
    @Transactional
    public int categorizePending(Long userId) {
        List<Transaction> waiting = transactions.findByUserIdAndCategoryIdIsNullAndTypeNotOrderByIdDesc(userId, "TRANSFER");
        if (waiting.isEmpty()) {
            return 0;
        }
        List<MlClient.Item> items = waiting.stream().map(t -> new MlClient.Item(text(t), t.getType())).toList();
        List<Categorizer.Suggestion> found = categorizer.suggest(userId, items)
                .orElseThrow(() -> new ApiException(503, "The smart service is not running. Start the ml-service and try again."));
        List<Transaction> changed = new ArrayList<>();
        for (int i = 0; i < waiting.size(); i++) {
            if (found.get(i).categoryId() != null) {
                waiting.get(i).setCategoryId(found.get(i).categoryId());
                waiting.get(i).setCategorySource("AI");
                changed.add(waiting.get(i));
            }
        }
        transactions.saveAll(changed);
        return changed.size();
    }

    public Optional<Categorizer.Suggestion> suggest(Long userId, String text, String type) {
        return categorizer.suggestOne(userId, text, type);
    }

    private void fill(Transaction t, TransactionInput in, Long userId) {
        if (in.txnDate().isAfter(Dates.today().plusDays(1))) {
            throw ApiException.badRequest("The date is in the future. Add upcoming payments under Bills.");
        }
        accounts.owned(in.accountId(), userId);
        t.setType(in.type());
        t.setAmount(in.amount());
        t.setTxnDate(in.txnDate());
        t.setAccountId(in.accountId());
        t.setMerchant(blankToNull(in.merchant()));
        t.setNote(blankToNull(in.note()));
        t.setTags(blankToNull(in.tags()));
        if (in.receiptFile() != null) {
            t.setReceiptFile(in.receiptFile());
        }
        if ("TRANSFER".equals(in.type())) {
            accounts.owned(in.toAccountId(), userId);
            if (in.toAccountId().equals(in.accountId())) {
                throw ApiException.badRequest("Choose two different accounts.");
            }
            t.setToAccountId(in.toAccountId());
            t.setCategoryId(null);
            t.setCategorySource(null);
            return;
        }
        t.setToAccountId(null);
        if (in.categoryId() != null) {
            categories.usable(in.categoryId(), userId, in.type());
            if (!in.categoryId().equals(t.getCategoryId())) {
                t.setCategorySource(in.categoryId().equals(in.suggestedCategoryId()) ? "AI" : "USER");
            }
        }
        t.setCategoryId(in.categoryId());
    }

    private void afterChange(Transaction t) {
        if ("EXPENSE".equals(t.getType())) {
            budgets.checkAlert(t.getUserId(), t.getCategoryId(), t.getTxnDate());
            anomalies.checkDuplicate(t);
        }
    }

    public static String text(Transaction t) {
        String merchant = t.getMerchant() == null ? "" : t.getMerchant();
        String note = t.getNote() == null ? "" : t.getNote();
        return (merchant.isBlank() ? note : merchant).trim();
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
