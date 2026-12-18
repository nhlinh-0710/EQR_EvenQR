package com.eventqr.controller;

import com.eventqr.dto.AttendeeResponse;
import com.eventqr.dto.AttendeeStatistics;
import com.eventqr.service.AttendeeService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AttendeeControllerTest {

    @Mock
    private AttendeeService attendeeService;

    @InjectMocks
    private AttendeeController attendeeController;

    @Test
    void getAttendeesByEvent_whenAuthorized_shouldReturnList() {
        AttendeeResponse sample = new AttendeeResponse(
                1L, 2L, "Nguyen Van A", "a@test.com", "0901234567",
                "Student", "REGULAR", "", LocalDateTime.now(), "CHECKED_IN", LocalDateTime.now(), false
        );
        when(attendeeService.getAttendeesByEventId(10L, 5L)).thenReturn(List.of(sample));

        ResponseEntity<?> resp = attendeeController.getAttendeesByEvent(10L, 5L, null);
        assertEquals(200, resp.getStatusCode().value());
        List<?> list = (List<?>) resp.getBody();
        assertNotNull(list);
        assertEquals(1, list.size());
    }

    @Test
    void getAttendeesByEvent_whenMissingOrganizerId_shouldReturn400() {
        ResponseEntity<?> resp = attendeeController.getAttendeesByEvent(10L, null, null);
        assertEquals(400, resp.getStatusCode().value());
    }

    @Test
    void getEventAttendeeStatistics_whenNotOwner_shouldReturn403() {
        when(attendeeService.getAttendeeStatistics(10L, 99L))
                .thenThrow(new IllegalStateException("Không có quyền"));

        ResponseEntity<?> resp = attendeeController.getEventAttendeeStatistics(10L, null, 99L);
        assertEquals(403, resp.getStatusCode().value());
    }

    @Test
    void getAllEventsAttendeeStatistics_shouldReturnAggregateStats() {
        AttendeeStatistics stats = new AttendeeStatistics(null, "Tất cả sự kiện", 20, 15, 5, 1);
        when(attendeeService.getAllEventsStatistics(5L)).thenReturn(stats);

        ResponseEntity<?> resp = attendeeController.getAllEventsAttendeeStatistics(5L);
        assertEquals(200, resp.getStatusCode().value());
        assertEquals(stats, resp.getBody());
    }
}
