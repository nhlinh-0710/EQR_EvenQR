package com.eventqr.exception;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class GlobalExceptionHandlerTest {

    private GlobalExceptionHandler handler;

    @BeforeEach
    void setUp() {
        handler = new GlobalExceptionHandler();
    }

    @Test
    void handleNotFound_shouldReturn404WithErrorBody() {
        ResponseEntity<Map<String, Object>> resp = handler.handleNotFound(new ResourceNotFoundException("Không tìm thấy"));

        assertEquals(HttpStatus.NOT_FOUND, resp.getStatusCode());
        assertNotNull(resp.getBody());
        assertEquals(false, resp.getBody().get("success"));
        assertEquals("Không tìm thấy", resp.getBody().get("message"));
        assertNotNull(resp.getBody().get("timestamp"));
    }

    @Test
    void handleForbidden_shouldReturn403ForForbiddenAndAccessDenied() {
        ResponseEntity<Map<String, Object>> r1 = handler.handleForbidden(new ForbiddenOperationException("Không có quyền"));
        ResponseEntity<Map<String, Object>> r2 = handler.handleForbidden(new AccessDeniedException("Denied"));

        assertEquals(HttpStatus.FORBIDDEN, r1.getStatusCode());
        assertEquals(false, r1.getBody().get("success"));
        assertEquals(HttpStatus.FORBIDDEN, r2.getStatusCode());
        assertEquals("Denied", r2.getBody().get("message"));
    }

    @Test
    void handleBusinessValidation_shouldReturn400() {
        ResponseEntity<Map<String, Object>> r1 = handler.handleBusinessValidation(new BusinessValidationException("Dữ liệu sai"));
        ResponseEntity<Map<String, Object>> r2 = handler.handleIllegalState(new IllegalStateException("Trạng thái sai"));

        assertEquals(HttpStatus.BAD_REQUEST, r1.getStatusCode());
        assertEquals("Dữ liệu sai", r1.getBody().get("message"));
        assertEquals(HttpStatus.BAD_REQUEST, r2.getStatusCode());
        assertEquals("Trạng thái sai", r2.getBody().get("message"));
    }

    @Test
    void handleMaxUploadSize_shouldReturn413() {
        ResponseEntity<Map<String, Object>> resp = handler.handleMaxUploadSize(new MaxUploadSizeExceededException(10_000_000L));

        assertEquals(HttpStatus.PAYLOAD_TOO_LARGE, resp.getStatusCode());
        assertEquals(false, resp.getBody().get("success"));
        assertTrue(resp.getBody().get("message").toString().contains("10MB"));
    }

    @Test
    void handleUnexpectedException_shouldReturn500WithoutLeakingInternalStackDetails() {
        ResponseEntity<Map<String, Object>> resp = handler.handleUnexpectedException(new RuntimeException("SQL syntax secret"));

        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, resp.getStatusCode());
        assertEquals(false, resp.getBody().get("success"));
        assertFalse(resp.getBody().get("message").toString().contains("SQL syntax secret"));
    }
}
