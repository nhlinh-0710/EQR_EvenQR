package com.eventqr.controller;

import com.eventqr.exception.ForbiddenOperationException;
import com.eventqr.repository.AccountRepository;
import com.eventqr.repository.CheckinRepository;
import com.eventqr.repository.EventRepository;
import com.eventqr.repository.EventTicketRepository;
import com.eventqr.security.AuthenticatedUser;
import com.eventqr.security.SecurityUtils;
import com.eventqr.service.CheckInService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class CheckInController {

    private static final Logger logger = LoggerFactory.getLogger(CheckInController.class);

    private final CheckInService checkInService;

    @Autowired
    public CheckInController(CheckInService checkInService) {
        this.checkInService = checkInService;
    }

    public CheckInController(
            EventTicketRepository ticketRepo,
            EventRepository eventRepo,
            AccountRepository accountRepo,
            CheckinRepository checkRepo,
            ObjectMapper mapper
    ) {
        this.checkInService = new CheckInService(
                ticketRepo,
                eventRepo,
                accountRepo,
                checkRepo,
                mapper,
                "EventQR_TicketSignatureSecret_ChangeInProduction_2026!"
        );
    }

    @PostMapping("/checkin")
    public ResponseEntity<?> checkInPost(@RequestBody Map<String, String> body) {
        String payload = body != null ? body.get("payload") : null;
        return checkIn(payload);
    }

    @GetMapping("/checkin")
    public ResponseEntity<?> checkIn(@RequestParam("payload") String payloadBase64) {
        try {
            Long scannerOrganizerId = resolveScannerOrganizerId();
            return ResponseEntity.ok(checkInService.checkInByPayload(payloadBase64, scannerOrganizerId));
        } catch (ForbiddenOperationException ex) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(error(ex.getMessage()));
        } catch (IllegalStateException | IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(error(ex.getMessage()));
        } catch (Exception ex) {
            logger.error("Check-in error: {}", ex.getMessage(), ex);
            return ResponseEntity.internalServerError().body(error("Lỗi hệ thống!"));
        }
    }

    @PostMapping("/checkin-by-code")
    public ResponseEntity<?> checkInByCodePost(@RequestBody Map<String, String> body) {
        String code = body != null ? body.get("code") : null;
        return checkInByCode(code);
    }

    @GetMapping("/checkin-by-code")
    public ResponseEntity<?> checkInByCode(@RequestParam("code") String code) {
        try {
            Long scannerOrganizerId = resolveScannerOrganizerId();
            return ResponseEntity.ok(checkInService.checkInByCode(code, scannerOrganizerId));
        } catch (ForbiddenOperationException ex) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(error(ex.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(error(e.getMessage()));
        }
    }

    @GetMapping("/checkin-history")
    public ResponseEntity<?> getCheckinHistory(
            @RequestParam("organizerId") Long organizerId,
            @RequestParam(value = "eventId", required = false) Long eventId
    ) {
        try {
            Long resolvedOrganizerId = SecurityUtils.resolveOrganizerId(organizerId);
            return ResponseEntity.ok(checkInService.getCheckinHistory(resolvedOrganizerId, eventId));
        } catch (ForbiddenOperationException ex) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(error(ex.getMessage()));
        } catch (Exception e) {
            logger.error("Error fetching check-in history: {}", e.getMessage(), e);
            return ResponseEntity.badRequest().body(error("Lỗi khi lấy lịch sử check-in: " + e.getMessage()));
        }
    }

    private Long resolveScannerOrganizerId() {
        return SecurityUtils.getCurrentUser()
                .filter(u -> !u.isAdmin() && u.isOrganizer())
                .map(AuthenticatedUser::userId)
                .orElse(null);
    }

    private Map<String, Object> error(String msg) {
        Map<String, Object> m = new HashMap<>();
        m.put("success", false);
        m.put("message", msg);
        return m;
    }
}
