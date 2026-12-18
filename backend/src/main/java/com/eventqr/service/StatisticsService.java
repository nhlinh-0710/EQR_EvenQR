package com.eventqr.service;

import com.eventqr.dto.EventStatisticsDTO;
import com.eventqr.model.Event;
import com.eventqr.model.EventTicket;
import com.eventqr.repository.EventRepository;
import com.eventqr.repository.EventTicketRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class StatisticsService {

    private static final Logger logger = LoggerFactory.getLogger(StatisticsService.class);

    private final EventRepository eventRepository;
    private final EventTicketRepository eventTicketRepository;

    @Autowired
    public StatisticsService(
            EventRepository eventRepository,
            EventTicketRepository eventTicketRepository
    ) {
        this.eventRepository = eventRepository;
        this.eventTicketRepository = eventTicketRepository;
    }

    @Transactional(readOnly = true)
    public EventStatisticsDTO getOrganizerStatistics(Long organizerId) {
        if (organizerId == null) {
            throw new IllegalArgumentException("Thiếu thông tin organizerId");
        }

        List<Event> events = eventRepository.findByOrganizerIdOrderByCreatedAtDesc(organizerId);
        int totalEvents = events.size();

        if (totalEvents == 0) {
            return new EventStatisticsDTO(organizerId, 0, 0);
        }

        LocalDateTime now = LocalDateTime.now();
        events.forEach(event -> {
            if (event.getStartTime() != null && event.getEndTime() != null) {
                EventServiceImpl.updateEventStatus(event, now);
            }
        });

        List<Long> eventIds = events.stream()
                .map(Event::getEventId)
                .toList();

        // Batch fetch all tickets in a single SQL query (with fallback for unit test mocks)
        Map<Long, List<EventTicket>> ticketsByEventId = loadTicketsGroupedByEvent(eventIds);

        int totalRegistrations = 0;
        List<EventStatisticsDTO.EventRegistrationStat> eventStats = new ArrayList<>(events.size());
        DateTimeFormatter dateFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy");

        for (Event event : events) {
            List<EventTicket> tickets = ticketsByEventId.getOrDefault(event.getEventId(), Collections.emptyList());
            int regCount = (int) tickets.stream()
                    .filter(t -> !Boolean.TRUE.equals(t.getCancelled()))
                    .count();
            totalRegistrations += regCount;

            String eventDate = event.getStartTime() != null
                    ? event.getStartTime().format(dateFormatter)
                    : "Chưa xác định";

            eventStats.add(new EventStatisticsDTO.EventRegistrationStat(
                    event.getEventId(),
                    event.getTitle(),
                    regCount,
                    event.getStatus(),
                    eventDate
            ));
        }

        EventStatisticsDTO stats = new EventStatisticsDTO(organizerId, totalEvents, totalRegistrations);
        stats.setEventStats(eventStats);
        stats.setTimeSeriesStats(calculateTimeSeriesStats(ticketsByEventId, now));

        logger.debug("Computed statistics for organizer {}: {} events, {} registrations",
                organizerId, totalEvents, totalRegistrations);
        return stats;
    }

    private Map<Long, List<EventTicket>> loadTicketsGroupedByEvent(List<Long> eventIds) {
        List<EventTicket> batched = eventTicketRepository.findByEventIdIn(eventIds);
        if (batched != null && !batched.isEmpty()) {
            return batched.stream().collect(Collectors.groupingBy(EventTicket::getEventId));
        }

        Map<Long, List<EventTicket>> fallback = new HashMap<>();
        for (Long eventId : eventIds) {
            List<EventTicket> list = eventTicketRepository.findByEventId(eventId);
            fallback.put(eventId, list != null ? list : Collections.emptyList());
        }
        return fallback;
    }

    private List<EventStatisticsDTO.TimeSeriesStat> calculateTimeSeriesStats(
            Map<Long, List<EventTicket>> ticketsByEventId,
            LocalDateTime now
    ) {
        DateTimeFormatter monthFormatter = DateTimeFormatter.ofPattern("yyyy-MM");
        Map<String, Integer> monthlyStats = new LinkedHashMap<>();

        for (int i = 5; i >= 0; i--) {
            monthlyStats.put(now.minusMonths(i).format(monthFormatter), 0);
        }

        for (List<EventTicket> tickets : ticketsByEventId.values()) {
            for (EventTicket ticket : tickets) {
                if (!Boolean.TRUE.equals(ticket.getCancelled()) && ticket.getRegisteredAt() != null) {
                    String monthKey = ticket.getRegisteredAt().format(monthFormatter);
                    monthlyStats.computeIfPresent(monthKey, (k, count) -> count + 1);
                }
            }
        }

        return monthlyStats.entrySet().stream()
                .map(entry -> new EventStatisticsDTO.TimeSeriesStat(entry.getKey(), entry.getValue()))
                .toList();
    }
}
