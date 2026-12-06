package com.loan.loan_system.service;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

import org.springframework.stereotype.Service;

import com.loan.loan_system.entity.Customer;
import com.loan.loan_system.entity.Invoice;
import com.loan.loan_system.entity.Loan;
import com.loan.loan_system.util.SignatureUtils;
import org.openpdf.text.Document;
import org.openpdf.text.DocumentException;
import org.openpdf.text.Element;
import org.openpdf.text.Font;
import org.openpdf.text.Image;
import org.openpdf.text.PageSize;
import org.openpdf.text.Paragraph;
import org.openpdf.text.Phrase;
import org.openpdf.text.pdf.PdfPCell;
import org.openpdf.text.pdf.PdfPTable;
import org.openpdf.text.pdf.PdfWriter;

/** Renders an invoice and its approval signature to a simple PDF document. */
@Service
public class InvoicePdfService {

  private static final Locale ID_LOCALE = Locale.forLanguageTag("id-ID");
  private static final ZoneId JAKARTA = ZoneId.of("Asia/Jakarta");
  private static final DateTimeFormatter DATE_FORMAT =
      DateTimeFormatter.ofPattern("dd MMM yyyy", ID_LOCALE).withZone(JAKARTA);
  private static final DateTimeFormatter DATE_TIME_FORMAT =
      DateTimeFormatter.ofPattern("dd MMM yyyy HH:mm", ID_LOCALE).withZone(JAKARTA);

  public byte[] render(Invoice invoice) {
    ByteArrayOutputStream output = new ByteArrayOutputStream();
    Document document = new Document(PageSize.A4, 40, 40, 40, 40);
    try {
      PdfWriter.getInstance(document, output);
      document.open();

      addHeader(document);
      addInvoiceInfo(document, invoice);
      addCustomer(document, invoice);
      addLoan(document, invoice);
      addAmounts(document, invoice);
      addSignature(document, invoice);
      addFooter(document);

      document.close();
      return output.toByteArray();
    } catch (DocumentException | IllegalStateException ex) {
      throw new IllegalStateException("Gagal membuat PDF invoice", ex);
    } finally {
      if (document.isOpen()) {
        document.close();
      }
    }
  }

  private void addHeader(Document document) throws DocumentException {
    Font title = font(16, Font.BOLD);
    Font small = font(9, Font.NORMAL);

    Paragraph company = new Paragraph("LOAN SYSTEM", title);
    company.setAlignment(Element.ALIGN_CENTER);
    document.add(company);

    Paragraph subtitle = new Paragraph("Sistem Pinjaman", small);
    subtitle.setAlignment(Element.ALIGN_CENTER);
    subtitle.setSpacingAfter(10f);
    document.add(subtitle);

    Paragraph titleParagraph = new Paragraph("INVOICE", font(14, Font.BOLD));
    titleParagraph.setAlignment(Element.ALIGN_CENTER);
    titleParagraph.setSpacingAfter(12f);
    document.add(titleParagraph);
  }

  private void addInvoiceInfo(Document document, Invoice invoice) throws DocumentException {
    PdfPTable table = new PdfPTable(2);
    table.setWidthPercentage(100);
    table.setSpacingBefore(6f);
    table.setSpacingAfter(10f);

    addRow(table, "Nomor invoice", nullToDash(invoice.getInvoiceNumber()));
    addRow(table, "Tanggal invoice", formatDate(invoice.getCreatedAt()));
    addRow(table, "Jatuh tempo", formatDate(invoice.getDueDate()));
    addRow(table, "Status", invoice.getStatus() == null ? "-" : invoice.getStatus().name());
    addRow(table, "Angsuran ke", nullToDash(
        invoice.getInstallmentNumber() == null ? null : invoice.getInstallmentNumber().toString()));
    if (invoice.getPaidAt() != null) {
      addRow(table, "Dibayar pada", formatDateTime(invoice.getPaidAt()));
    }

    document.add(table);
  }

  private void addCustomer(Document document, Invoice invoice) throws DocumentException {
    Loan loan = invoice.getLoan();
    Customer customer = loan == null ? null : loan.getCustomer();

    Paragraph heading = new Paragraph("Ditagihkan kepada", font(11, Font.BOLD));
    heading.setSpacingBefore(4f);
    heading.setSpacingAfter(4f);
    document.add(heading);

    PdfPTable table = new PdfPTable(2);
    table.setWidthPercentage(100);
    table.setSpacingAfter(10f);

    addRow(table, "Nama", customer == null ? "-" : nullToDash(customer.getFullName()));
    addRow(table, "Nomor customer", customer == null ? "-" : nullToDash(customer.getCustomerNumber()));
    addRow(table, "Nomor identitas", customer == null ? "-" : nullToDash(customer.getIdentityNumber()));
    addRow(table, "Email", customer == null ? "-" : nullToDash(customer.getEmail()));
    addRow(table, "Telepon", customer == null ? "-" : nullToDash(customer.getPhoneNumber()));
    addRow(table, "Alamat", customer == null ? "-" : nullToDash(customer.getAddress()));

    document.add(table);
  }

