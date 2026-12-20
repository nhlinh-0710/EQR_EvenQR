package com.eventqr.controller;

import com.eventqr.dto.EventRequest;
import com.eventqr.exception.BusinessValidationException;
import com.eventqr.exception.ForbiddenOperationException;
import com.eventqr.exception.ResourceNotFoundException;
import com.eventqr.model.Event;
import com.eventqr.service.EventService;
import com.eventqr.service.EventServiceImpl;
import com.eventqr.util.ImageUrlConverter;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EventControllerTest {

    @Mock
    private EventService eventService;

    @InjectMocks
    private EventController eventController;

    private Event createTestEvent() {
        Event event = new Event();
        event.setEventId(1L);
        event.setTitle("Test Event");
        event.setOrganizerId(1L);
        event.setLocation("Test Location");
        event.setImageUrl("test.jpg");
        event.setStartTime(LocalDateTime.now().plusDays(1));
        event.setEndTime(LocalDateTime.now().plusDays(1).plusHours(2));
        event.setStatus("UPCOMING");
        return event;
    }

    private EventRequest createValidEventRequest() {
        EventRequest request = new EventRequest();
        request.setTitle("Test Event");
        request.setEventDate(LocalDateTime.now().plusDays(1));
        request.setLocation("Test Location");
        request.setOrganizerId(1L);
        return request;
    }

    @Test
    void createEvent_whenMissingFields_shouldThrowBusinessValidationException() {
        EventRequest request = new EventRequest();
        request.setTitle(null);
        request.setEventDate(null);
        request.setLocation(null);

        assertThrows(BusinessValidationException.class,
                () -> eventController.createEvent(request, 1L, null));
        verifyNoInteractions(eventService);
    }

    @Test
    void createEvent_whenMissingOrganizerId_shouldThrowBusinessValidationException() {
        EventRequest request = createValidEventRequest();
        request.setOrganizerId(null);

        assertThrows(BusinessValidationException.class,
                () -> eventController.createEvent(request, null, null));
        verifyNoInteractions(eventService);
    }

    @Test
    void createEvent_whenSuccess_shouldReturnCreated() throws Exception {
        EventRequest request = createValidEventRequest();
        Event event = createTestEvent();
        when(eventService.createEvent(any(EventRequest.class))).thenReturn(event);

        try (MockedStatic<EventServiceImpl> eventServiceStatic = mockStatic(EventServiceImpl.class);
             MockedStatic<ImageUrlConverter> imageUrlConverterStatic = mockStatic(ImageUrlConverter.class)) {
            eventServiceStatic.when(() -> EventServiceImpl.updateEventStatus(any(Event.class), any(LocalDateTime.class)))
                    .thenAnswer(invocation -> null);
            imageUrlConverterStatic.when(() -> ImageUrlConverter.convertToAccessibleUrl(anyString()))
                    .thenReturn(null);

            ResponseEntity<Event> response = eventController.createEvent(request, 1L, null);

            assertEquals(HttpStatus.CREATED, response.getStatusCode());
            assertEquals(event, response.getBody());
            verify(eventService).createEvent(request);
        }
    }

    @Test
    void updateEvent_whenMissingOrganizerId_shouldThrowBusinessValidationException() {
        assertThrows(BusinessValidationException.class,
                () -> eventController.updateEvent(1L, new EventRequest(), null, null));
        verifyNoInteractions(eventService);
    }

    @Test
    void updateEvent_whenSuccess_shouldReturnOk() throws Exception {
        EventRequest request = createValidEventRequest();
        Event event = createTestEvent();
        when(eventService.updateEvent(anyLong(), any(EventRequest.class), anyLong())).thenReturn(event);

        try (MockedStatic<EventServiceImpl> eventServiceStatic = mockStatic(EventServiceImpl.class);
             MockedStatic<ImageUrlConverter> imageUrlConverterStatic = mockStatic(ImageUrlConverter.class)) {
            eventServiceStatic.when(() -> EventServiceImpl.updateEventStatus(any(Event.class), any(LocalDateTime.class)))
                    .thenAnswer(invocation -> null);
            imageUrlConverterStatic.when(() -> ImageUrlConverter.convertToAccessibleUrl(anyString()))
                    .thenReturn(null);

            ResponseEntity<Event> response = eventController.updateEvent(1L, request, 1L, null);

            assertEquals(HttpStatus.OK, response.getStatusCode());
            assertEquals(event, response.getBody());
            verify(eventService).updateEvent(1L, request, 1L);
        }
    }

    @Test
    void updateEvent_whenNotOwner_shouldPropagateForbiddenOperationException() throws Exception {
        when(eventService.updateEvent(anyLong(), any(EventRequest.class), anyLong()))
                .thenThrow(new ForbiddenOperationException("Bạn không có quyền chỉnh sửa sự kiện này"));

        assertThrows(ForbiddenOperationException.class,
                () -> eventController.updateEvent(1L, new EventRequest(), 1L, null));
    }

    @Test
    void updateEvent_whenNotFound_shouldPropagateResourceNotFoundException() throws Exception {
        when(eventService.updateEvent(anyLong(), any(EventRequest.class), anyLong()))
                .thenThrow(new ResourceNotFoundException("Không tìm thấy sự kiện có ID: 1"));

        assertThrows(ResourceNotFoundException.class,
                () -> eventController.updateEvent(1L, new EventRequest(), 1L, null));
    }

    @Test
    void deleteEvent_whenSuccess_shouldReturnOk() throws Exception {
        doNothing().when(eventService).deleteEvent(1L, 1L);

        ResponseEntity<Map<String, Object>> response = eventController.deleteEvent(1L, 1L, null);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue((Boolean) response.getBody().get("success"));
        verify(eventService).deleteEvent(1L, 1L);
    }

    @Test
    void deleteEvent_whenMissingOrganizerId_shouldThrowBusinessValidationException() {
        assertThrows(BusinessValidationException.class,
                () -> eventController.deleteEvent(1L, null, null));
        verifyNoInteractions(eventService);
    }

    @Test
    void getEventById_whenSuccessWithOrganizerIdMatch_shouldReturnOk() {
        Event event = createTestEvent();
        when(eventService.getEventById(1L)).thenReturn(event);

        try (MockedStatic<EventServiceImpl> eventServiceStatic = mockStatic(EventServiceImpl.class);
             MockedStatic<ImageUrlConverter> imageUrlConverterStatic = mockStatic(ImageUrlConverter.class)) {
            eventServiceStatic.when(() -> EventServiceImpl.updateEventStatus(any(Event.class), any(LocalDateTime.class)))
                    .thenAnswer(invocation -> null);
            imageUrlConverterStatic.when(() -> ImageUrlConverter.convertToAccessibleUrl(anyString()))
                    .thenReturn(null);

            ResponseEntity<Event> response = eventController.getEventById(1L, 1L, null);

            assertEquals(HttpStatus.OK, response.getStatusCode());
            assertEquals(event, response.getBody());
        }
    }

    @Test
    void getEventById_whenSuccessNoOrganizerId_shouldReturnOk() {
        Event event = createTestEvent();
        when(eventService.getEventById(1L)).thenReturn(event);

        try (MockedStatic<EventServiceImpl> eventServiceStatic = mockStatic(EventServiceImpl.class);
             MockedStatic<ImageUrlConverter> imageUrlConverterStatic = mockStatic(ImageUrlConverter.class)) {
            eventServiceStatic.when(() -> EventServiceImpl.updateEventStatus(any(Event.class), any(LocalDateTime.class)))
                    .thenAnswer(invocation -> null);
            imageUrlConverterStatic.when(() -> ImageUrlConverter.convertToAccessibleUrl(anyString()))
                    .thenReturn(null);

            ResponseEntity<Event> response = eventController.getEventById(1L, null, null);

            assertEquals(HttpStatus.OK, response.getStatusCode());
            assertEquals(event, response.getBody());
        }
    }

    @Test
    void getEventById_whenOrganizerMismatch_shouldThrowForbiddenOperationException() {
        Event event = createTestEvent();
        event.setOrganizerId(2L);
        when(eventService.getEventById(1L)).thenReturn(event);

        try (MockedStatic<EventServiceImpl> eventServiceStatic = mockStatic(EventServiceImpl.class);
             MockedStatic<ImageUrlConverter> imageUrlConverterStatic = mockStatic(ImageUrlConverter.class)) {
            eventServiceStatic.when(() -> EventServiceImpl.updateEventStatus(any(Event.class), any(LocalDateTime.class)))
                    .thenAnswer(invocation -> null);
            imageUrlConverterStatic.when(() -> ImageUrlConverter.convertToAccessibleUrl(anyString()))
                    .thenReturn(null);

            assertThrows(ForbiddenOperationException.class,
                    () -> eventController.getEventById(1L, 1L, null));
        }
    }

    @Test
    void getEventById_whenNotFound_shouldPropagateResourceNotFoundException() {
        when(eventService.getEventById(1L)).thenThrow(new ResourceNotFoundException("Không tìm thấy sự kiện có ID: 1"));

        assertThrows(ResourceNotFoundException.class, () -> eventController.getEventById(1L, null, null));
    }

    @Test
    void getAllEvents_whenSuccess_shouldReturnOk() {
        List<Event> events = List.of(createTestEvent());
        when(eventService.findAll()).thenReturn(events);

        try (MockedStatic<EventServiceImpl> eventServiceStatic = mockStatic(EventServiceImpl.class);
             MockedStatic<ImageUrlConverter> imageUrlConverterStatic = mockStatic(ImageUrlConverter.class)) {
            eventServiceStatic.when(() -> EventServiceImpl.updateEventStatus(any(Event.class), any(LocalDateTime.class)))
                    .thenAnswer(invocation -> null);
            imageUrlConverterStatic.when(() -> ImageUrlConverter.convertToAccessibleUrl(anyString()))
                    .thenReturn(null);

            ResponseEntity<List<Event>> response = eventController.getAllEvents();

            assertEquals(HttpStatus.OK, response.getStatusCode());
            assertEquals(events, response.getBody());
        }
    }

    @Test
    void getMyEvents_whenMissingOrganizerId_shouldThrowBusinessValidationException() {
        assertThrows(BusinessValidationException.class,
                () -> eventController.getMyEvents(null, null));
        verifyNoInteractions(eventService);
    }

    @Test
    void getMyEvents_whenSuccess_shouldReturnOk() {
        List<Event> events = List.of(createTestEvent());
        when(eventService.findByOrganizerId(1L)).thenReturn(events);

        try (MockedStatic<EventServiceImpl> eventServiceStatic = mockStatic(EventServiceImpl.class);
             MockedStatic<ImageUrlConverter> imageUrlConverterStatic = mockStatic(ImageUrlConverter.class)) {
            eventServiceStatic.when(() -> EventServiceImpl.updateEventStatus(any(Event.class), any(LocalDateTime.class)))
                    .thenAnswer(invocation -> null);
            imageUrlConverterStatic.when(() -> ImageUrlConverter.convertToAccessibleUrl(anyString()))
                    .thenReturn(null);

            ResponseEntity<List<Event>> response = eventController.getMyEvents(1L, null);

            assertEquals(HttpStatus.OK, response.getStatusCode());
            assertEquals(events, response.getBody());
        }
    }
}
