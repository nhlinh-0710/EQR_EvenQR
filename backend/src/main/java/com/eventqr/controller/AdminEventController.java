package com.eventqr.controller;

import com.eventqr.security.AuthenticatedUser;
import com.eventqr.security.SecurityUtils;
import com.eventqr.service.AdminEventService;
import org.springframework.beans.factory.annotation.Autowired;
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

    @DeleteMapping("/{eventId}")
    public ResponseEntity<Map<String, Object>> deleteEvent(
            @PathVariable Long eventId,
            @RequestHeader(value = "X-Organizer-Id", required = false) Long organizerIdHeader
    ) {
        Optional<AuthenticatedUser> current = SecurityUtils.getCurrentUser();
        boolean isAdmin = current.map(AuthenticatedUser::isAdmin).orElse(false);
        Long requesterId = current.map(AuthenticatedUser::userId).orElse(organizerIdHeader);

        adminEventService.deleteEventCascade(eventId, requesterId, isAdmin);
        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "Đã xoá sự kiện và toàn bộ dữ liệu liên quan thành công"
        ));
    }
}
