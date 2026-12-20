package com.eventqr.service;

import com.eventqr.dto.DashboardStatsDTO;
import com.eventqr.model.Event;
import com.eventqr.model.EventTicket;
import com.eventqr.repository.CheckinRepository;
import com.eventqr.repository.EventRepository;
import com.eventqr.repository.EventTicketRepository;
import com.eventqr.util.ImageUrlConverter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

@Service
public class DashboardService {

    private final EventRepository eventRepository;
    private final EventTicketRepository ticketRepository;
    private final CheckinRepository checkinRepository;

    @Autowired
    public DashboardService(
            EventRepository eventRepository,
            EventTicketRepository ticketRepository,
            CheckinRepository checkinRepository
    ) {
        this.eventRepository = eventRepository;
        this.ticketRepository = ticketRepository;
        this.checkinRepository = checkinRepository;
    }

    @Transactional(readOnly = true)
    public DashboardStatsDTO getStatistics(Long organizerId) {
        LocalDateTime now = LocalDateTime.now();

        if (organizerId != null) {
            List<Event> events = eventRepository.findByOrganizerIdOrderByCreatedAtDesc(organizerId);
            events.forEach(e -> EventServiceImpl.updateEventStatus(e, now));
            long activeEvents = events.stream().filter(DashboardService::isEventActive).count();

            if (events.isEmpty()) {
                return new DashboardStatsDTO(0, 0, 0, 0);
            }

            List<Long> eventIds = events.stream().map(Event::getEventId).toList();
            List<EventTicket> tickets = ticketRepository.findByEventIdIn(eventIds);
            long totalTicketsSold = tickets == null ? 0L : tickets.stream()
                    .filter(t -> !Boolean.TRUE.equals(t.getCancelled()))
                    .count();
            long totalAttendees = checkinRepository.countByEventIdIn(eventIds);

            return new DashboardStatsDTO(activeEvents, totalAttendees, totalTicketsSold, 0);
        }

        List<Event> allEvents = eventRepository.findAll();
        allEvents.forEach(e -> EventServiceImpl.updateEventStatus(e, now));
        long activeEvents = allEvents.stream().filter(DashboardService::isEventActive).count();
        long totalTicketsSold = ticketRepository.countByCancelledFalse();
        long totalAttendees = checkinRepository.count();

        return new DashboardStatsDTO(activeEvents, totalAttendees, totalTicketsSold, 0);
    }

    @Transactional(readOnly = true)
    public List<Event> getRecentEvents(Long organizerId, int limit) {
        int safeLimit = Math.max(1, Math.min(limit, 50));
        List<Event> events = (organizerId != null)
                ? eventRepository.findByOrganizerIdOrderByCreatedAtDesc(organizerId)
                : eventRepository.findAll();

        LocalDateTime now = LocalDateTime.now();
        events.forEach(event -> {
            EventServiceImpl.updateEventStatus(event, now);
            String converted = ImageUrlConverter.convertToAccessibleUrl(event.getImageUrl());
            if (converted != null) {
                event.setImageUrl(converted);
            }
        });

        return events.stream()
                .sorted(Comparator.comparing(Event::getStartTime, Comparator.nullsLast(Comparator.naturalOrder())))
                .limit(safeLimit)
                .toList();
    }

    private static boolean isEventActive(Event event) {
        String status = event.getStatus();
        if (status == null) {
            return false;
        }
        String upper = status.toUpperCase();
        return "UPCOMING".equals(upper) || "ONGOING".equals(upper);
    }
}
