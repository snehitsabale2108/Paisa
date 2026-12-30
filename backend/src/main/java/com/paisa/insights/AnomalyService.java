package com.paisa.insights;

import com.paisa.categories.Category;
import com.paisa.categories.CategoryService;
import com.paisa.common.ApiException;
import com.paisa.common.Dates;
import com.paisa.common.Money;
import com.paisa.ml.MlClient;
import com.paisa.notifications.NotificationService;
import com.paisa.transactions.Transaction;
import com.paisa.transactions.TransactionRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

/** Flags payments that look like a duplicate or are much larger than usual, always with the reason. */
@Service
public class AnomalyService {

    private static final int SHOW_DAYS = 60;

    private final AnomalyRepository anomalies;
    private final TransactionRepository transactions;
    private final CategoryService categories;
    private final MlClient ml;
    private final NotificationService notifications;

    public AnomalyService(AnomalyRepository anomalies, TransactionRepository transactions, CategoryService categories,
                          MlClient ml, NotificationService notifications) {
        this.anomalies = anomalies;
        this.transactions = transactions;
        this.categories = categories;
        this.ml = ml;
        this.notifications = notifications;
    }

    public record AnomalyView(Long id, String kind, String reason, Transaction transaction) {
    }

    public List<AnomalyView> open(Long userId) {
        List<AnomalyView> out = new ArrayList<>();
        for (Anomaly a : anomalies.findByUserIdAndStatusOrderByIdDesc(userId, "OPEN")) {
            transactions.findByIdAndUserId(a.getTransactionId(), userId)
                    .ifPresent(t -> out.add(new AnomalyView(a.getId(), a.getKind(), a.getReason(), t)));
        }
        return out;
    }

    /** OK means "this is fine". PROBLEM keeps it marked for the person to follow up. */
    public void answer(Long userId, Long id, String status) {
        Anomaly a = anomalies.findByIdAndUserId(id, userId).orElseThrow(() -> ApiException.notFound("The alert"));
        a.setStatus(status);
        anomalies.save(a);
    }

    /** Same amount to the same merchant within a day of each other. */
    public void checkDuplicate(Transaction t) {
        if (t.getMerchant() == null || t.getAmount().compareTo(BigDecimal.valueOf(50)) < 0) {
            return; // two small bus tickets on one day are normal
        }
        List<Transaction> near = transactions.findByUserIdAndTypeAndTxnDateBetweenOrderByTxnDateDescIdDesc(
                t.getUserId(), "EXPENSE", t.getTxnDate().minusDays(1), t.getTxnDate().plusDays(1));
        for (Transaction other : near) {
            if (!other.getId().equals(t.getId()) && other.getAmount().compareTo(t.getAmount()) == 0
                    && t.getMerchant().equalsIgnoreCase(other.getMerchant())) {
                String when = other.getTxnDate().equals(t.getTxnDate()) ? "on the same day" : "a day apart";
                if (save(t, "DUPLICATE", 0.9, Money.text(t.getAmount()) + " was paid to " + t.getMerchant() + " twice, " + when + ".")) {
                    notifications.add(t.getUserId(), "ALERT", "Possible duplicate: " + Money.text(t.getAmount()) + " to "
                            + t.getMerchant() + ".", "/insights", "dup:" + t.getId());
                }
                return;
            }
        }
    }

    @Async
    public void scanLater(Long userId) {
        scan(userId);
    }

    /** Compares the last 60 days with a year of history. Returns how many new alerts were found, or -1 if the ML service is off. */
    public int scan(Long userId) {
        LocalDate today = Dates.today();
        Map<Long, Category> names = categories.byId(userId);
        List<Transaction> year = transactions.findByUserIdAndTypeAndTxnDateBetweenOrderByTxnDateDescIdDesc(
                userId, "EXPENSE", today.minusYears(1), today);
        Map<Long, Transaction> byId = new HashMap<>();
        List<MlClient.Row> rows = new ArrayList<>();
        for (Transaction t : year) {
            Category c = names.get(t.getCategoryId());
            if (c != null) {
                byId.put(t.getId(), t);
                rows.add(new MlClient.Row(t.getId(), c.getName(), t.getMerchant(), t.getAmount().doubleValue(), t.getTxnDate().toString()));
            }
        }
        if (rows.isEmpty()) {
            return 0;
        }
        Optional<MlClient.Hits> found = ml.anomalies(rows);
        if (found.isEmpty()) {
            return -1;
        }
        Set<String> known = new HashSet<>();
        anomalies.findByUserId(userId).forEach(a -> known.add(a.getTransactionId() + a.getKind()));
        int added = 0;
        for (MlClient.Hit h : found.get().results()) {
            Transaction t = byId.get(h.id());
            if (t == null || t.getTxnDate().isBefore(today.minusDays(SHOW_DAYS)) || known.contains(t.getId() + "UNUSUAL")) {
                continue;
            }
            if (save(t, "UNUSUAL", h.score(), h.reason())) {
                added++;
            }
        }
        if (added > 0) {
            notifications.add(userId, "ALERT", added == 1 ? "One payment looks unusual. Have a look."
                    : added + " payments look unusual. Have a look.", "/insights", "scan:" + today);
        }
        return added;
    }

    private boolean save(Transaction t, String kind, double score, String reason) {
        if (anomalies.existsByTransactionIdAndKind(t.getId(), kind)) {
            return false;
        }
        Anomaly a = new Anomaly();
        a.setUserId(t.getUserId());
        a.setTransactionId(t.getId());
        a.setKind(kind);
        a.setScore(BigDecimal.valueOf(Math.min(1, score)));
        a.setReason(reason);
        anomalies.save(a);
        return true;
    }
}
