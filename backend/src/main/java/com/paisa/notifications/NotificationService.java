package com.paisa.notifications;

import java.time.LocalDateTime;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationService {

    private final NotificationRepository notifications;

    public NotificationService(NotificationRepository notifications) {
        this.notifications = notifications;
    }

    /** The key makes sure the same alert is never sent twice. Returns true when it is new. */
    public boolean add(Long userId, String type, String message, String link, String key) {
        if (notifications.existsByUserIdAndDedupeKey(userId, key)) {
            return false;
        }
        Notification n = new Notification();
        n.setUserId(userId);
        n.setType(type);
        n.setMessage(message.length() > 255 ? message.substring(0, 252) + "..." : message);
        n.setLink(link);
        n.setDedupeKey(key);
        notifications.save(n);
        return true;
    }

    public List<Notification> latest(Long userId) {
        return notifications.findTop40ByUserIdOrderByIdDesc(userId);
    }

    @Transactional
    public void readAll(Long userId) {
        List<Notification> unread = notifications.findByUserIdAndReadAtIsNull(userId);
        unread.forEach(n -> n.setReadAt(LocalDateTime.now()));
        notifications.saveAll(unread);
    }
}
