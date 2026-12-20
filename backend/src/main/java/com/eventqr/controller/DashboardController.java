package com.eventqr.controller;

import com.eventqr.dto.DashboardStatsDTO;
import com.eventqr.model.Event;
import com.eventqr.security.AuthenticatedUser;
import com.eventqr.security.SecurityUtils;
import com.eventqr.service.DashboardService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    private final DashboardService dashboardService;

    @Autowired
    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping("/statistics")
    public ResponseEntity<DashboardStatsDTO> getDashboardStatistics(
            @RequestParam(required = false) Long organizerId
    ) {
        return ResponseEntity.ok(dashboardService.getStatistics(resolveDashboardScope(organizerId)));
    }

    @GetMapping("/recent-events")
    public ResponseEntity<List<Event>> getRecentEvents(
            @RequestParam(required = false) Long organizerId,
            @RequestParam(defaultValue = "5") int limit
    ) {
        return ResponseEntity.ok(dashboardService.getRecentEvents(resolveDashboardScope(organizerId), limit));
    }

    private Long resolveDashboardScope(Long organizerId) {
        if (organizerId != null) {
            return SecurityUtils.resolveOrganizerId(organizerId);
        }
        return SecurityUtils.getCurrentUser()
                .filter(u -> !u.isAdmin())
                .map(AuthenticatedUser::userId)
                .orElse(null);
    }
}
