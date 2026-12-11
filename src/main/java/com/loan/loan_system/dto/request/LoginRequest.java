package com.loan.loan_system.dto.request;

import lombok.AllArgsConstructor;
import lombok.NoArgsConstructor;
import lombok.Data;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class LoginRequest {
  private String email;
  private String password;
  /** True from "Ingat saya": issue a longer-lived token (see JwtUtil). */
  private Boolean rememberMe;
}
