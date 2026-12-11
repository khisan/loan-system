package com.loan.loan_system.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import com.loan.loan_system.entity.PasswordResetToken;
import com.loan.loan_system.entity.User;
import com.loan.loan_system.repository.PasswordResetTokenRepository;
import com.loan.loan_system.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class PasswordResetServiceTest {

  @Mock
  private UserRepository userRepository;
  @Mock
  private PasswordResetTokenRepository tokenRepository;
  @Mock
  private PasswordEncoder passwordEncoder;
  @Mock
  private EmailService emailService;

  @InjectMocks
  private PasswordResetService service;

  @BeforeEach
  void setUp() {
    ReflectionTestUtils.setField(service, "expiryMinutes", 30L);
  }

  private User user() {
    return User.builder()
        .id(UUID.randomUUID())
        .email("budi@loan.com")
        .password("old-hash")
        .role("staff")
        .build();
  }

  @Test
  void requestResetForUnknownEmailSendsNothing() {
    when(userRepository.findByEmailIgnoreCase("ghost@loan.com")).thenReturn(Optional.empty());

    service.requestReset("ghost@loan.com");

    verify(tokenRepository, never()).save(any());
    verify(emailService, never()).sendPasswordReset(any(), any(), eq(30L));
  }

  @Test
  void requestResetStoresOnlyHashAndEmailsRawToken() {
    User user = user();
    when(userRepository.findByEmailIgnoreCase("budi@loan.com")).thenReturn(Optional.of(user));
    when(tokenRepository.findByUser(user)).thenReturn(List.of());

    service.requestReset(" Budi@Loan.com ");

    ArgumentCaptor<PasswordResetToken> saved = ArgumentCaptor.forClass(PasswordResetToken.class);
    verify(tokenRepository).save(saved.capture());
    ArgumentCaptor<String> raw = ArgumentCaptor.forClass(String.class);
    verify(emailService).sendPasswordReset(eq("budi@loan.com"), raw.capture(), eq(30L));

    assertNotEquals(raw.getValue(), saved.getValue().getTokenHash());
    assertEquals(PasswordResetService.hashToken(raw.getValue()), saved.getValue().getTokenHash());
    assertTrue(saved.getValue().getExpiresAt().isAfter(Instant.now().plus(Duration.ofMinutes(29))));
    assertTrue(saved.getValue().getExpiresAt().isBefore(Instant.now().plus(Duration.ofMinutes(31))));
  }

  @Test
  void resetPasswordChangesPasswordAndConsumesToken() {
    User user = user();
    String rawToken = "raw-token-value";
    PasswordResetToken token = PasswordResetToken.builder()
        .user(user)
        .tokenHash(PasswordResetService.hashToken(rawToken))
        .expiresAt(Instant.now().plus(Duration.ofMinutes(10)))
        .createdAt(Instant.now())
        .build();
    when(tokenRepository.findByTokenHash(PasswordResetService.hashToken(rawToken)))
        .thenReturn(Optional.of(token));
    when(passwordEncoder.encode("newPassword123")).thenReturn("new-hash");
    when(tokenRepository.findByUser(user)).thenReturn(List.of(token));

    service.resetPassword(rawToken, "newPassword123");

    assertEquals("new-hash", user.getPassword());
    assertNotNull(token.getUsedAt());
    verify(userRepository).save(user);
  }

  @Test
  void resetPasswordRejectsExpiredToken() {
    String rawToken = "expired-token";
    PasswordResetToken token = PasswordResetToken.builder()
        .user(user())
        .tokenHash(PasswordResetService.hashToken(rawToken))
        .expiresAt(Instant.now().minus(Duration.ofMinutes(1)))
        .createdAt(Instant.now().minus(Duration.ofMinutes(31)))
        .build();
    when(tokenRepository.findByTokenHash(PasswordResetService.hashToken(rawToken)))
        .thenReturn(Optional.of(token));

    var ex = assertThrows(ResponseStatusException.class,
        () -> service.resetPassword(rawToken, "newPassword123"));
    assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
    verify(passwordEncoder, never()).encode(any());
  }

  @Test
  void resetPasswordRejectsReusedToken() {
    String rawToken = "used-token";
    PasswordResetToken token = PasswordResetToken.builder()
        .user(user())
        .tokenHash(PasswordResetService.hashToken(rawToken))
        .expiresAt(Instant.now().plus(Duration.ofMinutes(10)))
        .usedAt(Instant.now().minus(Duration.ofMinutes(5)))
        .createdAt(Instant.now().minus(Duration.ofMinutes(20)))
        .build();
    when(tokenRepository.findByTokenHash(PasswordResetService.hashToken(rawToken)))
        .thenReturn(Optional.of(token));

    var ex = assertThrows(ResponseStatusException.class,
        () -> service.resetPassword(rawToken, "newPassword123"));
    assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
    verify(passwordEncoder, never()).encode(any());
  }
}
