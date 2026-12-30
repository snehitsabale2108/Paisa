package com.paisa.investments;

import com.paisa.accounts.AccountService;
import com.paisa.common.ApiException;
import com.paisa.common.Dates;
import com.paisa.common.Money;
import com.paisa.debts.Debt;
import com.paisa.debts.DebtRepository;
import com.paisa.transactions.Transaction;
import com.paisa.transactions.TransactionRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Money put into an investment is stored as a TRANSFER without a second account. It leaves the bank balance but is never
 * counted as spending. Money taken out is the same thing with a negative amount.
 */
@Service
public class InvestmentService {

    private final InvestmentRepository investments;
    private final TransactionRepository transactions;
    private final AccountService accounts;
    private final DebtRepository debts;

    public InvestmentService(InvestmentRepository investments, TransactionRepository transactions, AccountService accounts,
                             DebtRepository debts) {
        this.investments = investments;
        this.transactions = transactions;
        this.accounts = accounts;
        this.debts = debts;
    }

    public record Holding(Long id, String name, String type, BigDecimal invested, BigDecimal value, BigDecimal gain,
                          BigDecimal gainPercent, LocalDate valueDate, BigDecimal sipAmount, LocalDate sipNext, Long accountId) {
    }

    public record Overview(BigDecimal invested, BigDecimal value, BigDecimal gain, BigDecimal gainPercent, BigDecimal accounts,
                           BigDecimal cards, BigDecimal loans, BigDecimal netWorth, List<Holding> holdings, List<Transaction> moves) {
    }

    public Overview overview(Long userId) {
        List<Holding> list = investments.findByUserIdOrderByCurrentValueDesc(userId).stream().map(InvestmentService::view).toList();
        BigDecimal invested = list.stream().map(Holding::invested).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal value = list.stream().map(Holding::value).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal cash = accounts.available(userId);
        BigDecimal cards = accounts.list(userId).stream().filter(a -> "CREDIT_CARD".equals(a.type()))
                .map(AccountService.AccountView::balance).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal loans = debts.findByUserIdOrderByIdAsc(userId).stream().map(Debt::getBalance).reduce(BigDecimal.ZERO, BigDecimal::add);
        return new Overview(invested, value, value.subtract(invested), InvestmentMath.gainPercent(invested, value), cash, cards, loans,
                cash.add(cards).add(value).subtract(loans), list,
                transactions.findTop8ByUserIdAndInvestmentIdIsNotNullOrderByTxnDateDescIdDesc(userId));
    }

    public static Holding view(Investment i) {
        return new Holding(i.getId(), i.getName(), i.getType(), i.getInvestedAmount(), i.getCurrentValue(),
                i.getCurrentValue().subtract(i.getInvestedAmount()), InvestmentMath.gainPercent(i.getInvestedAmount(), i.getCurrentValue()),
                i.getValueDate(), i.getSipAmount(), i.getSipNext(), i.getAccountId());
    }

    public Investment owned(Long userId, Long id) {
        return investments.findByIdAndUserId(id, userId).orElseThrow(() -> ApiException.notFound("The investment"));
    }

    /** Adds money, or takes it out when the amount is negative. Without an account only the investment changes. */
    @Transactional
    public Holding move(Long userId, Long id, BigDecimal amount, Long accountId, LocalDate date, String source) {
        Investment i = owned(userId, id);
        if (amount.signum() == 0) {
            throw ApiException.badRequest("Enter an amount above zero.");
        }
        if (date.isAfter(Dates.today())) {
            throw ApiException.badRequest("Choose today or an earlier date.");
        }
        if (amount.signum() > 0) {
            i.setInvestedAmount(i.getInvestedAmount().add(amount));
        } else {
            BigDecimal out = amount.negate();
            if (out.compareTo(i.getCurrentValue()) > 0) {
                throw ApiException.badRequest("You can take out at most " + Money.text(i.getCurrentValue()) + ".");
            }
            i.setInvestedAmount(InvestmentMath.investedAfterTakingOut(i.getInvestedAmount(), i.getCurrentValue(), out));
        }
        i.setCurrentValue(i.getCurrentValue().add(amount));
        if (accountId != null) {
            accounts.owned(accountId, userId);
            Transaction t = new Transaction();
            t.setUserId(userId);
            t.setAccountId(accountId);
            t.setInvestmentId(id);
            t.setType("TRANSFER");
            t.setAmount(amount);
            t.setMerchant(i.getName());
            t.setTxnDate(date);
            t.setSource(source);
            transactions.save(t);
        }
        return view(investments.save(i));
    }

    /** Records this month's SIP and moves the reminder to the next month. */
    @Transactional
    public Holding paySip(Long userId, Long id) {
        Investment i = owned(userId, id);
        if (i.getSipAmount() == null || i.getSipNext() == null) {
            throw ApiException.badRequest("This investment has no SIP.");
        }
        Long account = i.getAccountId() != null ? i.getAccountId() : accounts.list(userId).getFirst().id();
        YearMonth month = YearMonth.from(i.getSipNext());
        do {
            month = month.plusMonths(1);
        } while (InvestmentMath.sipDate(month, i.getSipDay()).isBefore(Dates.today()));
        i.setSipNext(InvestmentMath.sipDate(month, i.getSipDay()));
        investments.save(i);
        return move(userId, id, i.getSipAmount(), account, Dates.today(), "SIP");
    }

    /** Takes back money that was added by mistake: the account gets it back and the investment shrinks again. */
    @Transactional
    public void undo(Long userId, Long transactionId) {
        Transaction t = transactions.findByIdAndUserId(transactionId, userId).orElseThrow(() -> ApiException.notFound("The payment"));
        if (t.getInvestmentId() == null || t.getAmount().signum() < 0) {
            throw ApiException.badRequest("Only money you added can be undone.");
        }
        Investment i = owned(userId, t.getInvestmentId());
        i.setInvestedAmount(i.getInvestedAmount().subtract(t.getAmount()).max(BigDecimal.ZERO));
        i.setCurrentValue(i.getCurrentValue().subtract(t.getAmount()).max(BigDecimal.ZERO));
        if ("SIP".equals(t.getSource()) && i.getSipNext() != null) {
            i.setSipNext(InvestmentMath.sipDate(YearMonth.from(i.getSipNext()).minusMonths(1), i.getSipDay()));
        }
        investments.save(i);
        transactions.deleteById(t.getId());
    }

    /** SIPs that still have to be paid up to this date. */
    public BigDecimal sipDueUntil(Long userId, LocalDate end) {
        return investments.findByUserIdAndSipNextLessThanEqual(userId, end).stream().map(Investment::getSipAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** Money moved from accounts into investments between two dates. */
    public BigDecimal investedBetween(Long userId, LocalDate from, LocalDate to) {
        return transactions.findByUserIdAndTypeAndTxnDateBetweenOrderByTxnDateDescIdDesc(userId, "TRANSFER", from, to).stream()
                .filter(t -> t.getToAccountId() == null).map(Transaction::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add)
                .max(BigDecimal.ZERO);
    }
}
