package com.paisa.notifications;

import com.paisa.bills.RecurringPayment;
import com.paisa.bills.RecurringPaymentRepository;
import com.paisa.common.Dates;
import com.paisa.common.MailService;
import com.paisa.common.Money;
import com.paisa.user.User;
import com.paisa.user.UserRepository;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

/** Tells people about bills that are due within three days, in the app and by email. */
@Service
public class ReminderService {

    private static final int DAYS_BEFORE = 3;

    private final RecurringPaymentRepository bills;
    private final NotificationService notifications;
    private final UserRepository users;
    private final MailService mail;

    public ReminderService(RecurringPaymentRepository bills, NotificationService notifications, UserRepository users, MailService mail) {
        this.bills = bills;
        this.notifications = notifications;
        this.users = users;
        this.mail = mail;
    }

    @Scheduled(cron = "0 0 8 * * *", zone = "Asia/Kolkata")
    public void everyMorning() {
        LocalDate today = Dates.today();
        Map<Long, List<RecurringPayment>> due = bills.findByActiveTrueAndNextDueBetween(today, today.plusDays(DAYS_BEFORE)).stream()
                .collect(Collectors.groupingBy(RecurringPayment::getUserId));
        due.forEach((userId, list) -> {
            List<String> fresh = notify(userId, list);
            User u = users.findById(userId).orElse(null);
            if (u != null && u.isEmailReminders() && mail.enabled() && !fresh.isEmpty()) {
                mail.send(u.getEmail(), "Bills due soon", "Hello " + u.getName() + ",\n\n" + String.join("\n", fresh)
                        + "\n\nOpen Paisa to mark them as paid. You can turn these emails off in Settings.");
            }
        });
    }

    public void remind(Long userId) {
        LocalDate end = Dates.today().plusDays(DAYS_BEFORE);
        notify(userId, bills.findByUserIdAndActiveTrueAndNextDueLessThanEqualOrderByNextDueAsc(userId, end));
    }

    private List<String> notify(Long userId, List<RecurringPayment> list) {
        List<String> fresh = new ArrayList<>();
        for (RecurringPayment b : list) {
            boolean late = b.getNextDue().isBefore(Dates.today());
            String message = b.getMerchant() + ": " + Money.text(b.getAmount()) + (late ? " was due on " : " is due on ")
                    + Dates.day(b.getNextDue()) + ".";
            if (notifications.add(userId, "BILL", message, "/bills", "bill:" + b.getId() + ":" + b.getNextDue() + (late ? ":late" : ""))) {
                fresh.add(message);
            }
        }
        return fresh;
    }
}
