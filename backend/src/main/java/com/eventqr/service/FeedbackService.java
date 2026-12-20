package com.eventqr.service;

import com.eventqr.dto.CompletedEventResponse;
import com.eventqr.dto.FeedbackRequest;
import com.eventqr.dto.FeedbackResponse;
import com.eventqr.dto.OrganizerFeedbackResponse;
import com.eventqr.exception.BusinessValidationException;
import com.eventqr.exception.ForbiddenOperationException;
import com.eventqr.exception.ResourceNotFoundException;
import com.eventqr.model.Account;
import com.eventqr.model.Event;
import com.eventqr.model.EventTicket;
import com.eventqr.model.Feedback;
import com.eventqr.repository.AccountRepository;
import com.eventqr.repository.CheckinRepository;
import com.eventqr.repository.EventRepository;
import com.eventqr.repository.EventTicketRepository;
import com.eventqr.repository.FeedbackRepository;
import com.eventqr.util.ImageUrlConverter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class FeedbackService {

    private static final Logger logger = LoggerFactory.getLogger(FeedbackService.class);
    private static final DateTimeFormatter ORGANIZER_TIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final FeedbackRepository feedbackRepository;
    private final EventRepository eventRepository;
    private final EventTicketRepository eventTicketRepository;
    private final AccountRepository accountRepository;
    private final CheckinRepository checkinRepository;
    private final NotificationService notificationService;
    private final PdfExportService pdfExportService;

    @Autowired
    public FeedbackService(
            FeedbackRepository feedbackRepository,
            EventRepository eventRepository,
            EventTicketRepository eventTicketRepository,
            AccountRepository accountRepository,
            CheckinRepository checkinRepository,
            NotificationService notificationService,
            PdfExportService pdfExportService
    ) {
        this.feedbackRepository = feedbackRepository;
        this.eventRepository = eventRepository;
        this.eventTicketRepository = eventTicketRepository;
        this.accountRepository = accountRepository;
        this.checkinRepository = checkinRepository;
        this.notificationService = notificationService;
        this.pdfExportService = pdfExportService;
    }

    @Transactional(readOnly = true)
    public List<CompletedEventResponse> getCompletedEventsForUser(Long userId) {
        LocalDateTime now = LocalDateTime.now();

        List<EventTicket> tickets = eventTicketRepository.findByUserId(userId).stream()
                .filter(t -> !Boolean.TRUE.equals(t.getCancelled()))
                .toList();

        if (tickets.isEmpty()) {
            return new ArrayList<>();
        }

        Map<Long, EventTicket> ticketByEventId = tickets.stream()
                .collect(Collectors.toMap(EventTicket::getEventId, t -> t, (first, second) -> first));

        List<Event> events = eventRepository.findAllById(new ArrayList<>(ticketByEventId.keySet()));
        Set<Long> feedbackedEventIds = new HashSet<>(feedbackRepository.findEventIdsByUserId(userId));

        List<CompletedEventResponse> result = new ArrayList<>();
        for (Event event : events) {
            if (!isEventEnded(event, now)) {
                continue;
            }
            EventTicket ticket = ticketByEventId.get(event.getEventId());
            if (ticket == null) {
                continue;
            }
            result.add(new CompletedEventResponse(
                    event.getEventId(),
                    event.getTitle(),
                    event.getLocation(),
                    ImageUrlConverter.convertToAccessibleUrl(event.getImageUrl()),
                    event.getStartTime(),
                    event.getEndTime(),
                    event.getStatus(),
                    ticket.getTicketId(),
                    ticket.getRegisteredAt(),
                    feedbackedEventIds.contains(event.getEventId())
            ));
        }

        result.sort(Comparator.comparing(
                CompletedEventResponse::getEndTime,
                Comparator.nullsLast(Comparator.reverseOrder())
        ));
        return result;
    }

    @Transactional
    public FeedbackResponse submitFeedback(FeedbackRequest request) {
        if (request == null || request.getEventId() == null || request.getUserId() == null) {
            throw new BusinessValidationException("EventId và UserId không được để trống");
        }
        if (request.getRating() == null || request.getRating() < 1 || request.getRating() > 5) {
            throw new BusinessValidationException("Rating phải từ 1 đến 5");
        }

        Event event = eventRepository.findById(request.getEventId())
                .orElseThrow(() -> new ResourceNotFoundException("Sự kiện không tồn tại"));

        if (!isEventEnded(event, LocalDateTime.now())) {
            throw new ForbiddenOperationException("Sự kiện chưa kết thúc, không thể đánh giá. (Trạng thái hiện tại: "
                    + (event.getStatus() != null ? event.getStatus() : "") + ")");
        }

        if (event.getOrganizerId().equals(request.getUserId())) {
            throw new ForbiddenOperationException("Bạn không thể đánh giá sự kiện do chính mình tổ chức!");
        }

        boolean hasTicket = eventTicketRepository.existsByEventIdAndUserId(request.getEventId(), request.getUserId());
        boolean hasCheckin = checkinRepository.existsByEventIdAndUserId(request.getEventId(), request.getUserId());
        if (!hasTicket && !hasCheckin) {
            throw new ForbiddenOperationException("Bạn chưa tham gia sự kiện này! Vui lòng đăng ký và tham gia trước khi đánh giá.");
        }

        Optional<Feedback> existingOpt = feedbackRepository.findByEventIdAndUserId(request.getEventId(), request.getUserId());
        Feedback feedback;
        boolean isUpdate = false;

        if (existingOpt.isPresent()) {
            Feedback existing = existingOpt.get();
            long hoursBetween = Duration.between(existing.getCreatedAt(), LocalDateTime.now()).toHours();
            if (hoursBetween > 24) {
                throw new ForbiddenOperationException("Bạn đã đánh giá sự kiện này rồi. Chỉ có thể cập nhật trong vòng 24 giờ sau khi đánh giá!");
            }
            feedback = existing;
            isUpdate = true;
        } else {
            feedback = new Feedback();
            feedback.setEventId(request.getEventId());
            feedback.setUserId(request.getUserId());
            feedback.setCreatedAt(LocalDateTime.now());
        }

        feedback.setRating(request.getRating());
        feedback.setComment(request.getComment());

        Feedback saved = feedbackRepository.save(feedback);
        Account user = accountRepository.findById(saved.getUserId()).orElse(null);

        if (!isUpdate) {
            try {
                String userName = user != null ? user.getName() : "Người dùng";
                notificationService.sendFeedbackNotificationToOrganizer(
                        event.getOrganizerId(),
                        event.getEventId(),
                        event.getTitle(),
                        userName,
                        saved.getRating()
                );
            } catch (Exception e) {
                logger.error("Failed to send feedback notification: {}", e.getMessage(), e);
            }
        }

        return toFeedbackResponse(saved, event, user);
    }

    @Transactional(readOnly = true)
    public List<FeedbackResponse> getFeedbacksByEventId(Long eventId) {
        List<Feedback> feedbacks = feedbackRepository.findByEventIdOrderByCreatedAtDesc(eventId);
        if (feedbacks.isEmpty()) {
            return Collections.emptyList();
        }

        Event event = eventRepository.findById(eventId).orElse(null);
        Map<Long, Account> userMap = batchLoadAccounts(feedbacks);

        return feedbacks.stream()
                .map(f -> toFeedbackResponse(f, event, userMap.get(f.getUserId())))
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<FeedbackResponse> getFeedbacksByUserId(Long userId) {
        List<Feedback> feedbacks = feedbackRepository.findByUserIdOrderByCreatedAtDesc(userId);
        if (feedbacks.isEmpty()) {
            return Collections.emptyList();
        }

        Map<Long, Event> eventMap = batchLoadEvents(feedbacks);
        Map<Long, Account> userMap = batchLoadAccounts(feedbacks);

        return feedbacks.stream()
                .map(f -> toFeedbackResponse(f, eventMap.get(f.getEventId()), userMap.get(f.getUserId())))
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<OrganizerFeedbackResponse> getOrganizerFeedbacks(Long organizerId) {
        List<Feedback> feedbacks = feedbackRepository.findByOrganizerIdOrderByCreatedAtDesc(organizerId);
        if (feedbacks.isEmpty()) {
            return new ArrayList<>();
        }

        Map<Long, Event> eventMap = batchLoadEvents(feedbacks);
        Map<Long, Account> userMap = batchLoadAccounts(feedbacks);

        return feedbacks.stream()
                .map(f -> {
                    Event event = eventMap.get(f.getEventId());
                    Account user = userMap.get(f.getUserId());

                    String eventName = event != null ? event.getTitle() : "Sự kiện không tồn tại";
                    String userName = user != null ? user.getName() : "Khách ẩn danh";
                    String time = f.getCreatedAt() != null
                            ? f.getCreatedAt().format(ORGANIZER_TIME_FMT)
                            : LocalDateTime.now().format(ORGANIZER_TIME_FMT);

                    return new OrganizerFeedbackResponse(
                            f.getEventId(),
                            eventName,
                            userName,
                            f.getRating(),
                            f.getComment(),
                            time
                    );
                })
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<FeedbackResponse> getFeedbacksByOrganizerId(Long organizerId) {
        List<Event> organizerEvents = eventRepository.findByOrganizerIdOrderByCreatedAtDesc(organizerId);
        if (organizerEvents.isEmpty()) {
            return new ArrayList<>();
        }

        List<Long> eventIds = organizerEvents.stream().map(Event::getEventId).toList();
        List<Feedback> feedbacks = feedbackRepository.findByOrganizerIdOrderByCreatedAtDesc(organizerId);
        if (feedbacks.isEmpty() && !eventIds.isEmpty()) {
            feedbacks = feedbackRepository.findByEventIdInOrderByCreatedAtDesc(eventIds);
        }
        if (feedbacks.isEmpty()) {
            return new ArrayList<>();
        }

        Map<Long, Event> eventMap = organizerEvents.stream()
                .collect(Collectors.toMap(Event::getEventId, e -> e, (a, b) -> a, HashMap::new));
        Map<Long, Account> userMap = batchLoadAccounts(feedbacks);

        return feedbacks.stream()
                .map(f -> toFeedbackResponse(f, eventMap.get(f.getEventId()), userMap.get(f.getUserId())))
                .collect(Collectors.toList());
    }

    @Transactional
    public FeedbackResponse replyFeedback(Long feedbackId, Long organizerId, String reply) {
        Feedback feedback = feedbackRepository.findById(feedbackId)
                .orElseThrow(() -> new ResourceNotFoundException("Feedback không tồn tại"));

        Event event = eventRepository.findById(feedback.getEventId())
                .orElseThrow(() -> new ResourceNotFoundException("Sự kiện không tồn tại"));

        if (!event.getOrganizerId().equals(organizerId)) {
            throw new ForbiddenOperationException("Bạn không có quyền reply feedback này!");
        }
        if (reply == null || reply.trim().isEmpty()) {
            throw new BusinessValidationException("Nội dung reply không được để trống");
        }

        feedback.setOrganizerReply(reply.trim());
        feedback.setOrganizerReplyAt(LocalDateTime.now());
        Feedback saved = feedbackRepository.save(feedback);

        try {
            notificationService.sendFeedbackReplyNotificationToUser(
                    saved.getUserId(),
                    event.getEventId(),
                    event.getTitle(),
                    saved.getOrganizerReply()
            );
        } catch (Exception e) {
            logger.error("Failed to send feedback reply notification: {}", e.getMessage(), e);
        }

        Account user = accountRepository.findById(saved.getUserId()).orElse(null);
        return toFeedbackResponse(saved, event, user);
    }

    @Transactional(readOnly = true)
    public byte[] exportFeedbacksPdf(Long eventId, Long requesterId, boolean isAdmin) {
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new ResourceNotFoundException("Sự kiện không tồn tại"));

        if (!isAdmin && (requesterId == null || !event.getOrganizerId().equals(requesterId))) {
            throw new ForbiddenOperationException("Bạn không có quyền xuất báo cáo đánh giá của sự kiện này");
        }

        List<Feedback> feedbacks = feedbackRepository.findByEventIdOrderByCreatedAtDesc(eventId);
        return pdfExportService.generateEventFeedbackPdf(eventId, feedbacks);
    }

    private Map<Long, Account> batchLoadAccounts(List<Feedback> feedbacks) {
        Set<Long> userIds = feedbacks.stream()
                .map(Feedback::getUserId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (userIds.isEmpty()) {
            return new HashMap<>();
        }
        List<Account> accounts = accountRepository.findAllById(userIds);
        if (accounts == null) {
            return new HashMap<>();
        }
        return accounts.stream().collect(Collectors.toMap(Account::getId, u -> u, (a, b) -> a, HashMap::new));
    }

    private Map<Long, Event> batchLoadEvents(List<Feedback> feedbacks) {
        Set<Long> eventIds = feedbacks.stream()
                .map(Feedback::getEventId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (eventIds.isEmpty()) {
            return new HashMap<>();
        }
        List<Event> events = eventRepository.findAllById(eventIds);
        if (events == null) {
            return new HashMap<>();
        }
        return events.stream().collect(Collectors.toMap(Event::getEventId, e -> e, (a, b) -> a, HashMap::new));
    }

    private static boolean isEventEnded(Event event, LocalDateTime now) {
        if (event.getEndTime() != null && event.getEndTime().isBefore(now)) {
            return true;
        }
        String status = event.getStatus() != null ? event.getStatus().trim().toUpperCase() : "";
        return "ENDED".equals(status)
                || "FINISHED".equals(status)
                || "COMPLETED".equals(status)
                || "ĐÃ KẾT THÚC".equals(status);
    }

    private static FeedbackResponse toFeedbackResponse(Feedback feedback, Event event, Account user) {
        FeedbackResponse response = new FeedbackResponse();
        response.setFeedbackId(feedback.getFeedbackId());
        response.setEventId(feedback.getEventId());
        response.setEventTitle(event != null ? event.getTitle() : null);
        response.setUserId(feedback.getUserId());
        response.setUserName(user != null ? user.getName() : "Khách ẩn danh");
        response.setRating(feedback.getRating());
        response.setComment(feedback.getComment());
        response.setOrganizerReply(feedback.getOrganizerReply());
        response.setOrganizerReplyAt(feedback.getOrganizerReplyAt());
        response.setCreatedAt(feedback.getCreatedAt());
        return response;
    }
}
