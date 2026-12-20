package com.eventqr.controller;

import com.eventqr.dto.EventStatisticsDTO;
import com.eventqr.security.SecurityUtils;
import com.eventqr.service.StatisticsService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/statistics")
public class StatisticsController {

    private final StatisticsService statisticsService;

    @Autowired
    public StatisticsController(StatisticsService statisticsService) {
        this.statisticsService = statisticsService;
    }

    @GetMapping("/organizer/{organizerId}")
    public ResponseEntity<EventStatisticsDTO> getOrganizerStatistics(@PathVariable Long organizerId) {
        Long resolvedId = SecurityUtils.resolveOrganizerId(organizerId);
        return ResponseEntity.ok(statisticsService.getOrganizerStatistics(resolvedId));
    }
}
