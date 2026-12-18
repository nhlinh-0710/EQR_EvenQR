package com.eventqr.controller;

import com.eventqr.dto.DashboardStatsDTO;
import com.eventqr.model.Event;
import com.eventqr.repository.EventRepository;
import com.eventqr.repository.EventTicketRepository;
import com.eventqr.security.SecurityUtils;
import com.eventqr.service.DashboardService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    private static final Logger logger = LoggerFactory.getLogger(DashboardController.class);

    private final DashboardService dashboardService;

    @Autowired
    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    public DashboardController(EventRepository eventRepository, EventTicketRepository ticketRepository) {
        this.dashboardService = new DashboardService(eventRepository, ticketRepository, null);
    }

    @GetMapping("/statistics")
    public ResponseEntity<DashboardStatsDTO> getDashboardStatistics(
            @RequestParam(required = false) Long organizerId
    ) {
        try {
            Long resolvedId = organizerId != null ? SecurityUtils.resolveOrganizerId(organizerId) : null;
            return ResponseEntity.ok(dashboardService.getStatistics(resolvedId));
        } catch (Exception e) {
            logger.error("Error fetching dashboard statistics: {}", e.getMessage(), e);
            return ResponseEntity.internalServerError().build();
        }
    }

    @GetMapping("/recent-events")
    public ResponseEntity<List<Event>> getRecentEvents(
            @RequestParam(required = false) Long organizerId,
            @RequestParam(defaultValue = "5") int limit
    ) {
        try {
            Long resolvedId = organizerId != null ? SecurityUtils.resolveOrganizerId(organizerId) : null;
            return ResponseEntity.ok(dashboardService.getRecentEvents(resolvedId, limit));
        } catch (Exception e) {
            logger.error("Error fetching recent events: {}", e.getMessage(), e);
            return ResponseEntity.internalServerError().build();
        }
    }
}
