package com.eventqr.controller;

import com.eventqr.exception.ForbiddenOperationException;
import com.eventqr.exception.ResourceNotFoundException;
import com.eventqr.model.Notification;
import com.eventqr.service.NotificationService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NotificationControllerTest {

    @Mock
    private NotificationService notificationService;

    @InjectMocks
    private NotificationController controller;

    @Test
    void getNotificationsByUserId_shouldReturnNotifications() {
        List<Notification> notifications = List.of(new Notification(), new Notification());
        when(notificationService.getNotificationsByUserId(1L)).thenReturn(notifications);

        var response = controller.getNotificationsByUserId(1L);

        assertEquals(200, response.getStatusCode().value());
        assertEquals(notifications, response.getBody());
    }

    @Test
    void getUnreadNotifications_shouldReturnUnread() {
        List<Notification> unread = List.of(new Notification());
        when(notificationService.getUnreadNotifications(1L)).thenReturn(unread);

        var response = controller.getUnreadNotifications(1L);

        assertEquals(200, response.getStatusCode().value());
        assertEquals(unread, response.getBody());
    }

    @Test
    void countUnreadNotifications_shouldReturnCount() {
        when(notificationService.countUnreadNotifications(1L)).thenReturn(5L);

        var response = controller.countUnreadNotifications(1L);

        assertEquals(200, response.getStatusCode().value());
        Map<String, Long> body = response.getBody();
        assertNotNull(body);
        assertEquals(5L, body.get("count"));
    }

    @Test
    void markAsRead_shouldReturnOk() {
        doNothing().when(notificationService).markAsRead(1L, 1L);

        var response = controller.markAsRead(1L, 1L);

        assertEquals(200, response.getStatusCode().value());
        Map<String, Object> body = response.getBody();
        assertNotNull(body);
        assertTrue((Boolean) body.get("success"));
    }

    @Test
    void markAsRead_whenForbidden_shouldPropagateForbiddenOperationException() {
        doThrow(new ForbiddenOperationException("no permission")).when(notificationService).markAsRead(1L, 1L);

        assertThrows(ForbiddenOperationException.class, () -> controller.markAsRead(1L, 1L));
    }

    @Test
    void markAsRead_whenNotFound_shouldPropagateResourceNotFoundException() {
        doThrow(new ResourceNotFoundException("not found")).when(notificationService).markAsRead(99L, 1L);

        assertThrows(ResourceNotFoundException.class, () -> controller.markAsRead(99L, 1L));
    }

    @Test
    void markAllAsRead_shouldReturnUpdatedCount() {
        when(notificationService.markAllAsRead(1L)).thenReturn(4);

        var response = controller.markAllAsRead(1L);

        assertEquals(200, response.getStatusCode().value());
        Map<String, Object> body = response.getBody();
        assertNotNull(body);
        assertTrue((Boolean) body.get("success"));
        assertEquals(4, body.get("updated"));
    }
}
