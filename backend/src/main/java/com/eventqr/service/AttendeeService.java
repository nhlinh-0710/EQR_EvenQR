package com.eventqr.service;

import com.eventqr.dto.AttendeeResponse;
import com.eventqr.dto.AttendeeStatistics;
import com.eventqr.model.CheckInHistory;
import com.eventqr.model.Event;
import com.eventqr.model.EventTicket;
import com.eventqr.repository.CheckinRepository;
import com.eventqr.repository.EventRepository;
import com.eventqr.repository.EventTicketRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class AttendeeService {

    private final EventTicketRepository ticketRepository;
    private final CheckinRepository checkinRepository;
    private final EventRepository eventRepository;

    @Autowired
    public AttendeeService(
            EventTicketRepository ticketRepository,
            CheckinRepository checkinRepository,
            EventRepository eventRepository
    ) {
        this.ticketRepository = ticketRepository;
        this.checkinRepository = checkinRepository;
        this.eventRepository = eventRepository;
    }

    @Transactional(readOnly = true)
    public List<AttendeeResponse> getAttendeesByEventId(Long eventId, Long organizerId) {
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new IllegalArgumentException("Sự kiện không tồn tại"));

        if (!event.getOrganizerId().equals(organizerId)) {
            throw new IllegalStateException("Bạn không có quyền xem danh sách người tham dự của sự kiện này");
        }

        List<EventTicket> tickets = ticketRepository.findByEventId(eventId);
        if (tickets.isEmpty()) {
            return Collections.emptyList();
        }

        // Batch-fetch check-ins to avoid N+1 queries and populate checkedInAt timestamp
        Map<Long, LocalDateTime> checkinByUser = new HashMap<>();
        Map<Long, LocalDateTime> checkinByTicket = new HashMap<>();
        List<CheckInHistory> checkins = checkinRepository.findByEventId(eventId);
        if (checkins != null) {
            for (CheckInHistory ch : checkins) {
                if (ch.getUserId() != null) {
                    checkinByUser.putIfAbsent(ch.getUserId(), ch.getCheckedAt());
                }
                if (ch.getTicket() != null && ch.getTicket().getTicketId() != null) {
                    checkinByTicket.putIfAbsent(ch.getTicket().getTicketId(), ch.getCheckedAt());
                }
            }
        }

        return tickets.stream()
                .map(ticket -> {
                    LocalDateTime checkedInAt = checkinByTicket.getOrDefault(
                            ticket.getTicketId(),
                            checkinByUser.get(ticket.getUserId())
                    );
                    boolean isCheckedIn = checkedInAt != null
                            || (checkins == null || checkins.isEmpty())
                               && checkinRepository.existsByEventIdAndUserId(eventId, ticket.getUserId());

                    String status;
                    if (Boolean.TRUE.equals(ticket.getCancelled())) {
                        status = "CANCELLED";
                    } else if (isCheckedIn) {
                        status = "CHECKED_IN";
                    } else {
                        status = "REGISTERED";
                    }

                    return new AttendeeResponse(
                            ticket.getTicketId(),
                            ticket.getUserId(),
                            ticket.getName(),
                            ticket.getEmail(),
                            ticket.getPhone(),
                            ticket.getOccupation(),
                            ticket.getTicketType(),
                            ticket.getNote(),
                            ticket.getRegisteredAt(),
                            status,
                            checkedInAt,
                            ticket.getCancelled()
                    );
                })
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public AttendeeStatistics getAttendeeStatistics(Long eventId, Long organizerId) {
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new IllegalArgumentException("Sự kiện không tồn tại"));

        if (!event.getOrganizerId().equals(organizerId)) {
            throw new IllegalStateException("Bạn không có quyền xem thống kê của sự kiện này");
        }

        List<EventTicket> tickets = ticketRepository.findByEventId(eventId);

        int totalCancelled = (int) tickets.stream()
                .filter(t -> Boolean.TRUE.equals(t.getCancelled()))
                .count();

        int totalRegistered = (int) tickets.stream()
                .filter(t -> !Boolean.TRUE.equals(t.getCancelled()))
                .count();

        int totalCheckedIn = checkinRepository.countByEventId(eventId);
        int totalPending = Math.max(0, totalRegistered - totalCheckedIn);

        return new AttendeeStatistics(
                eventId,
                event.getTitle(),
                totalRegistered,
                totalCheckedIn,
                totalPending,
                totalCancelled
        );
    }

    @Transactional(readOnly = true)
    public AttendeeStatistics getAllEventsStatistics(Long organizerId) {
        List<Event> events = eventRepository.findByOrganizerIdOrderByCreatedAtDesc(organizerId);

        int totalRegistered = 0;
        int totalCheckedIn = 0;
        int totalCancelled = 0;

        if (!events.isEmpty()) {
            List<Long> eventIds = events.stream().map(Event::getEventId).toList();
            List<EventTicket> batchedTickets = ticketRepository.findByEventIdIn(eventIds);

            if (batchedTickets != null && !batchedTickets.isEmpty()) {
                for (EventTicket t : batchedTickets) {
                    if (Boolean.TRUE.equals(t.getCancelled())) {
                        totalCancelled++;
                    } else {
                        totalRegistered++;
                    }
                }
                long batchCheckins = checkinRepository.countByEventIdIn(eventIds);
                if (batchCheckins > 0) {
                    totalCheckedIn = (int) batchCheckins;
                } else {
                    for (Event event : events) {
                        totalCheckedIn += checkinRepository.countByEventId(event.getEventId());
                    }
                }
            } else {
                for (Event event : events) {
                    List<EventTicket> tickets = ticketRepository.findByEventId(event.getEventId());
                    totalCancelled += (int) tickets.stream().filter(t -> Boolean.TRUE.equals(t.getCancelled())).count();
                    totalRegistered += (int) tickets.stream().filter(t -> !Boolean.TRUE.equals(t.getCancelled())).count();
                    totalCheckedIn += checkinRepository.countByEventId(event.getEventId());
                }
            }
        }

        int totalPending = Math.max(0, totalRegistered - totalCheckedIn);

        return new AttendeeStatistics(
                null,
                "Tất cả sự kiện",
                totalRegistered,
                totalCheckedIn,
                totalPending,
                totalCancelled
        );
    }
}
