package com.eventqr.service;

import com.eventqr.exception.ForbiddenOperationException;
import com.eventqr.exception.ResourceNotFoundException;
import com.eventqr.model.Event;
import com.eventqr.repository.CheckinRepository;
import com.eventqr.repository.EventRepository;
import com.eventqr.repository.EventTicketRepository;
import com.eventqr.repository.FeedbackRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdminEventServiceTest {

    @Mock
    private EventRepository eventRepository;
    @Mock
    private FeedbackRepository feedbackRepository;
    @Mock
    private EventTicketRepository eventTicketRepository;
    @Mock
    private CheckinRepository checkinRepository;
    @Mock
    private FileStorageService fileStorageService;

    @InjectMocks
    private AdminEventService adminEventService;

    private Event event;

    @BeforeEach
    void setUp() {
        event = new Event();
        event.setEventId(1L);
        event.setOrganizerId(10L);
        event.setTitle("Annual Tech Conf");
        event.setImageUrl("uploads/images/events/banner.jpg");
    }

    @Test
    void deleteEventCascade_whenOwner_shouldDeleteImageAndAllRelatedEntities() {
        when(eventRepository.findById(1L)).thenReturn(Optional.of(event));

        adminEventService.deleteEventCascade(1L, 10L, false);

        verify(fileStorageService).deleteFile("uploads/images/events/banner.jpg");
        verify(feedbackRepository).deleteByEventId(1L);
        verify(checkinRepository).deleteByEventId(1L);
        verify(eventTicketRepository).deleteByEventId(1L);
        verify(eventRepository).deleteById(1L);
    }

    @Test
    void deleteEventCascade_whenAdmin_shouldDeleteOtherOrganizersEvent() {
        when(eventRepository.findById(1L)).thenReturn(Optional.of(event));

        adminEventService.deleteEventCascade(1L, 999L, true);

        verify(feedbackRepository).deleteByEventId(1L);
        verify(checkinRepository).deleteByEventId(1L);
        verify(eventTicketRepository).deleteByEventId(1L);
        verify(eventRepository).deleteById(1L);
    }

    @Test
    void deleteEventCascade_whenNonOwnerAndNotAdmin_shouldThrowForbiddenOperationException() {
        when(eventRepository.findById(1L)).thenReturn(Optional.of(event));

        assertThrows(ForbiddenOperationException.class,
                () -> adminEventService.deleteEventCascade(1L, 99L, false));
        verifyNoInteractions(fileStorageService, feedbackRepository, checkinRepository, eventTicketRepository);
        verify(eventRepository, never()).deleteById(any());
    }

    @Test
    void deleteEventCascade_whenEventNotFound_shouldThrowResourceNotFoundException() {
        when(eventRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> adminEventService.deleteEventCascade(999L, 10L, false));
        verifyNoInteractions(fileStorageService, feedbackRepository, checkinRepository, eventTicketRepository);
    }
}
