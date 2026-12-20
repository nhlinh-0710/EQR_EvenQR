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
    public ResponseEntity<List<Notification>> getNotificationsByUserId(@PathVariable Long userId) {
        Long resolvedId = SecurityUtils.resolveUserId(userId);
        return ResponseEntity.ok(notificationService.getNotificationsByUserId(resolvedId));
    }

    @GetMapping("/user/{userId}/unread")
    public ResponseEntity<List<Notification>> getUnreadNotifications(@PathVariable Long userId) {
        Long resolvedId = SecurityUtils.resolveUserId(userId);
        return ResponseEntity.ok(notificationService.getUnreadNotifications(resolvedId));
    }

    @GetMapping("/user/{userId}/count")
    public ResponseEntity<Map<String, Long>> countUnreadNotifications(@PathVariable Long userId) {
        Long resolvedId = SecurityUtils.resolveUserId(userId);
        return ResponseEntity.ok(Map.of("count", notificationService.countUnreadNotifications(resolvedId)));
    }

    @PutMapping("/{notificationId}/read")
    public ResponseEntity<Map<String, Object>> markAsRead(
            @PathVariable Long notificationId,
            @RequestParam Long userId
    ) {
        Long resolvedId = SecurityUtils.resolveUserId(userId);
        notificationService.markAsRead(notificationId, resolvedId);
        return ResponseEntity.ok(Map.of("success", true, "message", "Đã đánh dấu đã đọc"));
    }

    @PutMapping("/user/{userId}/read-all")
    public ResponseEntity<Map<String, Object>> markAllAsRead(@PathVariable Long userId) {
        Long resolvedId = SecurityUtils.resolveUserId(userId);
        int updated = notificationService.markAllAsRead(resolvedId);
        return ResponseEntity.ok(Map.of(
                "success", true,
                "updated", updated,
                "message", "Đã đánh dấu tất cả thông báo là đã đọc"
        ));
    }
}