  private void addLoan(Document document, Invoice invoice) throws DocumentException {
    Loan loan = invoice.getLoan();

    PdfPTable table = new PdfPTable(2);
    table.setWidthPercentage(100);
    table.setSpacingAfter(10f);
    addRow(table, "Nomor pinjaman", loan == null ? "-" : nullToDash(loan.getLoanNumber()));
    addRow(table, "Tenor", loan == null || loan.getTenorMonths() == null
        ? "-" : loan.getTenorMonths() + " bulan");
    document.add(table);
  }

  private void addAmounts(Document document, Invoice invoice) throws DocumentException {
    Paragraph heading = new Paragraph("Rincian tagihan", font(11, Font.BOLD));
    heading.setSpacingBefore(4f);
    heading.setSpacingAfter(4f);
    document.add(heading);

    PdfPTable table = new PdfPTable(2);
    table.setWidthPercentage(100);
    table.setSpacingAfter(12f);

    addRow(table, "Pokok", money(invoice.getPrincipalAmount()));
    addRow(table, "Bunga", money(invoice.getInterestAmount()));
    addRow(table, "Denda", money(invoice.getPenaltyAmount()));

    PdfPCell totalLabel = cell("Total", font(11, Font.BOLD), Element.ALIGN_RIGHT);
    PdfPCell totalValue = cell(money(invoice.getTotalAmount()), font(11, Font.BOLD), Element.ALIGN_RIGHT);
    table.addCell(totalLabel);
    table.addCell(totalValue);

    document.add(table);
  }

  private void addSignature(Document document, Invoice invoice) throws DocumentException {
    PdfPTable table = new PdfPTable(1);
    table.setWidthPercentage(45);
    table.setHorizontalAlignment(Element.ALIGN_RIGHT);
    table.setSpacingBefore(24f);

    byte[] png = SignatureUtils.tryDecodePng(invoice.getSignatureData());
    if (png != null) {
      try {
        Image image = Image.getInstance(png);
        image.scaleToFit(180, 80);
        PdfPCell imageCell = new PdfPCell(image, true);
        imageCell.setBorder(PdfPCell.NO_BORDER);
        imageCell.setHorizontalAlignment(Element.ALIGN_CENTER);
        imageCell.setPadding(4f);
        table.addCell(imageCell);
      } catch (Exception ex) {
        addNoBorderCell(table, "Gambar TTD tidak bisa dibaca", font(9, Font.ITALIC), Element.ALIGN_CENTER);
      }
    } else {
      addNoBorderCell(table, "Belum ditandatangani", font(9, Font.ITALIC), Element.ALIGN_CENTER);
    }

    addNoBorderCell(table, "--------------------------------", font(9, Font.NORMAL), Element.ALIGN_CENTER);

    boolean signed = invoice.getSignedAt() != null;
    String signedBy = signed ? nullToDash(invoice.getSignedByEmail()) : "-";
    addNoBorderCell(table, signedBy, font(9, Font.NORMAL), Element.ALIGN_CENTER);
    addNoBorderCell(table, signed ? formatDateTime(invoice.getSignedAt()) : "-",
        font(9, Font.NORMAL), Element.ALIGN_CENTER);
    addNoBorderCell(table, signed ? "Disetujui oleh (TTD)" : "Tanda tangan",
        font(9, Font.BOLD), Element.ALIGN_CENTER);

    document.add(table);
  }

  private void addFooter(Document document) throws DocumentException {
    Paragraph footer = new Paragraph(
        "Dokumen ini dibuat otomatis oleh sistem. TTD disimpan sebagai bukti approval.",
        font(8, Font.ITALIC));
    footer.setAlignment(Element.ALIGN_CENTER);
    footer.setSpacingBefore(18f);
    document.add(footer);
  }

  private void addRow(PdfPTable table, String label, String value) {
    table.addCell(cell(label, font(10, Font.BOLD), Element.ALIGN_LEFT));
    table.addCell(cell(nullToDash(value), font(10, Font.NORMAL), Element.ALIGN_LEFT));
  }

  private PdfPCell cell(String text, Font font, int alignment) {
    PdfPCell cell = new PdfPCell(new Phrase(text, font));
    cell.setPadding(5f);
    cell.setHorizontalAlignment(alignment);
    cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
    return cell;
  }

  private void addNoBorderCell(PdfPTable table, String text, Font font, int alignment) {
    PdfPCell cell = cell(text, font, alignment);
    cell.setBorder(PdfPCell.NO_BORDER);
    table.addCell(cell);
  }

  private Font font(float size, int style) {
    return new Font(Font.HELVETICA, size, style);
  }

  private String nullToDash(String value) {
    return value == null || value.isBlank() ? "-" : value;
  }

  private String formatDate(Instant instant) {
    return instant == null ? "-" : DATE_FORMAT.format(instant);
  }

  private String formatDateTime(Instant instant) {
    return instant == null ? "-" : DATE_TIME_FORMAT.format(instant);
  }

  private String money(BigDecimal value) {
    BigDecimal safe = value == null ? BigDecimal.ZERO : value;
    DecimalFormat format = new DecimalFormat("#,##0.00", new DecimalFormatSymbols(ID_LOCALE));
    return "Rp " + format.format(safe);
  }
}
