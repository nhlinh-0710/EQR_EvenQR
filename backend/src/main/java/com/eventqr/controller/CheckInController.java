package com.eventqr.controller;

import com.eventqr.security.AuthenticatedUser;
import com.eventqr.security.SecurityUtils;
import com.eventqr.service.CheckInService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api")
public class CheckInController {

    private final CheckInService checkInService;

    @Autowired
    public CheckInController(CheckInService checkInService) {
        this.checkInService = checkInService;
    }

    @PostMapping("/checkin")
    public ResponseEntity<?> checkInPost(@RequestBody Map<String, String> body) {
        String payload = body != null ? body.get("payload") : null;
        return checkIn(payload);
    }

    @GetMapping("/checkin")
    public ResponseEntity<?> checkIn(@RequestParam("payload") String payloadBase64) {
        return ResponseEntity.ok(checkInService.checkInByPayload(payloadBase64, resolveScannerOrganizerId()));
    }

    @PostMapping("/checkin-by-code")
    public ResponseEntity<?> checkInByCodePost(@RequestBody Map<String, String> body) {
        String code = body != null ? body.get("code") : null;
        return checkInByCode(code);
    }

    @GetMapping("/checkin-by-code")
    public ResponseEntity<?> checkInByCode(@RequestParam("code") String code) {
        return ResponseEntity.ok(checkInService.checkInByCode(code, resolveScannerOrganizerId()));
    }

    @GetMapping("/checkin-history")
    public ResponseEntity<?> getCheckinHistory(
            @RequestParam("organizerId") Long organizerId,
            @RequestParam(value = "eventId", required = false) Long eventId
    ) {
        Long resolvedOrganizerId = SecurityUtils.resolveOrganizerId(organizerId);
        return ResponseEntity.ok(checkInService.getCheckinHistory(resolvedOrganizerId, eventId));
    }

    private Long resolveScannerOrganizerId() {
        return SecurityUtils.getCurrentUser()
                .filter(u -> !u.isAdmin() && u.isOrganizer())
                .map(AuthenticatedUser::userId)
                .orElse(null);
    }
}
