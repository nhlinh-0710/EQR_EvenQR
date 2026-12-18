package com.eventqr.controller;

import com.eventqr.dto.AttendeeResponse;
import com.eventqr.dto.AttendeeStatistics;
import com.eventqr.security.SecurityUtils;
import com.eventqr.service.AttendeeService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class AttendeeController {

    private final AttendeeService attendeeService;

    @Autowired
    public AttendeeController(AttendeeService attendeeService) {
        this.attendeeService = attendeeService;
    }

    @GetMapping("/events/{eventId}/attendees")
    public ResponseEntity<?> getAttendeesByEvent(
            @PathVariable Long eventId,
            @RequestHeader(value = "X-Organizer-Id", required = false) Long organizerIdHeader,
            @RequestParam(value = "organizerId", required = false) Long organizerIdParam
    ) {
        Long organizerId = SecurityUtils.resolveOrganizerId(organizerIdHeader, organizerIdParam);
        if (organizerId == null) {
            return ResponseEntity.badRequest()
                    .body(Map.of("success", false, "message", "Thiếu thông tin organizerId"));
        }
        try {
            List<AttendeeResponse> attendees = attendeeService.getAttendeesByEventId(eventId, organizerId);
            return ResponseEntity.ok(attendees);
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("success", false, "message", e.getMessage()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("success", false, "message", e.getMessage()));
        }
    }

    @GetMapping("/events/{eventId}/attendees/statistics")
    public ResponseEntity<?> getEventAttendeeStatistics(
            @PathVariable Long eventId,
            @RequestHeader(value = "X-Organizer-Id", required = false) Long organizerIdHeader,
            @RequestParam(value = "organizerId", required = false) Long organizerIdParam
    ) {
        Long organizerId = SecurityUtils.resolveOrganizerId(organizerIdHeader, organizerIdParam);
        if (organizerId == null) {
            return ResponseEntity.badRequest()
                    .body(Map.of("success", false, "message", "Thiếu thông tin organizerId"));
        }
        try {
            AttendeeStatistics stats = attendeeService.getAttendeeStatistics(eventId, organizerId);
            return ResponseEntity.ok(stats);
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("success", false, "message", e.getMessage()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("success", false, "message", e.getMessage()));
        }
    }

    @GetMapping("/organizer/{organizerId}/attendees/statistics")
    public ResponseEntity<?> getAllEventsAttendeeStatistics(@PathVariable Long organizerId) {
        Long resolvedId = SecurityUtils.resolveOrganizerId(organizerId);
        return ResponseEntity.ok(attendeeService.getAllEventsStatistics(resolvedId));
    }
}
