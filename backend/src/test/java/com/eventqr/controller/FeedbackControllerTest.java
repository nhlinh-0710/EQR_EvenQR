package com.eventqr.controller;

import com.eventqr.dto.CompletedEventResponse;
import com.eventqr.dto.FeedbackReplyRequest;
import com.eventqr.dto.FeedbackRequest;
import com.eventqr.dto.FeedbackResponse;
import com.eventqr.exception.BusinessValidationException;
import com.eventqr.exception.ForbiddenOperationException;
import com.eventqr.exception.ResourceNotFoundException;
import com.eventqr.service.FeedbackService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FeedbackControllerTest {

    @Mock
    private FeedbackService feedbackService;

    @InjectMocks
    private FeedbackController feedbackController;

    private FeedbackResponse createFeedbackResponse() {
        FeedbackResponse r = new FeedbackResponse();
        r.setFeedbackId(1L);
        r.setEventId(100L);
        r.setEventTitle("Test Event");
        r.setUserId(1L);
        r.setUserName("Test User");
        r.setRating(5);
        r.setComment("Great event!");
        r.setCreatedAt(LocalDateTime.now());
        return r;
    }

    private CompletedEventResponse createCompletedEventResponse() {
        return new CompletedEventResponse(100L, "Test Event", "Location", null,
                LocalDateTime.now().minusDays(2), LocalDateTime.now().minusDays(1),
                "COMPLETED", 1L, LocalDateTime.now().minusDays(3), false);
    }

    @Test
    void getCompletedEvents_whenSuccess_shouldReturnOk() {
        List<CompletedEventResponse> events = List.of(createCompletedEventResponse());
        when(feedbackService.getCompletedEventsForUser(1L)).thenReturn(events);

        ResponseEntity<List<CompletedEventResponse>> response = feedbackController.getCompletedEvents(1L);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(events, response.getBody());
    }

    @Test
    void submitFeedback_whenSuccess_shouldReturnOk() {
        FeedbackResponse fbResponse = createFeedbackResponse();
        FeedbackRequest request = new FeedbackRequest(100L, 1L, 5, "Great event!");
        when(feedbackService.submitFeedback(any(FeedbackRequest.class))).thenReturn(fbResponse);

        ResponseEntity<Map<String, Object>> response = feedbackController.submitFeedback(request);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        Map<String, Object> body = response.getBody();
        assertNotNull(body);
        assertTrue((Boolean) body.get("success"));
        assertEquals("Cảm ơn bạn đã đánh giá!", body.get("message"));
        assertEquals(fbResponse, body.get("feedback"));
    }

    @Test
    void submitFeedback_whenInvalid_shouldPropagateBusinessValidationException() {
        FeedbackRequest request = new FeedbackRequest(100L, 1L, 99, "Invalid");
        when(feedbackService.submitFeedback(any(FeedbackRequest.class)))
                .thenThrow(new BusinessValidationException("Rating phải từ 1 đến 5"));

        assertThrows(BusinessValidationException.class, () -> feedbackController.submitFeedback(request));
    }

    @Test
    void submitFeedbackForEvent_whenMissingUserId_shouldThrowBusinessValidationException() {
        assertThrows(BusinessValidationException.class,
                () -> feedbackController.submitFeedbackForEvent(100L, Map.of("rating", 5)));
        verifyNoInteractions(feedbackService);
    }

    @Test
    void submitFeedbackForEvent_whenMissingRating_shouldThrowBusinessValidationException() {
        assertThrows(BusinessValidationException.class,
                () -> feedbackController.submitFeedbackForEvent(100L, Map.of("userId", 1)));
        verifyNoInteractions(feedbackService);
    }

    @Test
    void submitFeedbackForEvent_whenValid_shouldReturnOk() {
        FeedbackResponse fbResponse = createFeedbackResponse();
        when(feedbackService.submitFeedback(any(FeedbackRequest.class))).thenReturn(fbResponse);

        ResponseEntity<Map<String, Object>> response = feedbackController.submitFeedbackForEvent(
                100L, Map.of("userId", 1, "rating", 5, "comment", "Awesome")
        );

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertTrue((Boolean) response.getBody().get("success"));
    }

    @Test
    void getFeedbacksByEvent_shouldReturnOk() {
        List<FeedbackResponse> list = List.of(createFeedbackResponse());
        when(feedbackService.getFeedbacksByEventId(100L)).thenReturn(list);

        ResponseEntity<List<FeedbackResponse>> response = feedbackController.getFeedbacksByEvent(100L);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(list, response.getBody());
    }

    @Test
    void getFeedbacksByUser_shouldReturnOk() {
        List<FeedbackResponse> list = List.of(createFeedbackResponse());
        when(feedbackService.getFeedbacksByUserId(1L)).thenReturn(list);

        ResponseEntity<List<FeedbackResponse>> response = feedbackController.getFeedbacksByUser(1L);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(list, response.getBody());
    }

    @Test
    void getFeedbacksByOrganizer_shouldReturnOk() {
        List<FeedbackResponse> list = List.of(createFeedbackResponse());
        when(feedbackService.getFeedbacksByOrganizerId(10L)).thenReturn(list);

        ResponseEntity<List<FeedbackResponse>> response = feedbackController.getFeedbacksByOrganizer(10L);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(list, response.getBody());
    }

    @Test
    void replyFeedback_whenValid_shouldReturnOk() {
        FeedbackResponse fbResponse = createFeedbackResponse();
        FeedbackReplyRequest request = new FeedbackReplyRequest();
        request.setOrganizerId(10L);
        request.setReply("Thank you!");
        when(feedbackService.replyFeedback(1L, 10L, "Thank you!")).thenReturn(fbResponse);

        ResponseEntity<Map<String, Object>> response = feedbackController.replyFeedback(1L, request);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertTrue((Boolean) response.getBody().get("success"));
    }

    @Test
    void replyFeedback_whenMissingOrganizerId_shouldThrowBusinessValidationException() {
        FeedbackReplyRequest request = new FeedbackReplyRequest();
        request.setReply("Thank you!");

        assertThrows(BusinessValidationException.class, () -> feedbackController.replyFeedback(1L, request));
        verifyNoInteractions(feedbackService);
    }

    @Test
    void exportFeedbacksPdf_whenAuthorized_shouldReturnPdfResponse() {
        byte[] pdfBytes = "%PDF-1.4 test".getBytes();
        when(feedbackService.exportFeedbacksPdf(100L, 10L, false)).thenReturn(pdfBytes);

        ResponseEntity<byte[]> response = feedbackController.exportFeedbacksPdf(100L, 10L, null);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(MediaType.APPLICATION_PDF, response.getHeaders().getContentType());
        assertArrayEquals(pdfBytes, response.getBody());
        assertEquals(pdfBytes.length, response.getHeaders().getContentLength());
        verify(feedbackService).exportFeedbacksPdf(100L, 10L, false);
    }

    @Test
    void exportFeedbacksPdf_whenUnauthorized_shouldPropagateForbiddenOperationException() {
        when(feedbackService.exportFeedbacksPdf(100L, 99L, false))
                .thenThrow(new ForbiddenOperationException("Không có quyền"));

        assertThrows(ForbiddenOperationException.class,
                () -> feedbackController.exportFeedbacksPdf(100L, null, 99L));
    }

    @Test
    void exportFeedbacksPdf_whenEventNotFound_shouldPropagateResourceNotFoundException() {
        when(feedbackService.exportFeedbacksPdf(999L, 10L, false))
                .thenThrow(new ResourceNotFoundException("Sự kiện không tồn tại"));

        assertThrows(ResourceNotFoundException.class,
                () -> feedbackController.exportFeedbacksPdf(999L, 10L, null));
    }
}
