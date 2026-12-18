package com.eventqr.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class QrSignatureUtilTest {

    private static final String SECRET = "UnitTestQrHmacSecret2026!";

    @Test
    void signAndVerify_shouldValidateAuthenticTicketAndRejectTampering() {
        String sig = QrSignatureUtil.sign(10L, 20L, 30L, SECRET);
        assertNotNull(sig);
        assertEquals(16, sig.length());

        assertTrue(QrSignatureUtil.verify(10L, 20L, 30L, sig, SECRET));
        assertFalse(QrSignatureUtil.verify(11L, 20L, 30L, sig, SECRET));
        assertFalse(QrSignatureUtil.verify(10L, 21L, 30L, sig, SECRET));
        assertFalse(QrSignatureUtil.verify(10L, 20L, 31L, sig, SECRET));
        assertFalse(QrSignatureUtil.verify(10L, 20L, 30L, "0000000000000000", SECRET));
        assertFalse(QrSignatureUtil.verify(null, 20L, 30L, sig, SECRET));
    }

    @Test
    void generateSignedTicketCode_shouldVerifyShortSignature() {
        String code = QrSignatureUtil.generateSignedTicketCode(5L, 8L, 12L, SECRET);
        assertTrue(code.startsWith("#5-E8-U12-"));

        String[] parts = code.replace("#", "").split("-");
        assertEquals(4, parts.length);
        assertTrue(QrSignatureUtil.verifyShortCodeSignature(5L, 8L, 12L, parts[3], SECRET));
        assertFalse(QrSignatureUtil.verifyShortCodeSignature(5L, 8L, 99L, parts[3], SECRET));
    }

    @Test
    void generateSignedQrBase64_shouldProduceNonEmptyBase64() {
        String encoded = QrSignatureUtil.generateSignedQrBase64(1L, 2L, 3L, SECRET);
        assertNotNull(encoded);
        assertFalse(encoded.isBlank());
    }
}
