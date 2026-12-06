package com.loan.loan_system.dto.response;

/** PDF bytes plus a download-safe filename. */
public record InvoicePdf(byte[] content, String filename) {
}
