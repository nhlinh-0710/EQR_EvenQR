package com.eventqr.controller;

import com.eventqr.exception.ForbiddenOperationException;
import com.eventqr.exception.ResourceNotFoundException;
import com.eventqr.service.AdminEventService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdminEventControllerTest {

    @Mock
    private AdminEventService adminEventService;

    @InjectMocks
    private AdminEventController controller;

    @Test
    void deleteEvent_whenEventExists_shouldDelegateAndReturnOk() {
        doNothing().when(adminEventService).deleteEventCascade(1L, 10L, false);

        var response = controller.deleteEvent(1L, 10L);

        assertEquals(200, response.getStatusCode().value());
        Map<String, Object> body = response.getBody();
        assertNotNull(body);
        assertTrue((Boolean) body.get("success"));
        verify(adminEventService).deleteEventCascade(1L, 10L, false);
    }

    @Test
    void deleteEvent_whenEventNotFound_shouldPropagateResourceNotFoundException() {
        doThrow(new ResourceNotFoundException("Không tìm thấy sự kiện có id = 1"))
                .when(adminEventService).deleteEventCascade(1L, 10L, false);

        assertThrows(ResourceNotFoundException.class, () -> controller.deleteEvent(1L, 10L));
    }

    @Test
    void deleteEvent_whenNotOwner_shouldPropagateForbiddenOperationException() {
        doThrow(new ForbiddenOperationException("Bạn không có quyền xóa sự kiện của Ban tổ chức khác"))
                .when(adminEventService).deleteEventCascade(1L, 99L, false);

        assertThrows(ForbiddenOperationException.class, () -> controller.deleteEvent(1L, 99L));
    }
}
