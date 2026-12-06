package com.loan.loan_system.util;

import java.util.Base64;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Validates and normalizes base64-encoded PNG signatures. */
public final class SignatureUtils {

  public static final int MAX_PNG_BYTES = 1_048_576;
  public static final int MAX_BASE64_LENGTH = 1_500_000;
  public static final String PNG_DATA_URL_PREFIX = "data:image/png;base64,";

  private static final byte[] PNG_MAGIC = new byte[] {
      (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A
  };

  private SignatureUtils() {
  }

  public static boolean hasText(String value) {
    return value != null && !value.isBlank();
  }

  /** Returns raw base64 PNG data, without any data-URL prefix. */
  public static String normalizeAndValidate(String signature) {
    if (!hasText(signature)) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Tanda tangan wajib diisi");
    }

    String normalized = stripDataUrl(signature.trim());
    if (normalized.length() > MAX_BASE64_LENGTH) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Tanda tangan terlalu besar");
    }

    byte[] png = decodePng(normalized);
    if (png.length > MAX_PNG_BYTES) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Tanda tangan terlalu besar");
    }
    return normalized;
  }

  /** Returns decoded PNG bytes. */
  public static byte[] decodePng(String signature) {
    if (!hasText(signature)) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Tanda tangan kosong");
    }
    String normalized = stripDataUrl(signature.trim());
    final byte[] bytes;
    try {
      bytes = Base64.getDecoder().decode(normalized);
    } catch (IllegalArgumentException ex) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Tanda tangan harus base64 PNG yang valid", ex);
    }
    if (!hasPngMagic(bytes)) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Tanda tangan harus berupa gambar PNG");
    }
    return bytes;
  }

  /** Best-effort decode for rendering; returns null instead of failing PDF generation. */
  public static byte[] tryDecodePng(String signature) {
    try {
      return decodePng(signature);
    } catch (Exception ex) {
      return null;
    }
  }

  private static String stripDataUrl(String signature) {
    if (signature.regionMatches(true, 0, PNG_DATA_URL_PREFIX, 0, PNG_DATA_URL_PREFIX.length())) {
      return signature.substring(PNG_DATA_URL_PREFIX.length());
    }
    if (signature.regionMatches(true, 0, "data:image/", 0, "data:image/".length())) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Tanda tangan harus berupa gambar PNG");
    }
    int comma = signature.indexOf(',');
    if (signature.startsWith("data:") && comma >= 0) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Tanda tangan harus berupa gambar PNG");
    }
    return signature;
  }

  private static boolean hasPngMagic(byte[] bytes) {
    if (bytes.length < PNG_MAGIC.length) {
      return false;
    }
    for (int i = 0; i < PNG_MAGIC.length; i++) {
      if (bytes[i] != PNG_MAGIC[i]) {
        return false;
      }
    }
    return true;
  }
}
