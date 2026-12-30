package com.paisa.notifications;

import com.paisa.common.CurrentUser;
import com.paisa.investments.SipReminder;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationService service;
    private final ReminderService reminders;
    private final SipReminder sips;

    public NotificationController(NotificationService service, ReminderService reminders, SipReminder sips) {
        this.service = service;
        this.reminders = reminders;
        this.sips = sips;
    }

    @GetMapping
    public List<Notification> list() {
        Long userId = CurrentUser.id();
        reminders.remind(userId); // so a computer that was off this morning still shows today's bills
        sips.remind(userId);
        return service.latest(userId);
    }

    @PostMapping("/read")
    public Map<String, String> read() {
        service.readAll(CurrentUser.id());
        return Map.of("message", "All read.");
    }
}
