package com.eventqr.controller;

import com.eventqr.model.Notification;
import com.eventqr.security.SecurityUtils;
import com.eventqr.service.NotificationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationService notificationService;

    @Autowired
    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping("/user/{userId}")
    public ResponseEntity<?> getNotificationsByUserId(@PathVariable Long userId) {
        try {
            Long resolvedId = SecurityUtils.resolveUserId(userId);
            List<Notification> notifications = notificationService.getNotificationsByUserId(resolvedId);
            return ResponseEntity.ok(notifications);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", e.getMessage()));
        }
    }

    @GetMapping("/user/{userId}/unread")
    public ResponseEntity<?> getUnreadNotifications(@PathVariable Long userId) {
        try {
            Long resolvedId = SecurityUtils.resolveUserId(userId);
            List<Notification> notifications = notificationService.getUnreadNotifications(resolvedId);
            return ResponseEntity.ok(notifications);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", e.getMessage()));
        }
    }

    @GetMapping("/user/{userId}/count")
    public ResponseEntity<?> countUnreadNotifications(@PathVariable Long userId) {
        try {
            Long resolvedId = SecurityUtils.resolveUserId(userId);
            long count = notificationService.countUnreadNotifications(resolvedId);
            return ResponseEntity.ok(Map.of("count", count));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", e.getMessage()));
        }
    }

    @PutMapping("/{notificationId}/read")
    public ResponseEntity<?> markAsRead(
            @PathVariable Long notificationId,
            @RequestParam Long userId
    ) {
        try {
            Long resolvedId = SecurityUtils.resolveUserId(userId);
            notificationService.markAsRead(notificationId, resolvedId);
            return ResponseEntity.ok(Map.of("success", true, "message", "Đã đánh dấu đã đọc"));
        } catch (IllegalStateException e) {
            return ResponseEntity.status(403).body(Map.of("success", false, "message", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", e.getMessage()));
        }
    }

    @PutMapping("/user/{userId}/read-all")
    public ResponseEntity<?> markAllAsRead(@PathVariable Long userId) {
        try {
            Long resolvedId = SecurityUtils.resolveUserId(userId);
            int updated = notificationService.markAllAsRead(resolvedId);
            return ResponseEntity.ok(Map.of(
                    "success", true,
                    "updated", updated,
                    "message", "Đã đánh dấu tất cả thông báo là đã đọc"
            ));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", e.getMessage()));
        }
    }
}
