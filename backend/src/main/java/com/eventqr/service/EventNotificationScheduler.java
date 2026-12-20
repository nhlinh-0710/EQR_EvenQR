package com.eventqr.service;

import com.eventqr.model.Event;
import com.eventqr.model.EventTicket;
import com.eventqr.repository.EventRepository;
import com.eventqr.repository.EventTicketRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Scheduled service để gửi thông báo tự động cho users:
 * 1. Thông báo khi sự kiện sắp bắt đầu (1 giờ trước)
 * 2. Thông báo khi sự kiện đã kết thúc (yêu cầu feedback)
 */
@Service
public class EventNotificationScheduler {

    private static final Logger logger = LoggerFactory.getLogger(EventNotificationScheduler.class);

    private final EventRepository eventRepository;
    private final EventTicketRepository eventTicketRepository;
    private final NotificationService notificationService;

    @Autowired
    public EventNotificationScheduler(EventRepository eventRepository,
                                     EventTicketRepository eventTicketRepository,
                                     NotificationService notificationService) {
        this.eventRepository = eventRepository;
        this.eventTicketRepository = eventTicketRepository;
        this.notificationService = notificationService;
    }

    @Scheduled(cron = "0 0/15 * * * ?")
    @Transactional
    public void notifyUsersAboutEventsStartingSoon() {
        try {
            logger.info("Checking for events starting within the next hour...");

            LocalDateTime now = LocalDateTime.now();
            List<Event> eventsStartingSoon = eventRepository.findEventsStartingSoon(now, now.plusHours(1));

            if (eventsStartingSoon.isEmpty()) {
                logger.debug("No events starting soon");
                return;
            }

            logger.info("Found {} events starting soon", eventsStartingSoon.size());
            int totalNotifications = 0;

            for (Event event : eventsStartingSoon) {
                try {
                    List<Long> userIds = findActiveRegisteredUserIds(event.getEventId());
                    for (Long userId : userIds) {
                        try {
                            notificationService.sendEventStartSoonNotification(
                                    userId,
                                    event.getEventId(),
                                    event.getTitle(),
                                    event.getStartTime()
                            );
                            totalNotifications++;
                        } catch (Exception e) {
                            logger.error("Failed to notify user {} about upcoming event {}: {}",
                                    userId, event.getEventId(), e.getMessage());
                        }
                    }
                } catch (Exception e) {
                    logger.error("Failed to process upcoming event {}: {}", event.getEventId(), e.getMessage());
                }
            }

            logger.info("Sent {} notifications for upcoming events", totalNotifications);
        } catch (Exception e) {
            logger.error("Error in notifyUsersAboutEventsStartingSoon: {}", e.getMessage(), e);
        }
    }

    @Scheduled(cron = "0 0/15 * * * ?")
    @Transactional
    public void notifyUsersAboutEventsEnded() {
        try {
            logger.info("Checking for recently ended events...");

            LocalDateTime now = LocalDateTime.now();
            List<Event> eventsJustEnded = eventRepository.findEventsJustEnded(now.minusHours(1), now);

            if (eventsJustEnded.isEmpty()) {
                logger.debug("No recently ended events");
                return;
            }

            logger.info("Found {} recently ended events", eventsJustEnded.size());
            int totalNotifications = 0;

            for (Event event : eventsJustEnded) {
                try {
                    List<Long> userIds = findActiveRegisteredUserIds(event.getEventId());
                    for (Long userId : userIds) {
                        try {
                            notificationService.sendEventEndedNotification(
                                    userId,
                                    event.getEventId(),
                                    event.getTitle()
                            );
                            totalNotifications++;
                        } catch (Exception e) {
                            logger.error("Failed to notify user {} about ended event {}: {}",
                                    userId, event.getEventId(), e.getMessage());
                        }
                    }
                } catch (Exception e) {
                    logger.error("Failed to process ended event {}: {}", event.getEventId(), e.getMessage());
                }
            }

            logger.info("Sent {} notifications for ended events", totalNotifications);
        } catch (Exception e) {
            logger.error("Error in notifyUsersAboutEventsEnded: {}", e.getMessage(), e);
        }
    }

    private List<Long> findActiveRegisteredUserIds(Long eventId) {
        return eventTicketRepository.findByEventId(eventId).stream()
                .filter(t -> !Boolean.TRUE.equals(t.getCancelled()))
                .map(EventTicket::getUserId)
                .distinct()
                .collect(Collectors.toList());
    }
}

