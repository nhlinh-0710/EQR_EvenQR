package com.eventqr.controller;

import com.eventqr.dto.CompletedEventResponse;
import com.eventqr.dto.FeedbackReplyRequest;
import com.eventqr.dto.FeedbackRequest;
import com.eventqr.dto.FeedbackResponse;
import com.eventqr.exception.BusinessValidationException;
import com.eventqr.security.AuthenticatedUser;
import com.eventqr.security.SecurityUtils;
import com.eventqr.service.FeedbackService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/api")
public class FeedbackController {

    private final FeedbackService feedbackService;

    @Autowired
    public FeedbackController(FeedbackService feedbackService) {
        this.feedbackService = feedbackService;
    }

    @GetMapping("/feedback/completed-events/{userId}")
    public ResponseEntity<List<CompletedEventResponse>> getCompletedEvents(@PathVariable Long userId) {
        Long resolvedUserId = SecurityUtils.resolveUserId(userId);
        return ResponseEntity.ok(feedbackService.getCompletedEventsForUser(resolvedUserId));
    }

    @PostMapping("/feedback")
    public ResponseEntity<Map<String, Object>> submitFeedback(@RequestBody FeedbackRequest request) {
        if (request != null) {
            request.setUserId(SecurityUtils.resolveUserId(request.getUserId()));
        }
        FeedbackResponse response = feedbackService.submitFeedback(request);
        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "Cảm ơn bạn đã đánh giá!",
                "feedback", response
        ));
    }

    @PostMapping("/event/{eventId}/feedback")
    public ResponseEntity<Map<String, Object>> submitFeedbackForEvent(
            @PathVariable Long eventId,
            @RequestBody Map<String, Object> body
    ) {
        Object userIdObj = body != null ? body.get("userId") : null;
        if (userIdObj == null) {
            throw new BusinessValidationException("Thiếu thông tin userId");
        }
        Object ratingObj = body.get("rating");
        if (ratingObj == null) {
            throw new BusinessValidationException("Thiếu thông tin rating");
        }

        FeedbackRequest request = new FeedbackRequest();
        request.setEventId(eventId);
        request.setUserId(SecurityUtils.resolveUserId(Long.valueOf(userIdObj.toString())));
        request.setRating(Integer.valueOf(ratingObj.toString()));
        if (body.get("comment") != null) {
            request.setComment(body.get("comment").toString());
        }

        FeedbackResponse response = feedbackService.submitFeedback(request);
        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "Cảm ơn bạn đã đánh giá!",
                "feedback", response
        ));
    }

    @GetMapping("/feedback/event/{eventId}")
    public ResponseEntity<List<FeedbackResponse>> getFeedbacksByEvent(@PathVariable Long eventId) {
        return ResponseEntity.ok(feedbackService.getFeedbacksByEventId(eventId));
    }

    @GetMapping("/feedback/user/{userId}")
    public ResponseEntity<List<FeedbackResponse>> getFeedbacksByUser(@PathVariable Long userId) {
        Long resolvedUserId = SecurityUtils.resolveUserId(userId);
        return ResponseEntity.ok(feedbackService.getFeedbacksByUserId(resolvedUserId));
    }

    @GetMapping("/feedback/organizer/{organizerId}")
    public ResponseEntity<List<FeedbackResponse>> getFeedbacksByOrganizer(@PathVariable Long organizerId) {
        Long resolvedOrganizerId = SecurityUtils.resolveOrganizerId(organizerId);
        return ResponseEntity.ok(feedbackService.getFeedbacksByOrganizerId(resolvedOrganizerId));
    }

    @PostMapping("/feedback/{feedbackId}/reply")
    public ResponseEntity<Map<String, Object>> replyFeedback(
            @PathVariable Long feedbackId,
            @RequestBody FeedbackReplyRequest request
    ) {
        Long organizerId = SecurityUtils.resolveOrganizerId(request != null ? request.getOrganizerId() : null);
        if (organizerId == null) {
            throw new BusinessValidationException("Thiếu thông tin organizerId");
        }
        FeedbackResponse response = feedbackService.replyFeedback(
                feedbackId,
                organizerId,
                request != null ? request.getReply() : null
        );
        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "Đã gửi phản hồi thành công!",
                "feedback", response
        ));
    }

    @GetMapping("/feedback/admin/event/{eventId}/export-pdf")
    public ResponseEntity<byte[]> exportFeedbacksPdf(
            @PathVariable Long eventId,
            @RequestHeader(value = "X-Organizer-Id", required = false) Long organizerIdHeader,
            @RequestParam(value = "organizerId", required = false) Long organizerIdParam
    ) {
        Optional<AuthenticatedUser> current = SecurityUtils.getCurrentUser();
        boolean isAdmin = current.map(AuthenticatedUser::isAdmin).orElse(false);
        Long requesterId = current.map(AuthenticatedUser::userId)
                .orElse(organizerIdHeader != null ? organizerIdHeader : organizerIdParam);

        byte[] pdfBytes = feedbackService.exportFeedbacksPdf(eventId, requesterId, isAdmin);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.setContentDispositionFormData("attachment", "feedback_event_" + eventId + ".pdf");
        headers.setContentLength(pdfBytes.length);
        return new ResponseEntity<>(pdfBytes, headers, HttpStatus.OK);
    }
}
