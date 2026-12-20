package com.eventqr.service;

import com.eventqr.exception.BusinessValidationException;
import com.eventqr.exception.ForbiddenOperationException;
import com.eventqr.exception.ResourceNotFoundException;
import com.eventqr.model.Notification;
import com.eventqr.repository.NotificationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class NotificationService {

    private static final Logger logger = LoggerFactory.getLogger(NotificationService.class);
    private static final DateTimeFormatter EVENT_TIME_FORMATTER = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final NotificationRepository notificationRepository;
    private final SimpMessagingTemplate messagingTemplate;

    @Autowired
    public NotificationService(
            NotificationRepository notificationRepository,
            SimpMessagingTemplate messagingTemplate
    ) {
        this.notificationRepository = notificationRepository;
        this.messagingTemplate = messagingTemplate;
    }

    @Transactional
    public void sendToOrganizer(Long organizerId, Long eventId, String eventTitle, String userName) {
        try {
            if (organizerId == null || eventId == null || eventTitle == null || userName == null) {
                throw new IllegalArgumentException("Thông tin không đầy đủ để gửi thông báo");
            }
            String title = "Đăng ký sự kiện mới";
            String message = String.format("User %s vừa đăng ký sự kiện %s", userName, eventTitle);
            saveAndBroadcast(organizerId, eventId, title, message, "registration", "/topic/organizer/" + organizerId);
        } catch (Exception e) {
            logger.error("Failed to send registration notification: {}", e.getMessage(), e);
        }
    }

    @Transactional
    public void sendFeedbackNotificationToOrganizer(
            Long organizerId,
            Long eventId,
            String eventTitle,
            String userName,
            Integer rating
    ) {
        try {
            if (organizerId == null || eventId == null || eventTitle == null || userName == null) {
                throw new IllegalArgumentException("Thông tin không đầy đủ để gửi thông báo feedback");
            }
            String title = "Có đánh giá mới cho sự kiện";
            String message = String.format("User %s vừa đánh giá sự kiện %s với %d sao",
                    userName, eventTitle, rating != null ? rating : 0);
            saveAndBroadcast(organizerId, eventId, title, message, "feedback", "/topic/organizer/" + organizerId);
        } catch (Exception e) {
            logger.error("Failed to send feedback notification: {}", e.getMessage(), e);
        }
    }

    @Transactional
    public void sendFeedbackReplyNotificationToUser(
            Long userId,
            Long eventId,
            String eventTitle,
            String organizerReply
    ) {
        try {
            if (userId == null || eventId == null || eventTitle == null || organizerReply == null) {
                throw new IllegalArgumentException("Thông tin không đầy đủ để gửi thông báo phản hồi feedback");
            }
            String preview = organizerReply.length() > 100
                    ? organizerReply.substring(0, 100) + "..."
                    : organizerReply;
            String title = "Có phản hồi về đánh giá của bạn";
            String message = String.format("Tổ chức viên đã phản hồi đánh giá của bạn về sự kiện \"%s\": \"%s\"",
                    eventTitle, preview);
            saveAndBroadcast(userId, eventId, title, message, "feedback_reply", "/topic/user/" + userId);
        } catch (Exception e) {
            logger.error("Failed to send feedback reply notification: {}", e.getMessage(), e);
        }
    }

    @Transactional
    public void sendEventStartSoonNotification(
            Long userId,
            Long eventId,
            String eventTitle,
            LocalDateTime startTime
    ) {
        try {
            if (userId == null || eventId == null || eventTitle == null) {
                throw new IllegalArgumentException("Thông tin không đầy đủ để gửi thông báo sự kiện sắp bắt đầu");
            }
            String title = "Sự kiện sắp bắt đầu";
            if (notificationRepository.existsByUserIdAndEventIdAndTitle(userId, eventId, title)) {
                return;
            }
            String timeStr = startTime != null ? startTime.format(EVENT_TIME_FORMATTER) : "sắp tới";
            String message = String.format("Sự kiện \"%s\" sẽ bắt đầu vào %s. Hãy chuẩn bị tham gia!", eventTitle, timeStr);
            saveAndBroadcast(userId, eventId, title, message, "event_start_soon", "/topic/user/" + userId);
        } catch (Exception e) {
            logger.error("Failed to send event starting soon notification: {}", e.getMessage(), e);
        }
    }

    @Transactional
    public void sendEventEndedNotification(Long userId, Long eventId, String eventTitle) {
        try {
            if (userId == null || eventId == null || eventTitle == null) {
                throw new IllegalArgumentException("Thông tin không đầy đủ để gửi thông báo sự kiện đã kết thúc");
            }
            String title = "Sự kiện đã kết thúc";
            if (notificationRepository.existsByUserIdAndEventIdAndTitle(userId, eventId, title)) {
                return;
            }
            String message = String.format(
                    "Sự kiện \"%s\" đã kết thúc. Hãy chia sẻ đánh giá của bạn để giúp chúng tôi cải thiện!",
                    eventTitle
            );
            saveAndBroadcast(userId, eventId, title, message, "event_ended", "/topic/user/" + userId);
        } catch (Exception e) {
            logger.error("Failed to send event ended notification: {}", e.getMessage(), e);
        }
    }

    private void saveAndBroadcast(
            Long recipientId,
            Long eventId,
            String title,
            String message,
            String notificationType,
            String destination
    ) {
        Notification notification = new Notification();
        notification.setUserId(recipientId);
        notification.setEventId(eventId);
        notification.setTitle(title);
        notification.setMessage(message);
        notification.setStatus(Notification.NotificationStatus.unread);

        Notification saved = notificationRepository.save(notification);

        Map<String, Object> payload = new HashMap<>();
        payload.put("notificationId", saved.getNotificationId());
        payload.put("userId", saved.getUserId());
        payload.put("eventId", saved.getEventId());
        payload.put("title", saved.getTitle());
        payload.put("message", saved.getMessage());
        payload.put("status", saved.getStatus().name());
        payload.put("createdAt", saved.getCreatedAt() != null
                ? saved.getCreatedAt().toString()
                : LocalDateTime.now().toString());
        payload.put("type", notificationType);

        messagingTemplate.convertAndSend(destination, payload);
        logger.debug("Dispatched WebSocket notification ({}) to {}", notificationType, destination);
    }

    @Transactional(readOnly = true)
    public List<Notification> getNotificationsByUserId(Long userId) {
        return notificationRepository.findByUserIdOrderByCreatedAtDesc(userId);
    }

    @Transactional(readOnly = true)
    public List<Notification> getUnreadNotifications(Long userId) {
        return notificationRepository.findByUserIdAndStatusOrderByCreatedAtDesc(
                userId,
                Notification.NotificationStatus.unread
        );
    }

    @Transactional
    public void markAsRead(Long notificationId, Long userId) {
        Notification notification = notificationRepository.findById(notificationId)
                .orElseThrow(() -> new ResourceNotFoundException("Thông báo không tồn tại"));

        if (!notification.getUserId().equals(userId)) {
            throw new ForbiddenOperationException("Bạn không có quyền truy cập thông báo này");
        }

        notification.setStatus(Notification.NotificationStatus.read);
        notificationRepository.save(notification);
    }

    @Transactional
    public int markAllAsRead(Long userId) {
        if (userId == null) {
            throw new BusinessValidationException("Thiếu thông tin userId");
        }
        return notificationRepository.markAllAsReadByUserId(userId);
    }

    @Transactional(readOnly = true)
    public long countUnreadNotifications(Long userId) {
        return notificationRepository.countByUserIdAndStatus(
                userId,
                Notification.NotificationStatus.unread
        );
    }
}
