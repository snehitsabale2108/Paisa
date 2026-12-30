package com.paisa.investments;

import com.paisa.common.Dates;
import com.paisa.common.MailService;
import com.paisa.common.Money;
import com.paisa.notifications.NotificationService;
import com.paisa.user.UserRepository;
import java.time.LocalDate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

/** Reminds people about a SIP three days before it is due, in the app and by email. */
@Service
public class SipReminder {

    private static final int DAYS_BEFORE = 3;

    private final InvestmentRepository investments;
    private final NotificationService notifications;
    private final UserRepository users;
    private final MailService mail;

    public SipReminder(InvestmentRepository investments, NotificationService notifications, UserRepository users, MailService mail) {
        this.investments = investments;
        this.notifications = notifications;
        this.users = users;
        this.mail = mail;
    }

    @Scheduled(cron = "0 5 8 * * *", zone = "Asia/Kolkata")
    public void everyMorning() {
        LocalDate today = Dates.today();
        for (Investment i : investments.findBySipNextBetween(today, today.plusDays(DAYS_BEFORE))) {
            if (notify(i) && mail.enabled()) {
                users.findById(i.getUserId()).filter(u -> u.isEmailReminders()).ifPresent(u -> mail.send(u.getEmail(), "SIP due soon",
                        "Hello " + u.getName() + ",\n\n" + text(i) + "\n\nKeep enough money in your account."));
            }
        }
    }

    public void remind(Long userId) {
        investments.findByUserIdAndSipNextLessThanEqual(userId, Dates.today().plusDays(DAYS_BEFORE)).forEach(this::notify);
    }

    private boolean notify(Investment i) {
        return notifications.add(i.getUserId(), "SIP", text(i), "/investments", "sip:" + i.getId() + ":" + i.getSipNext());
    }

    private static String text(Investment i) {
        return "SIP for " + i.getName() + ": " + Money.text(i.getSipAmount()) + " on " + Dates.day(i.getSipNext()) + ".";
    }
}
