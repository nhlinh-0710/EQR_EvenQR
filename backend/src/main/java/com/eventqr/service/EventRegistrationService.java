package com.eventqr.service;

import com.eventqr.dto.EventRegisterRequest;
import com.eventqr.dto.UserTicketResponse;
import com.eventqr.model.CheckInHistory;
import com.eventqr.model.Event;
import com.eventqr.model.EventTicket;
import com.eventqr.repository.CheckinRepository;
import com.eventqr.repository.EventRepository;
import com.eventqr.repository.EventTicketRepository;
import com.eventqr.util.QrSignatureUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class EventRegistrationService {

    private static final Logger logger = LoggerFactory.getLogger(EventRegistrationService.class);

    private final EventTicketRepository eventTicketRepo;
    private final EventRepository eventRepo;
    private final NotificationService notificationService;
    private final CheckinRepository checkinRepo;
    private final String qrHmacSecret;

    @Autowired
    public EventRegistrationService(
            EventTicketRepository eventTicketRepo,
            EventRepository eventRepo,
            NotificationService notificationService,
            CheckinRepository checkinRepo,
            @Value("${qr.hmac-secret:EventQR_TicketSignatureSecret_ChangeInProduction_2026!}") String qrHmacSecret
    ) {
        this.eventTicketRepo = eventTicketRepo;
        this.eventRepo = eventRepo;
        this.notificationService = notificationService;
        this.checkinRepo = checkinRepo;
        this.qrHmacSecret = qrHmacSecret;
    }

    public EventRegistrationService(
            EventTicketRepository eventTicketRepo,
            EventRepository eventRepo,
            NotificationService notificationService
    ) {
        this(eventTicketRepo, eventRepo, notificationService, null, "EventQR_TicketSignatureSecret_ChangeInProduction_2026!");
    }

    @Transactional
    public EventTicket register(EventRegisterRequest req) {
        if (req == null || req.getEventId() == null || req.getUserId() == null) {
            throw new IllegalArgumentException("Thiếu thông tin sự kiện hoặc người dùng");
        }

        Optional<EventTicket> existingOpt = eventTicketRepo.findByEventIdAndUserId(req.getEventId(), req.getUserId());
        if (existingOpt.isPresent()) {
            if (!Boolean.TRUE.equals(existingOpt.get().getCancelled())) {
                throw new IllegalStateException("Bạn đã đăng ký sự kiện này rồi!");
            }
        } else if (eventTicketRepo.existsByEventIdAndUserId(req.getEventId(), req.getUserId())) {
            throw new IllegalStateException("Bạn đã đăng ký sự kiện này rồi!");
        }

        Event event = eventRepo.findById(req.getEventId())
                .orElseThrow(() -> new IllegalArgumentException("Sự kiện không tồn tại"));

        validateEventOpenForRegistration(event);

        if (event.getMaxParticipants() != null && event.getMaxParticipants() > 0) {
            long activeCount = eventTicketRepo.countByEventIdAndCancelledFalse(event.getEventId());
            if (activeCount >= event.getMaxParticipants()) {
                throw new IllegalStateException("Sự kiện đã đủ số lượng người tham dự tối đa (" + event.getMaxParticipants() + ")!");
            }
        }

        EventTicket ticket = existingOpt.orElseGet(EventTicket::new);
        ticket.setEventId(req.getEventId());
        ticket.setUserId(req.getUserId());
        ticket.setName(req.getName() != null ? req.getName().trim() : "");
        ticket.setEmail(req.getEmail() != null ? req.getEmail().trim() : "");
        ticket.setPhone(req.getPhone());
        ticket.setOccupation(req.getOccupation());
        ticket.setTicketType(req.getTicketType() != null && !req.getTicketType().isBlank()
                ? req.getTicketType().trim().toUpperCase()
                : "REGULAR");
        ticket.setNote(req.getNote());
        ticket.setCancelled(false);
        ticket.setRegisteredAt(LocalDateTime.now());

        EventTicket savedTicket = eventTicketRepo.save(ticket);

        try {
            notificationService.sendToOrganizer(
                    event.getOrganizerId(),
                    event.getEventId(),
                    event.getTitle(),
                    ticket.getName()
            );
        } catch (Exception e) {
            logger.error("Failed to dispatch organizer registration notification: {}", e.getMessage(), e);
        }

        return savedTicket;
    }

    private void validateEventOpenForRegistration(Event event) {
        String status = event.getStatus() != null ? event.getStatus().trim().toUpperCase() : "";
        if ("CANCELLED".equals(status)) {
            throw new IllegalStateException("Sự kiện này đã bị hủy, không thể đăng ký!");
        }
        if ("DRAFT".equals(status)) {
            throw new IllegalStateException("Sự kiện chưa mở đăng ký!");
        }
        if ("COMPLETED".equals(status)
                || (event.getEndTime() != null && event.getEndTime().isBefore(LocalDateTime.now()))) {
            throw new IllegalStateException("Sự kiện đã kết thúc, không thể đăng ký!");
        }
    }

    @Transactional(readOnly = true)
    public List<UserTicketResponse> getTicketsOfUser(Long userId) {
        List<EventTicket> tickets = eventTicketRepo.findByUserId(userId);
        if (tickets.isEmpty()) {
            return Collections.emptyList();
        }

        List<Long> eventIds = tickets.stream()
                .map(EventTicket::getEventId)
                .distinct()
                .toList();

        Map<Long, Event> eventMap = eventRepo.findAllById(eventIds).stream()
                .collect(Collectors.toMap(Event::getEventId, e -> e, (a, b) -> a));

        LocalDateTime now = LocalDateTime.now();
        eventMap.values().forEach(event -> EventServiceImpl.updateEventStatus(event, now));

        Set<Long> checkedInTicketIds = new HashSet<>();
        if (checkinRepo != null) {
            List<CheckInHistory> userCheckins = checkinRepo.findByUserId(userId);
            if (userCheckins != null) {
                for (CheckInHistory ch : userCheckins) {
                    if (ch.getTicket() != null && ch.getTicket().getTicketId() != null) {
                        checkedInTicketIds.add(ch.getTicket().getTicketId());
                    }
                }
            }
        }

        List<UserTicketResponse> output = new ArrayList<>();
        for (EventTicket t : tickets) {
            Event e = eventMap.get(t.getEventId());
            if (e == null) {
                continue;
            }

            boolean cancelled = Boolean.TRUE.equals(t.getCancelled());
            UserTicketResponse response = new UserTicketResponse(
                    t.getTicketId(),
                    e.getEventId(),
                    e.getTitle(),
                    e.getLocation(),
                    e.getImageUrl(),
                    e.getStartTime(),
                    e.getEndTime(),
                    t.getTicketType(),
                    t.getRegisteredAt(),
                    e.getStatus(),
                    cancelled
            );
            response.setPhone(t.getPhone());
            response.setAttendeeName(t.getName());
            response.setAttendeeEmail(t.getEmail());
            response.setCheckedIn(t.getTicketId() != null && checkedInTicketIds.contains(t.getTicketId()));

            if (t.getTicketId() != null && e.getEventId() != null && t.getUserId() != null) {
                response.setQrToken(QrSignatureUtil.generateSignedQrBase64(
                        t.getTicketId(), e.getEventId(), t.getUserId(), qrHmacSecret
                ));
                response.setTicketCode(QrSignatureUtil.generateSignedTicketCode(
                        t.getTicketId(), e.getEventId(), t.getUserId(), qrHmacSecret
                ));
            }

            output.add(response);
        }

        output.sort(Comparator.comparing(
                UserTicketResponse::getRegisteredAt,
                Comparator.nullsLast(Comparator.reverseOrder())
        ));
        return output;
    }

    @Transactional
    public void cancelTicket(Long userId, Long ticketId) {
        EventTicket ticket = eventTicketRepo.findById(ticketId)
                .orElseThrow(() -> new IllegalArgumentException("Vé không tồn tại"));

        if (!ticket.getUserId().equals(userId)) {
            throw new IllegalStateException("Bạn không có quyền hủy vé này");
        }

        if (checkinRepo != null && checkinRepo.existsByTicket_TicketId(ticketId)) {
            throw new IllegalStateException("Vé đã được check-in, không thể hủy!");
        }

        ticket.setCancelled(true);
        eventTicketRepo.save(ticket);
    }
}
