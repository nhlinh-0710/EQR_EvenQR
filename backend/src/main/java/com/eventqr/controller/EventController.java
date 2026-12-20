package com.eventqr.controller;

import com.eventqr.dto.EventRequest;
import com.eventqr.exception.BusinessValidationException;
import com.eventqr.exception.ForbiddenOperationException;
import com.eventqr.model.Event;
import com.eventqr.security.AuthenticatedUser;
import com.eventqr.security.SecurityUtils;
import com.eventqr.service.EventService;
import com.eventqr.service.EventServiceImpl;
import com.eventqr.util.ImageUrlConverter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/events")
public class EventController {

    private final EventService eventService;

    @Autowired
    public EventController(EventService eventService) {
        this.eventService = eventService;
    }

    @PostMapping
    public ResponseEntity<Event> createEvent(
            @ModelAttribute EventRequest eventRequest,
            @RequestHeader(value = "X-Organizer-Id", required = false) Long organizerIdHeader,
            @RequestParam(value = "organizerId", required = false) Long organizerIdParam
    ) throws Exception {
        if (eventRequest.getTitle() == null || eventRequest.getTitle().isBlank()
                || eventRequest.getEventDate() == null
                || eventRequest.getLocation() == null || eventRequest.getLocation().isBlank()) {
            throw new BusinessValidationException("Vui lòng cung cấp đầy đủ thông tin bắt buộc.");
        }

        Long organizerId = SecurityUtils.resolveOrganizerId(
                organizerIdHeader,
                organizerIdParam,
                eventRequest.getOrganizerId()
        );
        if (organizerId == null) {
            throw new BusinessValidationException("Thiếu thông tin organizerId. Vui lòng đăng nhập lại.");
        }

        eventRequest.setOrganizerId(organizerId);
        Event createdEvent = eventService.createEvent(eventRequest);
        prepareEventForResponse(createdEvent, LocalDateTime.now());
        return ResponseEntity.status(HttpStatus.CREATED).body(createdEvent);
    }

    @PutMapping("/{id}")
    public ResponseEntity<Event> updateEvent(
            @PathVariable Long id,
            @ModelAttribute EventRequest eventRequest,
            @RequestHeader(value = "X-Organizer-Id", required = false) Long organizerIdHeader,
            @RequestParam(value = "organizerId", required = false) Long organizerIdParam
    ) throws Exception {
        Long organizerId = SecurityUtils.resolveOrganizerId(
                organizerIdHeader,
                organizerIdParam,
                eventRequest.getOrganizerId()
        );
        if (organizerId == null) {
            throw new BusinessValidationException("Thiếu thông tin organizerId");
        }

        Event updatedEvent = eventService.updateEvent(id, eventRequest, organizerId);
        prepareEventForResponse(updatedEvent, LocalDateTime.now());
        return ResponseEntity.ok(updatedEvent);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Map<String, Object>> deleteEvent(
            @PathVariable Long id,
            @RequestHeader(value = "X-Organizer-Id", required = false) Long organizerIdHeader,
            @RequestParam(value = "organizerId", required = false) Long organizerIdParam
    ) throws Exception {
        Long organizerId = SecurityUtils.resolveOrganizerId(organizerIdHeader, organizerIdParam);
        if (organizerId == null) {
            throw new BusinessValidationException("Thiếu thông tin organizerId");
        }
        eventService.deleteEvent(id, organizerId);
        return ResponseEntity.ok(Map.of("success", true, "message", "Đã xóa sự kiện thành công"));
    }

    @GetMapping("/{id}")
    public ResponseEntity<Event> getEventById(
            @PathVariable Long id,
            @RequestHeader(value = "X-Organizer-Id", required = false) Long organizerIdHeader,
            @RequestParam(value = "organizerId", required = false) Long organizerIdParam
    ) {
        Event event = eventService.getEventById(id);
        prepareEventForResponse(event, LocalDateTime.now());

        boolean isAdmin = SecurityUtils.getCurrentUser().map(AuthenticatedUser::isAdmin).orElse(false);
        Long organizerId = organizerIdHeader != null ? organizerIdHeader : organizerIdParam;
        if (!isAdmin && organizerId != null && !event.getOrganizerId().equals(organizerId)) {
            throw new ForbiddenOperationException("Bạn không có quyền xem sự kiện này");
        }
        return ResponseEntity.ok(event);
    }

    @GetMapping
    public ResponseEntity<List<Event>> getAllEvents() {
        List<Event> events = eventService.findAll();
        LocalDateTime now = LocalDateTime.now();
        events.forEach(event -> prepareEventForResponse(event, now));
        return ResponseEntity.ok(events);
    }

    @GetMapping("/my-events")
    public ResponseEntity<List<Event>> getMyEvents(
            @RequestHeader(value = "X-Organizer-Id", required = false) Long organizerIdHeader,
            @RequestParam(value = "organizerId", required = false) Long organizerIdParam
    ) {
        Long organizerId = SecurityUtils.resolveOrganizerId(organizerIdHeader, organizerIdParam);
        if (organizerId == null) {
            throw new BusinessValidationException("Thiếu thông tin organizerId");
        }

        List<Event> events = eventService.findByOrganizerId(organizerId);
        LocalDateTime now = LocalDateTime.now();
        events.forEach(event -> prepareEventForResponse(event, now));
        return ResponseEntity.ok(events);
    }

    private void prepareEventForResponse(Event event, LocalDateTime now) {
        EventServiceImpl.updateEventStatus(event, now);
        String convertedUrl = ImageUrlConverter.convertToAccessibleUrl(event.getImageUrl());
        if (convertedUrl != null) {
            event.setImageUrl(convertedUrl);
        }
    }
}
