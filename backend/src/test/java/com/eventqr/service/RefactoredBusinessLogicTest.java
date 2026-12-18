package com.eventqr.service;

import com.eventqr.dto.CheckinResponse;
import com.eventqr.dto.EventRegisterRequest;
import com.eventqr.dto.ProfileUpdateRequest;
import com.eventqr.exception.BusinessValidationException;
import com.eventqr.exception.ForbiddenOperationException;
import com.eventqr.model.Account;
import com.eventqr.model.Event;
import com.eventqr.model.EventTicket;
import com.eventqr.repository.AccountRepository;
import com.eventqr.repository.CheckinRepository;
import com.eventqr.repository.EventRepository;
import com.eventqr.repository.EventTicketRepository;
import com.eventqr.util.QrSignatureUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RefactoredBusinessLogicTest {

    private static final String QR_SECRET = "TestSecret2026!";

    @Mock
    private AccountRepository accountRepository;
    @Mock
    private EventRepository eventRepository;
    @Mock
    private EventTicketRepository ticketRepository;
    @Mock
    private CheckinRepository checkinRepository;
    @Mock
    private NotificationService notificationService;

    @Test
    void registerAccount_whenRoleIsAdmin_shouldRejectPrivilegeEscalation() {
        AuthService authService = new AuthService(accountRepository, new BCryptPasswordEncoder());
        Account malicious = new Account("Attacker", "hacker@test.com", "secret123", "0900000000", "admin");
        when(accountRepository.findByEmail("hacker@test.com")).thenReturn(Optional.empty());

        assertThrows(BusinessValidationException.class, () -> authService.register(malicious));
        verify(accountRepository, never()).save(any());
    }

    @Test
    void updateProfile_whenPasswordValid_shouldUpdateNamePhoneAndPassword() {
        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
        AuthService authService = new AuthService(accountRepository, encoder);

        Account existing = new Account("Old Name", "u@test.com", encoder.encode("oldPass123"), "0111", "user");
        existing.setId(7L);
        when(accountRepository.findById(7L)).thenReturn(Optional.of(existing));
        when(accountRepository.save(any(Account.class))).thenAnswer(inv -> inv.getArgument(0));

        ProfileUpdateRequest req = new ProfileUpdateRequest();
        req.setName("New Name");
        req.setPhone("0999888777");
        req.setCurrentPassword("oldPass123");
        req.setNewPassword("newPass456");

        Account updated = authService.updateProfile(7L, req);
        assertEquals("New Name", updated.getName());
        assertEquals("0999888777", updated.getPhone());
        assertTrue(encoder.matches("newPass456", updated.getPassword()));
    }

    @Test
    void eventRegistration_whenCapacityFull_shouldThrowException() {
        EventRegistrationService regService = new EventRegistrationService(
                ticketRepository, eventRepository, notificationService, checkinRepository, QR_SECRET
        );

        Event fullEvent = new Event();
        fullEvent.setEventId(10L);
        fullEvent.setOrganizerId(1L);
        fullEvent.setTitle("Workshop");
        fullEvent.setStatus("UPCOMING");
        fullEvent.setMaxParticipants(50);
        fullEvent.setStartTime(LocalDateTime.now().plusDays(1));
        fullEvent.setEndTime(LocalDateTime.now().plusDays(1).plusHours(2));

        when(ticketRepository.findByEventIdAndUserId(10L, 5L)).thenReturn(Optional.empty());
        when(ticketRepository.existsByEventIdAndUserId(10L, 5L)).thenReturn(false);
        when(eventRepository.findById(10L)).thenReturn(Optional.of(fullEvent));
        when(ticketRepository.countByEventIdAndCancelledFalse(10L)).thenReturn(50L);

        EventRegisterRequest req = new EventRegisterRequest();
        req.setEventId(10L);
        req.setUserId(5L);
        req.setName("User");
        req.setEmail("u@test.com");

        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> regService.register(req));
        assertTrue(ex.getMessage().contains("tối đa"));
    }

    @Test
    void checkIn_whenTicketCancelled_shouldReject() {
        CheckInService checkInService = new CheckInService(
                ticketRepository, eventRepository, accountRepository, checkinRepository, new ObjectMapper(), QR_SECRET
        );

        EventTicket cancelledTicket = new EventTicket();
        cancelledTicket.setTicketId(1L);
        cancelledTicket.setEventId(10L);
        cancelledTicket.setUserId(100L);
        cancelledTicket.setCancelled(true);

        Event event = new Event();
        event.setEventId(10L);
        event.setOrganizerId(50L);
        event.setStatus("ONGOING");

        Account user = new Account();
        user.setId(100L);

        when(ticketRepository.findById(1L)).thenReturn(Optional.of(cancelledTicket));
        when(eventRepository.findById(10L)).thenReturn(Optional.of(event));
        when(accountRepository.findById(100L)).thenReturn(Optional.of(user));

        String signedQr = QrSignatureUtil.generateSignedQrBase64(1L, 10L, 100L, QR_SECRET);
        IllegalStateException ex = assertThrows(
                IllegalStateException.class,
                () -> checkInService.checkInByPayload(signedQr, 50L)
        );
        assertTrue(ex.getMessage().contains("hủy"));
    }

    @Test
    void checkIn_whenDifferentOrganizerScans_shouldThrowForbidden() {
        CheckInService checkInService = new CheckInService(
                ticketRepository, eventRepository, accountRepository, checkinRepository, new ObjectMapper(), QR_SECRET
        );

        EventTicket ticket = new EventTicket();
        ticket.setTicketId(1L);
        ticket.setEventId(10L);
        ticket.setUserId(100L);
        ticket.setCancelled(false);

        Event event = new Event();
        event.setEventId(10L);
        event.setOrganizerId(50L);

        Account user = new Account();
        user.setId(100L);

        when(ticketRepository.findById(1L)).thenReturn(Optional.of(ticket));
        when(eventRepository.findById(10L)).thenReturn(Optional.of(event));
        when(accountRepository.findById(100L)).thenReturn(Optional.of(user));

        String signedQr = QrSignatureUtil.generateSignedQrBase64(1L, 10L, 100L, QR_SECRET);
        assertThrows(
                ForbiddenOperationException.class,
                () -> checkInService.checkInByPayload(signedQr, 999L)
        );
    }

    @Test
    void checkIn_whenValidSignedQrAndMatchingOrganizer_shouldSucceed() throws Exception {
        CheckInService checkInService = new CheckInService(
                ticketRepository, eventRepository, accountRepository, checkinRepository, new ObjectMapper(), QR_SECRET
        );

        EventTicket ticket = new EventTicket();
        ticket.setTicketId(1L);
        ticket.setEventId(10L);
        ticket.setUserId(100L);
        ticket.setCancelled(false);

        Event event = new Event();
        event.setEventId(10L);
        event.setOrganizerId(50L);
        event.setTitle("Tech Summit");

        Account user = new Account();
        user.setId(100L);
        user.setName("Linh");

        when(ticketRepository.findById(1L)).thenReturn(Optional.of(ticket));
        when(eventRepository.findById(10L)).thenReturn(Optional.of(event));
        when(accountRepository.findById(100L)).thenReturn(Optional.of(user));
        when(checkinRepository.existsByTicket_TicketId(1L)).thenReturn(false);

        String signedQr = QrSignatureUtil.generateSignedQrBase64(1L, 10L, 100L, QR_SECRET);
        CheckinResponse resp = checkInService.checkInByPayload(signedQr, 50L);
        assertNotNull(resp);
        assertEquals("Tech Summit", resp.getEvent().getTitle());
        verify(checkinRepository).save(any());
    }
}
