package com.paisa.bills;

import com.paisa.accounts.AccountRepository;
import com.paisa.common.ApiException;
import com.paisa.common.Dates;
import com.paisa.transactions.Transaction;
import com.paisa.transactions.TransactionInput;
import com.paisa.transactions.TransactionRepository;
import com.paisa.transactions.TransactionService;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BillService {

    private final RecurringPaymentRepository bills;
    private final TransactionRepository transactions;
    private final TransactionService transactionService;
    private final AccountRepository accounts;

    public BillService(RecurringPaymentRepository bills, TransactionRepository transactions,
                       TransactionService transactionService, AccountRepository accounts) {
        this.bills = bills;
        this.transactions = transactions;
        this.transactionService = transactionService;
        this.accounts = accounts;
    }

    public RecurringPayment owned(Long userId, Long id) {
        return bills.findByIdAndUserId(id, userId).orElseThrow(() -> ApiException.notFound("The bill"));
    }

    /** Looks through the last 13 months for payments that repeat, and adds the ones not on the list yet. */
    @Transactional
    public int detect(Long userId) {
        LocalDate today = Dates.today();
        List<RecurringDetector.Payment> payments = transactions
                .findByUserIdAndTypeAndTxnDateBetweenOrderByTxnDateDescIdDesc(userId, "EXPENSE", today.minusMonths(13), today).stream()
                .map(t -> new RecurringDetector.Payment(t.getMerchant(), t.getAmount(), t.getTxnDate(), t.getCategoryId(), t.getAccountId()))
                .toList();
        List<RecurringPayment> known = bills.findByUserIdOrderByNextDueAsc(userId);
        int added = 0;
        for (RecurringDetector.Found f : RecurringDetector.find(payments, today)) {
            if (known.stream().anyMatch(k -> k.getMerchant().equalsIgnoreCase(f.merchant()))) {
                continue;
            }
            RecurringPayment r = new RecurringPayment();
            r.setUserId(userId);
            r.setMerchant(f.merchant());
            r.setAmount(f.amount());
            r.setFrequency(f.frequency().name());
            r.setNextDue(f.nextDue());
            r.setCategoryId(f.categoryId());
            r.setAccountId(f.accountId());
            r.setDetected(true);
            bills.save(r);
            added++;
        }
        return added;
    }

    /** Records the payment as a transaction and moves the bill to its next date. */
    @Transactional
    public Transaction pay(Long userId, Long id) {
        RecurringPayment bill = owned(userId, id);
        Long accountId = bill.getAccountId() != null ? bill.getAccountId()
                : accounts.findByUserIdOrderByIdAsc(userId).getFirst().getId();
        Transaction t = transactionService.create(userId, new TransactionInput("EXPENSE", bill.getAmount(), Dates.today(), accountId,
                null, bill.getCategoryId(), null, bill.getMerchant(), null, null, null), "BILL");
        LocalDate next = bill.getNextDue();
        do {
            next = Frequency.valueOf(bill.getFrequency()).next(next);
        } while (next.isBefore(Dates.today()));
        bill.setNextDue(next);
        bills.save(bill);
        return t;
    }

    /** Active bills due from now to the end of the month, including late ones. */
    public BigDecimal dueUntil(Long userId, LocalDate end) {
        BigDecimal sum = BigDecimal.ZERO;
        for (RecurringPayment b : bills.findByUserIdAndActiveTrueAndNextDueLessThanEqualOrderByNextDueAsc(userId, end)) {
            LocalDate due = b.getNextDue();
            while (!due.isAfter(end)) { // a weekly payment can fall due more than once
                sum = sum.add(b.getAmount());
                due = Frequency.valueOf(b.getFrequency()).next(due);
            }
        }
        return sum;
    }

    public BigDecimal perMonth(Long userId) {
        return bills.findByUserIdOrderByNextDueAsc(userId).stream().filter(RecurringPayment::isActive)
                .map(b -> b.getAmount().multiply(BigDecimal.valueOf(Frequency.valueOf(b.getFrequency()).perMonth())))
                .reduce(BigDecimal.ZERO, BigDecimal::add).setScale(0, RoundingMode.HALF_UP);
    }
}
