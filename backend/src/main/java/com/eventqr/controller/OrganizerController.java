package com.eventqr.controller;

import com.eventqr.dto.OrganizerFeedbackResponse;
import com.eventqr.security.SecurityUtils;
import com.eventqr.service.FeedbackService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/organizer")
public class OrganizerController {

    private final FeedbackService feedbackService;

    @Autowired
    public OrganizerController(FeedbackService feedbackService) {
        this.feedbackService = feedbackService;
    }

    @GetMapping("/{id}/feedback")
    public ResponseEntity<List<OrganizerFeedbackResponse>> getOrganizerFeedbacks(@PathVariable("id") Long organizerId) {
        Long resolvedId = SecurityUtils.resolveOrganizerId(organizerId);
        return ResponseEntity.ok(feedbackService.getOrganizerFeedbacks(resolvedId));
    }
}
