package com.eventqr.controller;

import com.eventqr.dto.AttendeeResponse;
import com.eventqr.dto.AttendeeStatistics;
import com.eventqr.exception.BusinessValidationException;
import com.eventqr.security.SecurityUtils;
import com.eventqr.service.AttendeeService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
public class AttendeeController {

    private final AttendeeService attendeeService;

    @Autowired
    public AttendeeController(AttendeeService attendeeService) {
        this.attendeeService = attendeeService;
    }

    @GetMapping("/events/{eventId}/attendees")
    public ResponseEntity<List<AttendeeResponse>> getAttendeesByEvent(
            @PathVariable Long eventId,
            @RequestHeader(value = "X-Organizer-Id", required = false) Long organizerIdHeader,
            @RequestParam(value = "organizerId", required = false) Long organizerIdParam
    ) {
        Long organizerId = SecurityUtils.resolveOrganizerId(organizerIdHeader, organizerIdParam);
        if (organizerId == null) {
            throw new BusinessValidationException("Thiếu thông tin organizerId");
        }
        return ResponseEntity.ok(attendeeService.getAttendeesByEventId(eventId, organizerId));
    }

    @GetMapping("/events/{eventId}/attendees/statistics")
    public ResponseEntity<AttendeeStatistics> getEventAttendeeStatistics(
            @PathVariable Long eventId,
            @RequestHeader(value = "X-Organizer-Id", required = false) Long organizerIdHeader,
            @RequestParam(value = "organizerId", required = false) Long organizerIdParam
    ) {
        Long organizerId = SecurityUtils.resolveOrganizerId(organizerIdHeader, organizerIdParam);
        if (organizerId == null) {
            throw new BusinessValidationException("Thiếu thông tin organizerId");
        }
        return ResponseEntity.ok(attendeeService.getAttendeeStatistics(eventId, organizerId));
    }

    @GetMapping("/organizer/{organizerId}/attendees/statistics")
    public ResponseEntity<AttendeeStatistics> getAllEventsAttendeeStatistics(@PathVariable Long organizerId) {
        Long resolvedId = SecurityUtils.resolveOrganizerId(organizerId);
        return ResponseEntity.ok(attendeeService.getAllEventsStatistics(resolvedId));
    }
}
