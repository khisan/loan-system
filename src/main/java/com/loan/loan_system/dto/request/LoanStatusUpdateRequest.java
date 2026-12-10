package com.loan.loan_system.dto.request;

import com.loan.loan_system.enums.LoanStatus;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class LoanStatusUpdateRequest {
  @NotNull(message = "Status wajib diisi")
  private LoanStatus status;
}
