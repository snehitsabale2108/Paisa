package com.paisa.imports;

import com.paisa.accounts.AccountService;
import com.paisa.bills.BillService;
import com.paisa.categories.CategoryService;
import com.paisa.common.AuditService;
import com.paisa.common.Dates;
import com.paisa.insights.AnomalyService;
import com.paisa.ml.MlClient;
import com.paisa.transactions.Categorizer;
import com.paisa.transactions.Transaction;
import com.paisa.transactions.TransactionRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ImportService {

    private final MlClient ml;
    private final AccountService accounts;
    private final CategoryService categories;
    private final Categorizer categorizer;
    private final TransactionRepository transactions;
    private final AnomalyService anomalies;
    private final BillService bills;
    private final AuditService audit;

    public ImportService(MlClient ml, AccountService accounts, CategoryService categories, Categorizer categorizer,
                         TransactionRepository transactions, AnomalyService anomalies, BillService bills, AuditService audit) {
        this.ml = ml;
        this.accounts = accounts;
        this.categories = categories;
        this.categorizer = categorizer;
        this.transactions = transactions;
        this.anomalies = anomalies;
        this.bills = bills;
        this.audit = audit;
    }

    public record PreviewRow(LocalDate date, String type, BigDecimal amount, String merchant, String note, Long categoryId, boolean alreadyAdded) {
    }

    public List<PreviewRow> preview(Long userId, Long accountId, String filename, byte[] data, String password) {
        accounts.owned(accountId, userId);
        List<MlClient.StatementRow> rows = ml.statement(filename, data, password).rows();
        List<Categorizer.Suggestion> guesses = categorizer.suggest(userId,
                rows.stream().map(r -> new MlClient.Item(r.merchant() + " " + r.note(), r.type())).toList()).orElse(List.of());

        LocalDate from = rows.stream().map(r -> LocalDate.parse(r.date())).min(LocalDate::compareTo).orElse(Dates.today());
        LocalDate to = rows.stream().map(r -> LocalDate.parse(r.date())).max(LocalDate::compareTo).orElse(Dates.today());
        // Counting matters: two equal payments on one day are only "already added" when both are in the app.
        Map<String, Integer> existing = new HashMap<>();
        for (Transaction t : transactions.findByUserIdAndTxnDateBetweenOrderByTxnDateDescIdDesc(userId, from, to)) {
            if (t.getAccountId().equals(accountId)) {
                existing.merge(key(t.getTxnDate(), t.getType(), t.getAmount()), 1, Integer::sum);
            }
        }
        List<PreviewRow> out = new ArrayList<>();
        for (int i = 0; i < rows.size(); i++) {
            MlClient.StatementRow r = rows.get(i);
            BigDecimal amount = BigDecimal.valueOf(r.amount()).setScale(2, RoundingMode.HALF_UP);
            LocalDate date = LocalDate.parse(r.date());
            String key = key(date, r.type(), amount);
            boolean already = existing.getOrDefault(key, 0) > 0;
            if (already) {
                existing.merge(key, -1, Integer::sum);
            }
            out.add(new PreviewRow(date, r.type(), amount, r.merchant(), r.note(), guesses.isEmpty() ? null : guesses.get(i).categoryId(), already));
        }
        return out;
    }

    @Transactional
    public int save(Long userId, ImportController.SaveInput in) {
        accounts.owned(in.accountId(), userId);
        var allowed = categories.byId(userId);
        List<Transaction> list = new ArrayList<>();
        for (ImportController.RowInput r : in.rows()) {
            Transaction t = new Transaction();
            t.setUserId(userId);
            t.setAccountId(in.accountId());
            t.setType(r.type());
            t.setAmount(r.amount());
            t.setTxnDate(r.date());
            t.setMerchant(r.merchant() == null || r.merchant().isBlank() ? null : r.merchant().trim());
            t.setNote(r.note());
            t.setSource("IMPORT");
            var c = r.categoryId() == null ? null : allowed.get(r.categoryId());
            if (c != null && c.getType().equals(r.type())) {
                t.setCategoryId(c.getId());
                t.setCategorySource(c.getId().equals(r.suggestedCategoryId()) ? "AI" : "USER");
            }
            list.add(t);
        }
        List<Transaction> saved = transactions.saveAll(list);
        for (int i = 0; i < saved.size(); i++) {
            Transaction t = saved.get(i);
            Long guess = in.rows().get(i).suggestedCategoryId();
            if (guess != null && allowed.containsKey(guess) && "USER".equals(t.getCategorySource())) {
                categorizer.learn(userId, t.getId(), t.getMerchant(), guess, t.getCategoryId());
            }
        }
        audit.record(userId, "STATEMENT_IMPORTED");
        return saved.size();
    }

    /** Runs after the import is stored: finds repeating bills now and looks for unusual payments in the background. */
    public void afterImport(Long userId) {
        bills.detect(userId);
        anomalies.scanLater(userId);
    }

    private static String key(LocalDate date, String type, BigDecimal amount) {
        return date + type + amount.setScale(2, RoundingMode.HALF_UP);
    }
}
