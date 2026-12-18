package com.eventqr.controller;

import com.eventqr.exception.ForbiddenOperationException;
import com.eventqr.exception.ResourceNotFoundException;
import com.eventqr.repository.CheckinRepository;
import com.eventqr.repository.EventRepository;
import com.eventqr.repository.EventTicketRepository;
import com.eventqr.repository.FeedbackRepository;
import com.eventqr.security.AuthenticatedUser;
import com.eventqr.security.SecurityUtils;
import com.eventqr.service.AdminEventService;
import com.eventqr.service.FileStorageService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/api/admin/events")
public class AdminEventController {

    private final AdminEventService adminEventService;

    @Autowired
    public AdminEventController(AdminEventService adminEventService) {
        this.adminEventService = adminEventService;
    }

    public AdminEventController(
            EventRepository eventRepository,
            FeedbackRepository feedbackRepository,
            EventTicketRepository eventTicketRepository,
            CheckinRepository checkinRepository
    ) {
        this.adminEventService = new AdminEventService(
                eventRepository,
                feedbackRepository,
                eventTicketRepository,
                checkinRepository,
                new FileStorageService()
        );
    }

    public ResponseEntity<?> deleteEvent(Long eventId) {
        return deleteEvent(eventId, null);
    }

    @DeleteMapping("/{eventId}")
    public ResponseEntity<?> deleteEvent(
            @PathVariable Long eventId,
            @RequestHeader(value = "X-Organizer-Id", required = false) Long organizerIdHeader
    ) {
        try {
            Optional<AuthenticatedUser> current = SecurityUtils.getCurrentUser();
            boolean isAdmin = current.map(AuthenticatedUser::isAdmin).orElse(false);
            Long requesterId = current.map(AuthenticatedUser::userId).orElse(organizerIdHeader);

            adminEventService.deleteEventCascade(eventId, requesterId, isAdmin);
            return ResponseEntity.ok(Map.of(
                    "success", true,
                    "message", "Đã xoá sự kiện và toàn bộ dữ liệu liên quan thành công"
            ));
        } catch (ResourceNotFoundException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("success", false, "message", e.getMessage()));
        } catch (ForbiddenOperationException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("success", false, "message", e.getMessage()));
        }
    }
}
