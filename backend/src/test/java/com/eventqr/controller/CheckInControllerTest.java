package com.eventqr.controller;

import com.eventqr.dto.CheckInHistoryResponse;
import com.eventqr.dto.CheckinResponse;
import com.eventqr.exception.BusinessValidationException;
import com.eventqr.exception.ForbiddenOperationException;
import com.eventqr.model.Account;
import com.eventqr.model.CheckInHistory;
import com.eventqr.model.Event;
import com.eventqr.model.EventTicket;
import com.eventqr.service.CheckInService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CheckInControllerTest {

    @Mock
    private CheckInService checkInService;

    @InjectMocks
    private CheckInController controller;

    private CheckinResponse sampleResponse;
    private CheckInHistoryResponse sampleHistory;

    @BeforeEach
    void setUp() {
        Event event = new Event();
        event.setEventId(10L);
        event.setOrganizerId(50L);
        event.setTitle("Test Event");

        EventTicket ticket = new EventTicket();
        ticket.setTicketId(1L);
        ticket.setEventId(10L);
        ticket.setUserId(100L);
        ticket.setName("Test User");

        Account user = new Account();
        user.setId(100L);
        user.setName("Test User");
        user.setEmail("test@example.com");

        sampleResponse = new CheckinResponse(event, ticket, user);
        sampleHistory = new CheckInHistoryResponse(new CheckInHistory(ticket, 100L, 10L), event, user);
    }

    @Test
    void checkIn_whenValidPayload_shouldReturnOk() {
        when(checkInService.checkInByPayload("base64-payload", null)).thenReturn(sampleResponse);

        ResponseEntity<?> response = controller.checkIn("base64-payload");

        assertEquals(200, response.getStatusCode().value());
        assertEquals(sampleResponse, response.getBody());
        verify(checkInService).checkInByPayload("base64-payload", null);
    }

    @Test
    void checkInPost_whenValidBody_shouldDelegateToService() {
        when(checkInService.checkInByPayload("base64-payload", null)).thenReturn(sampleResponse);

        ResponseEntity<?> response = controller.checkInPost(Map.of("payload", "base64-payload"));

        assertEquals(200, response.getStatusCode().value());
        assertEquals(sampleResponse, response.getBody());
    }

    @Test
    void checkIn_whenInvalidPayload_shouldPropagateBusinessValidationException() {
        when(checkInService.checkInByPayload("bad", null))
                .thenThrow(new BusinessValidationException("Mã QR không đúng định dạng Base64!"));

        assertThrows(BusinessValidationException.class, () -> controller.checkIn("bad"));
    }

    @Test
    void checkInByCode_whenValidCode_shouldReturnOk() {
        when(checkInService.checkInByCode("#1-E10-U100", null)).thenReturn(sampleResponse);

        ResponseEntity<?> response = controller.checkInByCode("#1-E10-U100");

        assertEquals(200, response.getStatusCode().value());
        assertEquals(sampleResponse, response.getBody());
    }

    @Test
    void checkInByCodePost_whenValidBody_shouldDelegateToService() {
        when(checkInService.checkInByCode("#1-E10-U100", null)).thenReturn(sampleResponse);

        ResponseEntity<?> response = controller.checkInByCodePost(Map.of("code", "#1-E10-U100"));

        assertEquals(200, response.getStatusCode().value());
        assertEquals(sampleResponse, response.getBody());
    }

    @Test
    void checkInByCode_whenUnauthorizedOrganizer_shouldPropagateForbiddenOperationException() {
        when(checkInService.checkInByCode("#1-E10-U100", null))
                .thenThrow(new ForbiddenOperationException("Bạn không có quyền check-in cho sự kiện của Ban tổ chức khác!"));

        assertThrows(ForbiddenOperationException.class, () -> controller.checkInByCode("#1-E10-U100"));
    }

    @Test
    void getCheckinHistory_withOrganizerIdAndEventId_shouldReturnHistoryList() {
        when(checkInService.getCheckinHistory(50L, 10L)).thenReturn(List.of(sampleHistory));

        ResponseEntity<?> response = controller.getCheckinHistory(50L, 10L);

        assertEquals(200, response.getStatusCode().value());
        assertEquals(List.of(sampleHistory), response.getBody());
        verify(checkInService).getCheckinHistory(50L, 10L);
    }

    @Test
    void getCheckinHistory_withoutEventId_shouldReturnAllOrganizerHistory() {
        when(checkInService.getCheckinHistory(50L, null)).thenReturn(List.of(sampleHistory));

        ResponseEntity<?> response = controller.getCheckinHistory(50L, null);

        assertEquals(200, response.getStatusCode().value());
        assertEquals(List.of(sampleHistory), response.getBody());
    }
}
