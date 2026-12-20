package com.eventqr.controller;

import com.eventqr.dto.EventStatisticsDTO;
import com.eventqr.exception.BusinessValidationException;
import com.eventqr.service.StatisticsService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class StatisticsControllerTest {

    @Mock
    private StatisticsService statisticsService;

    @InjectMocks
    private StatisticsController controller;

    @Test
    void getOrganizerStatistics_shouldReturnStats() {
        EventStatisticsDTO stats = new EventStatisticsDTO(1L, 5, 100);
        when(statisticsService.getOrganizerStatistics(1L)).thenReturn(stats);

        var response = controller.getOrganizerStatistics(1L);

        assertEquals(200, response.getStatusCode().value());
        assertEquals(stats, response.getBody());
    }

    @Test
    void getOrganizerStatistics_whenValidationFails_shouldPropagateBusinessValidationException() {
        when(statisticsService.getOrganizerStatistics(1L))
                .thenThrow(new BusinessValidationException("Thiếu thông tin organizerId"));

        assertThrows(BusinessValidationException.class, () -> controller.getOrganizerStatistics(1L));
    }
}
