package com.eventqr.service;

import com.eventqr.dto.CheckInHistoryResponse;
import com.eventqr.dto.CheckinResponse;
import com.eventqr.dto.QrCheckinPayload;
import com.eventqr.exception.BusinessValidationException;
import com.eventqr.exception.ForbiddenOperationException;
import com.eventqr.model.Account;
import com.eventqr.model.CheckInHistory;
import com.eventqr.model.Event;
import com.eventqr.model.EventTicket;
import com.eventqr.repository.AccountRepository;
import com.eventqr.repository.CheckinRepository;
import com.eventqr.repository.EventRepository;
import com.eventqr.repository.EventTicketRepository;
import com.eventqr.util.QrSignatureUtil;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class CheckInService {

    private final EventTicketRepository ticketRepo;
    private final EventRepository eventRepo;
    private final AccountRepository accountRepo;
    private final CheckinRepository checkRepo;
    private final ObjectMapper mapper;
    private final String qrHmacSecret;

    @Autowired
    public CheckInService(
            EventTicketRepository ticketRepo,
            EventRepository eventRepo,
            AccountRepository accountRepo,
            CheckinRepository checkRepo,
            ObjectMapper mapper,
            @Value("${qr.hmac-secret:EventQR_TicketSignatureSecret_ChangeInProduction_2026!}") String qrHmacSecret
    ) {
        this.ticketRepo = ticketRepo;
        this.eventRepo = eventRepo;
        this.accountRepo = accountRepo;
        this.checkRepo = checkRepo;
        this.mapper = mapper;
        this.qrHmacSecret = qrHmacSecret;
    }

    @Transactional
    public CheckinResponse checkInByPayload(String payloadBase64, Long scannerOrganizerId) {
        if (payloadBase64 == null || payloadBase64.isBlank()) {
            throw new BusinessValidationException("Thiếu dữ liệu mã QR!");
        }

        String json;
        try {
            json = new String(Base64.getDecoder().decode(payloadBase64.trim()), StandardCharsets.UTF_8);
        } catch (IllegalArgumentException ex) {
            throw new BusinessValidationException("Mã QR không đúng định dạng Base64!");
        }

        QrCheckinPayload payload;
        try {
            payload = mapper.readValue(json, QrCheckinPayload.class);
        } catch (JsonProcessingException ex) {
            throw new BusinessValidationException("Mã QR không đúng định dạng JSON!");
        }

        if (payload == null || payload.getTicketId() == null || payload.getEventId() == null || payload.getUserId() == null) {
            throw new BusinessValidationException("Dữ liệu mã QR không đầy đủ!");
        }

        if (payload.getSig() != null && !payload.getSig().isBlank()) {
            boolean validSig = QrSignatureUtil.verify(
                    payload.getTicketId(),
                    payload.getEventId(),
                    payload.getUserId(),
                    payload.getSig(),
                    qrHmacSecret
            );
            if (!validSig) {
                throw new BusinessValidationException("Chữ ký mã QR không hợp lệ (vé có dấu hiệu giả mạo)!");
            }
        }

        return executeCheckIn(
                payload.getTicketId(),
                payload.getEventId(),
                payload.getUserId(),
                scannerOrganizerId,
                "Vé không thuộc sự kiện này!",
                "Vé này đã check-in trước đó!"
        );
    }

    @Transactional
    public CheckinResponse checkInByCode(String code, Long scannerOrganizerId) {
        if (code == null || code.isBlank()) {
            throw new BusinessValidationException("Mã QR không hợp lệ!");
        }

        String cleaned = code.replace("#", "").trim();
        String[] parts = cleaned.split("-");
        if (parts.length != 3 && parts.length != 4) {
            throw new BusinessValidationException("Mã QR không hợp lệ!");
        }

        Long ticketId;
        Long eventId;
        Long userId;
        try {
            if (!parts[1].toUpperCase().startsWith("E") || !parts[2].toUpperCase().startsWith("U")) {
                throw new BusinessValidationException("Mã QR không hợp lệ!");
            }
            ticketId = Long.parseLong(parts[0]);
            eventId = Long.parseLong(parts[1].substring(1));
            userId = Long.parseLong(parts[2].substring(1));
        } catch (NumberFormatException ex) {
            throw new BusinessValidationException("Mã QR không hợp lệ!");
        }

        if (parts.length == 4) {
            boolean validShortSig = QrSignatureUtil.verifyShortCodeSignature(
                    ticketId, eventId, userId, parts[3], qrHmacSecret
            );
            if (!validShortSig) {
                throw new BusinessValidationException("Chữ ký mã vé không hợp lệ!");
            }
        }

        return executeCheckIn(
                ticketId,
                eventId,
                userId,
                scannerOrganizerId,
                "Mã QR không đúng sự kiện!",
                "Vé này đã check-in!"
        );
    }

    private CheckinResponse executeCheckIn(
            Long ticketId,
            Long eventId,
            Long userId,
            Long scannerOrganizerId,
            String eventMismatchMessage,
            String duplicateMessage
    ) {
        EventTicket ticket = ticketRepo.findById(ticketId)
                .orElseThrow(() -> new BusinessValidationException("Vé không tồn tại!"));
        Event event = eventRepo.findById(eventId)
                .orElseThrow(() -> new BusinessValidationException("Sự kiện không tồn tại!"));

        if (!ticket.getEventId().equals(event.getEventId())) {
            throw new BusinessValidationException(eventMismatchMessage);
        }

        Account user = accountRepo.findById(userId)
                .orElseThrow(() -> new BusinessValidationException("Người dùng không tồn tại!"));

        if (scannerOrganizerId != null && !scannerOrganizerId.equals(event.getOrganizerId())) {
            throw new ForbiddenOperationException("Bạn không có quyền check-in cho sự kiện của Ban tổ chức khác!");
        }

        if (Boolean.TRUE.equals(ticket.getCancelled())) {
            throw new BusinessValidationException("Vé này đã bị hủy, không thể check-in!");
        }

        if (event.getStatus() != null && "CANCELLED".equalsIgnoreCase(event.getStatus())) {
            throw new BusinessValidationException("Sự kiện đã bị hủy, không thể check-in!");
        }

        if (!ticket.getUserId().equals(user.getId())) {
            throw new BusinessValidationException("Thông tin người sở hữu vé không khớp!");
        }

        if (checkRepo.existsByTicket_TicketId(ticket.getTicketId())) {
            throw new BusinessValidationException(duplicateMessage);
        }

        CheckInHistory history = new CheckInHistory(ticket, userId, eventId);
        checkRepo.save(history);

        return new CheckinResponse(event, ticket, user);
    }

    @Transactional(readOnly = true)
    public List<CheckInHistoryResponse> getCheckinHistory(Long organizerId, Long eventId) {
        if (organizerId == null) {
            throw new BusinessValidationException("Thiếu thông tin organizerId");
        }

        List<CheckInHistory> histories = (eventId != null)
                ? checkRepo.findByEventIdAndOrganizerId(eventId, organizerId)
                : checkRepo.findByOrganizerId(organizerId);

        if (histories.isEmpty()) {
            return Collections.emptyList();
        }

        Set<Long> eventIds = histories.stream().map(CheckInHistory::getEventId).filter(Objects::nonNull).collect(Collectors.toSet());
        Set<Long> userIds = histories.stream().map(CheckInHistory::getUserId).filter(Objects::nonNull).collect(Collectors.toSet());

        Map<Long, Event> eventMap = eventRepo.findAllById(eventIds).stream()
                .collect(Collectors.toMap(Event::getEventId, e -> e, (a, b) -> a));
        Map<Long, Account> userMap = accountRepo.findAllById(userIds).stream()
                .collect(Collectors.toMap(Account::getId, u -> u, (a, b) -> a));

        List<CheckInHistoryResponse> result = new ArrayList<>(histories.size());
        for (CheckInHistory history : histories) {
            Event event = eventMap.get(history.getEventId());
            Account user = userMap.get(history.getUserId());
            if (event != null && user != null) {
                result.add(new CheckInHistoryResponse(history, event, user));
            }
        }
        return result;
    }
}
