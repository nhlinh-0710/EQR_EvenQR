package com.eventqr.util;

import com.fasterxml.jackson.databind.ObjectMapper;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Cryptographic HMAC-SHA256 signer/verifier for QR check-in payloads and manual ticket codes.
 */
public final class QrSignatureUtil {

    private static final String HMAC_ALGO = "HmacSHA256";
    private static final String DEFAULT_SECRET = "EventQR_TicketSignatureSecret_ChangeInProduction_2026!";
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private QrSignatureUtil() {
    }

    public static String sign(Long ticketId, Long eventId, Long userId, String secret) {
        String effectiveSecret = (secret == null || secret.isBlank()) ? DEFAULT_SECRET : secret;
        String canonical = ticketId + ":" + eventId + ":" + userId;
        try {
            Mac mac = Mac.getInstance(HMAC_ALGO);
            mac.init(new SecretKeySpec(effectiveSecret.getBytes(StandardCharsets.UTF_8), HMAC_ALGO));
            byte[] raw = mac.doFinal(canonical.getBytes(StandardCharsets.UTF_8));
            return bytesToHex(raw).substring(0, 16);
        } catch (Exception e) {
            throw new IllegalStateException("Không thể tạo chữ ký mã QR", e);
        }
    }

    public static boolean verify(Long ticketId, Long eventId, Long userId, String signature, String secret) {
        if (ticketId == null || eventId == null || userId == null || signature == null || signature.isBlank()) {
            return false;
        }
        String expected = sign(ticketId, eventId, userId, secret);
        return MessageDigest.isEqual(
                expected.toLowerCase().getBytes(StandardCharsets.UTF_8),
                signature.trim().toLowerCase().getBytes(StandardCharsets.UTF_8)
        );
    }

    public static String generateSignedQrBase64(Long ticketId, Long eventId, Long userId, String secret) {
        try {
            String sig = sign(ticketId, eventId, userId, secret);
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("ticket_id", ticketId);
            payload.put("event_id", eventId);
            payload.put("user_id", userId);
            payload.put("sig", sig);
            String json = MAPPER.writeValueAsString(payload);
            return Base64.getEncoder().encodeToString(json.getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            throw new IllegalStateException("Không thể tạo payload QR", e);
        }
    }

    public static String generateSignedTicketCode(Long ticketId, Long eventId, Long userId, String secret) {
        String shortSig = sign(ticketId, eventId, userId, secret).substring(0, 6).toUpperCase();
        return String.format("#%d-E%d-U%d-%s", ticketId, eventId, userId, shortSig);
    }

    public static boolean verifyShortCodeSignature(Long ticketId, Long eventId, Long userId, String shortSig, String secret) {
        if (shortSig == null || shortSig.isBlank()) {
            return false;
        }
        String expectedShort = sign(ticketId, eventId, userId, secret).substring(0, 6);
        return MessageDigest.isEqual(
                expectedShort.toUpperCase().getBytes(StandardCharsets.UTF_8),
                shortSig.trim().toUpperCase().getBytes(StandardCharsets.UTF_8)
        );
    }

    private static String bytesToHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            sb.append(String.format("%02x", b));
        }
        return sb.toString();
    }
}
