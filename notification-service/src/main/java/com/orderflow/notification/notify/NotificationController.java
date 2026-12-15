package com.orderflow.notification.notify;

import java.util.List;

import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class NotificationController {

    private final NotificationRepository notifications;

    public NotificationController(NotificationRepository notifications) {
        this.notifications = notifications;
    }

    @GetMapping("/notifications")
    public List<Notification> notifications() {
        return notifications.findAll(Sort.by(Sort.Direction.DESC, "sentAt"));
    }
}
