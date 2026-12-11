package com.loan.loan_system.controller;

import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import com.loan.loan_system.dto.request.ForgotPasswordRequest;
import com.loan.loan_system.dto.request.LoginRequest;
import com.loan.loan_system.dto.request.RegisterRequest;
import com.loan.loan_system.dto.request.ResetPasswordRequest;
import com.loan.loan_system.service.AuthService;
import com.loan.loan_system.service.PasswordResetService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import com.loan.loan_system.dto.response.ApiResponse;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
  @Autowired
  private AuthService authService;

  @Autowired
  private PasswordResetService passwordResetService;

  @PostMapping("/register")
  public ResponseEntity<ApiResponse<String>> register(@RequestBody RegisterRequest request) {
    if (authService.register(request.getEmail(), request.getPassword())) {
      return ResponseEntity.ok(ApiResponse.success("Register berhasil", "Register berhasil"));
    } else {
      return ResponseEntity.status(400).body(ApiResponse.failure("Register gagal"));
    }
  }

  @PostMapping("/login")
  public ResponseEntity<ApiResponse<String>> login(@RequestBody LoginRequest request) {
    String token = authService.login(request.getEmail(), request.getPassword(), request.getRememberMe());
    if (token != null) {
      return ResponseEntity.ok(ApiResponse.success("Login berhasil", token));
    } else {
      return ResponseEntity.status(400).body(ApiResponse.failure("Login gagal: Periksa kembali email dan password anda"));
    }
  }

  /** Generic response either way, so the endpoint cannot enumerate accounts. */
  @PostMapping("/forgot-password")
  public ResponseEntity<ApiResponse<String>> forgotPassword(
      @Valid @RequestBody ForgotPasswordRequest request) {
    passwordResetService.requestReset(request.getEmail());
    String message = "Jika email terdaftar, tautan reset password telah dikirim.";
    return ResponseEntity.ok(ApiResponse.success(message, message));
  }

  @PostMapping("/reset-password")
  public ResponseEntity<ApiResponse<String>> resetPassword(
      @Valid @RequestBody ResetPasswordRequest request) {
    passwordResetService.resetPassword(request.getToken(), request.getNewPassword());
    String message = "Password berhasil diubah. Silakan login dengan password baru.";
    return ResponseEntity.ok(ApiResponse.success(message, message));
  }
}
