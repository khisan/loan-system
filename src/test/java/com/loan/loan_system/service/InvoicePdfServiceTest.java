package com.loan.loan_system.service;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;

import org.junit.jupiter.api.Test;

import com.loan.loan_system.entity.Customer;
import com.loan.loan_system.entity.Invoice;
import com.loan.loan_system.entity.Loan;
import com.loan.loan_system.enums.InvoiceStatus;
import com.loan.loan_system.enums.LoanStatus;

class InvoicePdfServiceTest {

  private static final String PNG_1PX =
      "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg==";

  private final InvoicePdfService service = new InvoicePdfService();

  @Test
  void rendersPdfForUnsignedInvoice() {
    byte[] pdf = service.render(invoice(false));
    assertNotNull(pdf);
    assertTrue(pdf.length > 0);
    assertTrue(new String(pdf, StandardCharsets.ISO_8859_1).startsWith("%PDF"));
  }

  @Test
  void rendersPdfForSignedInvoice() {
    byte[] pdf = service.render(invoice(true));
    assertNotNull(pdf);
    assertTrue(pdf.length > 0);
    assertTrue(new String(pdf, StandardCharsets.ISO_8859_1).startsWith("%PDF"));
  }

  private Invoice invoice(boolean signed) {
    Customer customer = Customer.builder()
        .customerNumber("CUS-2026-0001")
        .fullName("Siti Aminah")
        .identityNumber("1234567890123456")
        .email("siti@example.com")
        .phoneNumber("08123456789")
        .address("Jakarta")
        .build();

    Loan loan = Loan.builder()
        .loanNumber("LN-2026-0001")
        .customer(customer)
        .amount(new BigDecimal("1000000"))
        .interestRate(0.1)
        .tenorMonths(12)
        .status(LoanStatus.APPROVED)
        .build();

    Invoice invoice = Invoice.builder()
        .loan(loan)
        .invoiceNumber("INV-2026-0001")
        .installmentNumber(1)
        .principalAmount(new BigDecimal("100000.00"))
        .interestAmount(new BigDecimal("5000.00"))
        .penaltyAmount(BigDecimal.ZERO)
        .totalAmount(new BigDecimal("105000.00"))
        .dueDate(Instant.parse("2026-12-31T00:00:00Z"))
        .status(InvoiceStatus.UNPAID)
        .createdAt(Instant.parse("2026-12-01T00:00:00Z"))
        .updatedAt(Instant.parse("2026-12-01T00:00:00Z"))
        .build();

    if (signed) {
      invoice.setSignatureData(PNG_1PX);
      invoice.setSignedByEmail("finance@yopmail.com");
      invoice.setSignedAt(Instant.parse("2026-12-02T00:00:00Z"));
    }
    return invoice;
  }
}
