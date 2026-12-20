package com.eventqr.controller;

import com.eventqr.dto.DashboardStatsDTO;
import com.eventqr.model.Event;
import com.eventqr.service.DashboardService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DashboardControllerTest {

    @Mock
    private DashboardService dashboardService;

    @InjectMocks
    private DashboardController controller;

    @Test
    void getDashboardStatistics_withOrganizerId_shouldReturnStats() {
        DashboardStatsDTO dto = new DashboardStatsDTO(3, 15, 20, 0);
        when(dashboardService.getStatistics(1L)).thenReturn(dto);

        var response = controller.getDashboardStatistics(1L);

        assertEquals(200, response.getStatusCode().value());
        assertEquals(dto, response.getBody());
        verify(dashboardService).getStatistics(1L);
    }

    @Test
    void getDashboardStatistics_withoutOrganizerId_shouldReturnGlobalStats() {
        DashboardStatsDTO dto = new DashboardStatsDTO(10, 50, 100, 0);
        when(dashboardService.getStatistics(null)).thenReturn(dto);

        var response = controller.getDashboardStatistics(null);

        assertEquals(200, response.getStatusCode().value());
        assertEquals(dto, response.getBody());
        verify(dashboardService).getStatistics(null);
    }

    @Test
    void getRecentEvents_withOrganizerId_shouldReturnEvents() {
        Event event = new Event();
        event.setEventId(2L);
        when(dashboardService.getRecentEvents(1L, 5)).thenReturn(List.of(event));

        var response = controller.getRecentEvents(1L, 5);

        assertEquals(200, response.getStatusCode().value());
        assertNotNull(response.getBody());
        assertEquals(1, response.getBody().size());
        assertEquals(2L, response.getBody().get(0).getEventId());
    }

    @Test
    void getRecentEvents_withoutOrganizerId_shouldDelegateWithNull() {
        Event event = new Event();
        event.setEventId(1L);
        when(dashboardService.getRecentEvents(null, 5)).thenReturn(List.of(event));

        var response = controller.getRecentEvents(null, 5);

        assertEquals(200, response.getStatusCode().value());
        assertEquals(1, response.getBody().size());
        verify(dashboardService).getRecentEvents(null, 5);
    }
}
