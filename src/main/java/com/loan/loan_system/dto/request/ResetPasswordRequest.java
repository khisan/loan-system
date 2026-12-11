package com.loan.loan_system.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ResetPasswordRequest {

  @NotBlank(message = "Token reset wajib diisi")
  private String token;

  @NotBlank(message = "Password baru wajib diisi")
  @Size(min = 8, max = 72, message = "Password baru minimal 8 karakter")
  private String newPassword;
}
