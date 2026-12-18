package com.eventqr.controller;

import com.eventqr.dto.CompletedEventResponse;
import com.eventqr.dto.FeedbackReplyRequest;
import com.eventqr.dto.FeedbackRequest;
import com.eventqr.dto.FeedbackResponse;
import com.eventqr.model.Feedback;
import com.eventqr.repository.FeedbackRepository;
import com.eventqr.security.SecurityUtils;
import com.eventqr.service.FeedbackService;
import com.eventqr.service.PdfExportService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class FeedbackController {

    private static final Logger logger = LoggerFactory.getLogger(FeedbackController.class);

    private final FeedbackService feedbackService;
    private final FeedbackRepository feedbackRepository;
    private final PdfExportService pdfExportService;

    @Autowired
    public FeedbackController(
            FeedbackService feedbackService,
            FeedbackRepository feedbackRepository,
            PdfExportService pdfExportService
    ) {
        this.feedbackService = feedbackService;
        this.feedbackRepository = feedbackRepository;
        this.pdfExportService = pdfExportService != null ? pdfExportService : new PdfExportService();
    }

    public FeedbackController(FeedbackService feedbackService, FeedbackRepository feedbackRepository) {
        this(feedbackService, feedbackRepository, new PdfExportService());
    }

    @GetMapping("/feedback/completed-events/{userId}")
    public ResponseEntity<?> getCompletedEvents(@PathVariable Long userId) {
        try {
            Long resolvedUserId = SecurityUtils.resolveUserId(userId);
            List<CompletedEventResponse> events = feedbackService.getCompletedEventsForUser(resolvedUserId);
            return ResponseEntity.ok(events);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", e.getMessage()));
        }
    }

    @PostMapping("/feedback")
    public ResponseEntity<?> submitFeedback(@RequestBody FeedbackRequest request) {
        try {
            if (request != null) {
                request.setUserId(SecurityUtils.resolveUserId(request.getUserId()));
            }
            FeedbackResponse response = feedbackService.submitFeedback(request);
            return ResponseEntity.ok(Map.of(
                    "success", true,
                    "message", "Cảm ơn bạn đã đánh giá!",
                    "feedback", response
            ));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(Map.of("success", false, "message", e.getMessage()));
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("success", false, "message", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("success", false, "message", "Lỗi server: " + e.getMessage()));
        }
    }

    @PostMapping("/event/{eventId}/feedback")
    public ResponseEntity<?> submitFeedbackForEvent(
            @PathVariable Long eventId,
            @RequestBody Map<String, Object> body
    ) {
        try {
            FeedbackRequest request = new FeedbackRequest();
            request.setEventId(eventId);
            Object userIdObj = body.get("userId");
            if (userIdObj == null) {
                return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                        .body(Map.of("success", false, "message", "Thiếu thông tin userId"));
            }
            request.setUserId(SecurityUtils.resolveUserId(Long.valueOf(userIdObj.toString())));

            Object ratingObj = body.get("rating");
            if (ratingObj == null) {
                return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                        .body(Map.of("success", false, "message", "Thiếu thông tin rating"));
            }
            request.setRating(Integer.valueOf(ratingObj.toString()));

            Object commentObj = body.get("comment");
            if (commentObj != null) {
                request.setComment(commentObj.toString());
            }

            FeedbackResponse response = feedbackService.submitFeedback(request);
            return ResponseEntity.ok(Map.of(
                    "success", true,
                    "message", "Cảm ơn bạn đã đánh giá!",
                    "feedback", response
            ));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(Map.of("success", false, "message", e.getMessage()));
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("success", false, "message", e.getMessage()));
        } catch (Exception e) {
            logger.error("Error submitting event feedback: {}", e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("success", false, "message", "Lỗi server: " + e.getMessage()));
        }
    }

    @GetMapping("/feedback/event/{eventId}")
    public ResponseEntity<?> getFeedbacksByEvent(@PathVariable Long eventId) {
        try {
            List<FeedbackResponse> feedbacks = feedbackService.getFeedbacksByEventId(eventId);
            return ResponseEntity.ok(feedbacks);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", e.getMessage()));
        }
    }

    @GetMapping("/feedback/user/{userId}")
    public ResponseEntity<?> getFeedbacksByUser(@PathVariable Long userId) {
        try {
            Long resolvedUserId = SecurityUtils.resolveUserId(userId);
            List<FeedbackResponse> feedbacks = feedbackService.getFeedbacksByUserId(resolvedUserId);
            return ResponseEntity.ok(feedbacks);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", e.getMessage()));
        }
    }

    @GetMapping("/feedback/organizer/{organizerId}")
    public ResponseEntity<?> getFeedbacksByOrganizer(@PathVariable Long organizerId) {
        try {
            Long resolvedOrganizerId = SecurityUtils.resolveOrganizerId(organizerId);
            List<FeedbackResponse> feedbacks = feedbackService.getFeedbacksByOrganizerId(resolvedOrganizerId);
            return ResponseEntity.ok(feedbacks);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", e.getMessage()));
        }
    }

    @PostMapping("/feedback/{feedbackId}/reply")
    public ResponseEntity<?> replyFeedback(
            @PathVariable Long feedbackId,
            @RequestBody FeedbackReplyRequest request
    ) {
        try {
            Long organizerId = SecurityUtils.resolveOrganizerId(request != null ? request.getOrganizerId() : null);
            if (organizerId == null) {
                return ResponseEntity.badRequest()
                        .body(Map.of("success", false, "message", "Thiếu thông tin organizerId"));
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
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("success", false, "message", "Lỗi server: " + e.getMessage()));
        }
    }

    @GetMapping("/feedback/admin/event/{eventId}/export-pdf")
    public ResponseEntity<byte[]> exportFeedbacksPdf(@PathVariable Long eventId) {
        try {
            List<Feedback> feedbacks = feedbackRepository.findByEventIdOrderByCreatedAtDesc(eventId);
            byte[] pdfBytes = pdfExportService.generateEventFeedbackPdf(eventId, feedbacks);

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_PDF);
            headers.setContentDispositionFormData("attachment", "feedback_event_" + eventId + ".pdf");
            headers.setContentLength(pdfBytes.length);
            return new ResponseEntity<>(pdfBytes, headers, HttpStatus.OK);
        } catch (Exception e) {
            logger.error("Error exporting feedback PDF: {}", e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(null);
        }
    }
}
