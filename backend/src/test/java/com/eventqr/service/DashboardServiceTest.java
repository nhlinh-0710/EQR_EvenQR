package com.eventqr.service;

import com.eventqr.dto.DashboardStatsDTO;
import com.eventqr.model.Event;
import com.eventqr.model.EventTicket;
import com.eventqr.repository.CheckinRepository;
import com.eventqr.repository.EventRepository;
import com.eventqr.repository.EventTicketRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DashboardServiceTest {

    @Mock
    private EventRepository eventRepository;
    @Mock
    private EventTicketRepository ticketRepository;
    @Mock
    private CheckinRepository checkinRepository;

    @InjectMocks
    private DashboardService dashboardService;

    @Test
    void getStatistics_withOrganizerId_shouldCountUncancelledTicketsAndCheckinsInBatch() {
        LocalDateTime now = LocalDateTime.now();
        Event upcoming = new Event();
        upcoming.setEventId(1L);
        upcoming.setStartTime(now.plusDays(1));
        upcoming.setEndTime(now.plusDays(2));
        upcoming.setStatus("UPCOMING");

        Event ended = new Event();
        ended.setEventId(2L);
        ended.setStartTime(now.minusDays(2));
        ended.setEndTime(now.minusDays(1));
        ended.setStatus("COMPLETED");

        EventTicket active1 = new EventTicket();
        active1.setEventId(1L);
        active1.setCancelled(false);

        EventTicket cancelled = new EventTicket();
        cancelled.setEventId(1L);
        cancelled.setCancelled(true);

        EventTicket active2 = new EventTicket();
        active2.setEventId(2L);
        active2.setCancelled(false);

        when(eventRepository.findByOrganizerIdOrderByCreatedAtDesc(10L)).thenReturn(List.of(upcoming, ended));
        when(ticketRepository.findByEventIdIn(List.of(1L, 2L))).thenReturn(List.of(active1, cancelled, active2));
        when(checkinRepository.countByEventIdIn(List.of(1L, 2L))).thenReturn(1L);

        DashboardStatsDTO stats = dashboardService.getStatistics(10L);

        assertEquals(1, stats.getActiveEvents());
        assertEquals(2, stats.getTotalTicketsSold());
        assertEquals(1, stats.getTotalAttendees());
    }

    @Test
    void getStatistics_withOrganizerHavingNoEvents_shouldReturnZerosWithoutTicketQuery() {
        when(eventRepository.findByOrganizerIdOrderByCreatedAtDesc(10L)).thenReturn(List.of());

        DashboardStatsDTO stats = dashboardService.getStatistics(10L);

        assertEquals(0, stats.getActiveEvents());
        assertEquals(0, stats.getTotalTicketsSold());
        assertEquals(0, stats.getTotalAttendees());
        verifyNoInteractions(ticketRepository, checkinRepository);
    }

    @Test
    void getStatistics_withoutOrganizerId_shouldUseGlobalCounts() {
        LocalDateTime now = LocalDateTime.now();
        Event active = new Event();
        active.setEventId(1L);
        active.setStartTime(now.minusHours(1));
        active.setEndTime(now.plusHours(2));
        active.setStatus("ONGOING");

        when(eventRepository.findAll()).thenReturn(List.of(active));
        when(ticketRepository.countByCancelledFalse()).thenReturn(12L);
        when(checkinRepository.count()).thenReturn(8L);

        DashboardStatsDTO stats = dashboardService.getStatistics(null);

        assertEquals(1, stats.getActiveEvents());
        assertEquals(12, stats.getTotalTicketsSold());
        assertEquals(8, stats.getTotalAttendees());
    }

    @Test
    void getRecentEvents_shouldSortByStartTimeAndClampLimit() {
        LocalDateTime now = LocalDateTime.now();
        Event later = new Event();
        later.setEventId(1L);
        later.setStartTime(now.plusDays(5));
        later.setEndTime(now.plusDays(6));
        later.setStatus("UPCOMING");

        Event sooner = new Event();
        sooner.setEventId(2L);
        sooner.setStartTime(now.plusDays(1));
        sooner.setEndTime(now.plusDays(2));
        sooner.setStatus("UPCOMING");

        when(eventRepository.findByOrganizerIdOrderByCreatedAtDesc(10L)).thenReturn(List.of(later, sooner));

        List<Event> result = dashboardService.getRecentEvents(10L, 1);

        assertEquals(1, result.size());
        assertEquals(2L, result.get(0).getEventId());
    }
}
