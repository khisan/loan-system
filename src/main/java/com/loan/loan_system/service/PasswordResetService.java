package com.loan.loan_system.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.loan.loan_system.entity.PasswordResetToken;
import com.loan.loan_system.entity.User;
import com.loan.loan_system.repository.PasswordResetTokenRepository;
import com.loan.loan_system.repository.UserRepository;

import lombok.RequiredArgsConstructor;

/**
 * Password reset flow: the raw token exists only in the emailed link; the
 * database stores its SHA-256 hash. Tokens are single-use and short-lived.
 */
@Service
@RequiredArgsConstructor
public class PasswordResetService {

  private static final SecureRandom RANDOM = new SecureRandom();
  private static final String INVALID_TOKEN_MESSAGE =
      "Token reset tidak valid atau sudah kedaluwarsa.";

  private final UserRepository userRepository;
  private final PasswordResetTokenRepository tokenRepository;
  private final PasswordEncoder passwordEncoder;
  private final EmailService emailService;

  @Value("${app.auth.password-reset-expiry-minutes:30}")
  private long expiryMinutes;

  /**
   * Always completes quietly for unknown emails so the endpoint cannot be
   * used to enumerate registered accounts. Callers return a generic message.
   */
  @Transactional
  public void requestReset(String email) {
    if (email == null || email.isBlank()) {
      return;
    }
    String normalized = email.trim().toLowerCase(Locale.ROOT);
    User user = userRepository.findByEmailIgnoreCase(normalized).orElse(null);
    if (user == null) {
      return;
    }

    Instant now = Instant.now();
    tokenRepository.findByUser(user).stream()
        .filter(token -> token.getUsedAt() == null)
        .forEach(token -> token.setUsedAt(now));

    String rawToken = generateToken();
    tokenRepository.save(PasswordResetToken.builder()
        .user(user)
        .tokenHash(hashToken(rawToken))
        .expiresAt(now.plus(Duration.ofMinutes(expiryMinutes)))
        .createdAt(now)
        .build());

    emailService.sendPasswordReset(user.getEmail(), rawToken, expiryMinutes);
  }

  @Transactional
  public void resetPassword(String rawToken, String newPassword) {
    if (rawToken == null || rawToken.isBlank()
        || newPassword == null || newPassword.length() < 8 || newPassword.length() > 72) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, INVALID_TOKEN_MESSAGE);
    }

    PasswordResetToken token = tokenRepository.findByTokenHash(hashToken(rawToken.trim()))
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, INVALID_TOKEN_MESSAGE));

    Instant now = Instant.now();
    if (token.getUsedAt() != null || !token.getExpiresAt().isAfter(now)) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, INVALID_TOKEN_MESSAGE);
    }

    User user = token.getUser();
    user.setPassword(passwordEncoder.encode(newPassword));
    userRepository.save(user);

    token.setUsedAt(now);
    tokenRepository.findByUser(user).stream()
        .filter(other -> other.getUsedAt() == null)
        .forEach(other -> other.setUsedAt(now));
  }

  private String generateToken() {
    byte[] bytes = new byte[32];
    RANDOM.nextBytes(bytes);
    return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
  }

  static String hashToken(String rawToken) {
    try {
      byte[] hash = MessageDigest.getInstance("SHA-256")
          .digest(rawToken.getBytes(StandardCharsets.UTF_8));
      return HexFormat.of().formatHex(hash);
    } catch (NoSuchAlgorithmException ex) {
      throw new IllegalStateException("SHA-256 tidak tersedia", ex);
    }
  }
}
