package com.loan.loan_system.util;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

class SignatureUtilsTest {

  private static final String PNG_1PX =
      "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg==";

  @Test
  void acceptsRawBase64Png() {
    assertEquals(PNG_1PX, SignatureUtils.normalizeAndValidate(PNG_1PX));
    assertTrue(SignatureUtils.decodePng(PNG_1PX).length > 0);
  }

  @Test
  void acceptsPngDataUrlAndStripsPrefix() {
    String dataUrl = SignatureUtils.PNG_DATA_URL_PREFIX + PNG_1PX;
    assertEquals(PNG_1PX, SignatureUtils.normalizeAndValidate(dataUrl));
  }

  @Test
  void rejectsMissingSignature() {
    assertThrows(ResponseStatusException.class, () -> SignatureUtils.normalizeAndValidate("  "));
    assertThrows(ResponseStatusException.class, () -> SignatureUtils.normalizeAndValidate(null));
  }

  @Test
  void rejectsInvalidBase64() {
    assertThrows(ResponseStatusException.class, () -> SignatureUtils.normalizeAndValidate("not-base64!!"));
  }

  @Test
  void rejectsNonPngImage() {
    String base64Text = Base64.getEncoder().encodeToString("hello".getBytes(StandardCharsets.UTF_8));
    assertThrows(ResponseStatusException.class, () -> SignatureUtils.normalizeAndValidate(base64Text));
  }

  @Test
  void rejectsNonPngDataUrl() {
    assertThrows(ResponseStatusException.class,
        () -> SignatureUtils.normalizeAndValidate("data:image/jpeg;base64," + PNG_1PX));
  }

  @Test
  void pdfRenderingUsesSafeFallback() {
    assertTrue(SignatureUtils.tryDecodePng("not-base64!!") == null);
    assertDoesNotThrow(() -> SignatureUtils.tryDecodePng(""));
  }
}
