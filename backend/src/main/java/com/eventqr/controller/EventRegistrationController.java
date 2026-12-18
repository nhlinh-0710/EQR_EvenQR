package com.eventqr.controller;

import com.eventqr.dto.EventRegisterRequest;
import com.eventqr.dto.UserTicketResponse;
import com.eventqr.model.EventTicket;
import com.eventqr.security.SecurityUtils;
import com.eventqr.service.EventRegistrationService;
import com.eventqr.util.ImageUrlConverter;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class EventRegistrationController {

    private final EventRegistrationService service;

    public EventRegistrationController(EventRegistrationService service) {
        this.service = service;
    }

    @PostMapping("/events/register")
    public ResponseEntity<?> register(@RequestBody EventRegisterRequest req) {
        try {
            if (req != null) {
                req.setUserId(SecurityUtils.resolveUserId(req.getUserId()));
            }
            EventTicket ticket = service.register(req);
            return ResponseEntity.ok(Map.of(
                    "success", true,
                    "ticketId", ticket.getTicketId(),
                    "message", "Đăng ký thành công!"
            ));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of(
                    "success", false,
                    "message", e.getMessage() != null ? e.getMessage() : "Đăng ký thất bại"
            ));
        }
    }

    @GetMapping("/user/{userId}/tickets")
    public ResponseEntity<?> getTickets(@PathVariable Long userId) {
        Long resolvedUserId = SecurityUtils.resolveUserId(userId);
        List<UserTicketResponse> tickets = service.getTicketsOfUser(resolvedUserId);

        tickets.forEach(ticket -> {
            String convertedUrl = ImageUrlConverter.convertToAccessibleUrl(ticket.getImageUrl());
            if (convertedUrl != null) {
                ticket.setImageUrl(convertedUrl);
            }
        });

        return ResponseEntity.ok(tickets);
    }

    @DeleteMapping("/user/{userId}/tickets/{ticketId}")
    public ResponseEntity<?> cancelTicket(
            @PathVariable Long userId,
            @PathVariable Long ticketId
    ) {
        try {
            Long resolvedUserId = SecurityUtils.resolveUserId(userId);
            service.cancelTicket(resolvedUserId, ticketId);
            return ResponseEntity.ok(Map.of(
                    "success", true,
                    "message", "Hủy vé thành công!"
            ));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of(
                    "success", false,
                    "message", e.getMessage() != null ? e.getMessage() : "Hủy vé thất bại"
            ));
        }
    }
}
