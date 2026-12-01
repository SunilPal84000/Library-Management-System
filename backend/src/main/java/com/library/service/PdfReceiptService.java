package com.library.service;

import com.library.config.LibraryProperties;
import com.library.entity.Payment;
import com.library.entity.PaymentStatus;
import com.library.entity.Receipt;
import com.library.exception.BadRequestException;
import com.lowagie.text.*;
import com.lowagie.text.Font;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import org.springframework.stereotype.Service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.time.format.DateTimeFormatter;

@Service
public class PdfReceiptService {

    private static final DateTimeFormatter DT_FORMAT = DateTimeFormatter.ofPattern("dd-MMM-yyyy hh:mm a");

    private final LibraryProperties libraryProperties;

    public PdfReceiptService(LibraryProperties libraryProperties) {
        this.libraryProperties = libraryProperties;
    }

    public byte[] generateReceiptPdf(Receipt receipt) {
        Payment payment = receipt.getPayment();
        if (payment.getStatus() != PaymentStatus.SUCCESS) {
            throw new BadRequestException("Receipt cannot be generated for an unpaid or failed transaction.");
        }

        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            Document document = new Document(PageSize.A4, 45, 45, 45, 45);
            PdfWriter.getInstance(document, baos);
            document.open();

            // Fonts
            Font brandFont = new Font(Font.HELVETICA, 20, Font.BOLD, new Color(30, 58, 138));
            Font addressFont = new Font(Font.HELVETICA, 10, Font.NORMAL, new Color(100, 116, 139));
            Font badgeFont = new Font(Font.HELVETICA, 12, Font.BOLD, Color.WHITE);
            Font labelFont = new Font(Font.HELVETICA, 10, Font.BOLD, new Color(51, 65, 85));
            Font valFont = new Font(Font.HELVETICA, 10, Font.NORMAL, new Color(15, 23, 42));
            Font amountFont = new Font(Font.HELVETICA, 16, Font.BOLD, new Color(22, 101, 52));
            Font noteFont = new Font(Font.HELVETICA, 8, Font.ITALIC, new Color(148, 163, 184));

            // Library Brand Header
            Paragraph title = new Paragraph(libraryProperties.getName(), brandFont);
            title.setAlignment(Element.ALIGN_CENTER);
            document.add(title);

            Paragraph address = new Paragraph(libraryProperties.getAddress(), addressFont);
            address.setAlignment(Element.ALIGN_CENTER);
            document.add(address);

            document.add(new Paragraph(" "));

            // Title Banner
            PdfPTable banner = new PdfPTable(1);
            banner.setWidthPercentage(100);
            PdfPCell bannerCell = new PdfPCell(new Phrase("OFFICIAL PAYMENT RECEIPT", badgeFont));
            bannerCell.setBackgroundColor(new Color(30, 58, 138));
            bannerCell.setHorizontalAlignment(Element.ALIGN_CENTER);
            bannerCell.setPadding(8);
            bannerCell.setBorder(Rectangle.NO_BORDER);
            banner.addCell(bannerCell);
            document.add(banner);

            document.add(new Paragraph(" "));

            // Metadata Table
            PdfPTable meta = new PdfPTable(2);
            meta.setWidthPercentage(100);
            meta.setWidths(new float[]{50f, 50f});

            addCellRow(meta, "Receipt Number:", receipt.getReceiptNumber(), labelFont, valFont);
            addCellRow(meta, "Payment ID:", payment.getPaymentUuid(), labelFont, valFont);
            addCellRow(meta, "Issued Date:", receipt.getIssuedDate().format(DT_FORMAT), labelFont, valFont);
            addCellRow(meta, "Payment Date:", payment.getPaymentDate() != null ? payment.getPaymentDate().format(DT_FORMAT) : "-", labelFont, valFont);

            document.add(meta);
            document.add(new Paragraph(" "));

            // Student Information
            Paragraph stHeading = new Paragraph("STUDENT DETAILS", new Font(Font.HELVETICA, 11, Font.BOLD, new Color(30, 58, 138)));
            document.add(stHeading);

            PdfPTable stTable = new PdfPTable(2);
            stTable.setWidthPercentage(100);
            stTable.setWidths(new float[]{40f, 60f});
            addCellRow(stTable, "Student Code:", payment.getStudent().getStudentCode(), labelFont, valFont);
            addCellRow(stTable, "Full Name:", payment.getStudent().getUser().getFullName(), labelFont, valFont);
            addCellRow(stTable, "Email Address:", payment.getStudent().getUser().getEmail(), labelFont, valFont);
            if (payment.getStudent().getDepartment() != null) {
                addCellRow(stTable, "Department:", payment.getStudent().getDepartment(), labelFont, valFont);
            }
            document.add(stTable);
            document.add(new Paragraph(" "));

            // Transaction Breakdown
            Paragraph pHeading = new Paragraph("TRANSACTION DETAILS", new Font(Font.HELVETICA, 11, Font.BOLD, new Color(30, 58, 138)));
            document.add(pHeading);

            PdfPTable pTable = new PdfPTable(2);
            pTable.setWidthPercentage(100);
            pTable.setWidths(new float[]{40f, 60f});
            addCellRow(pTable, "Payment Purpose:", payment.getPaymentType().name().replace('_', ' '), labelFont, valFont);
            addCellRow(pTable, "Payment Method:", payment.getPaymentMethod().name(), labelFont, valFont);
            addCellRow(pTable, "Payment Status:", "PAID (VERIFIED)", labelFont, valFont);
            if (payment.getTransactionReference() != null) {
                addCellRow(pTable, "Reference / UTR:", payment.getTransactionReference(), labelFont, valFont);
            }
            if (payment.getGatewayOrderId() != null) {
                addCellRow(pTable, "Gateway Order ID:", payment.getGatewayOrderId(), labelFont, valFont);
            }
            document.add(pTable);
            document.add(new Paragraph(" "));

            // Total Amount Box
            PdfPTable amtTable = new PdfPTable(1);
            amtTable.setWidthPercentage(100);
            PdfPCell amtCell = new PdfPCell(new Phrase("Total Amount Paid: INR " + payment.getAmount().toPlainString(), amountFont));
            amtCell.setBackgroundColor(new Color(240, 253, 244));
            amtCell.setBorderColor(new Color(34, 197, 94));
            amtCell.setPadding(12);
            amtCell.setHorizontalAlignment(Element.ALIGN_CENTER);
            amtTable.addCell(amtCell);
            document.add(amtTable);

            document.add(new Paragraph(" "));
            document.add(new Paragraph(" "));

            // Signatures
            PdfPTable sigTable = new PdfPTable(2);
            sigTable.setWidthPercentage(100);
            PdfPCell s1 = new PdfPCell(new Paragraph("\n\n_________________________\nStudent Signature", labelFont));
            s1.setBorder(Rectangle.NO_BORDER);
            PdfPCell s2 = new PdfPCell(new Paragraph("\n\n_________________________\nAuthorized Signatory", labelFont));
            s2.setBorder(Rectangle.NO_BORDER);
            s2.setHorizontalAlignment(Element.ALIGN_RIGHT);
            sigTable.addCell(s1);
            sigTable.addCell(s2);
            document.add(sigTable);

            document.add(new Paragraph(" "));
            Paragraph footer = new Paragraph("This is a digitally generated authentic receipt. Issued by " + libraryProperties.getName(), noteFont);
            footer.setAlignment(Element.ALIGN_CENTER);
            document.add(footer);

            document.close();
            return baos.toByteArray();
        } catch (Exception e) {
            throw new RuntimeException("Error generating receipt PDF: " + e.getMessage(), e);
        }
    }

    private void addCellRow(PdfPTable table, String label, String value, Font labelFont, Font valFont) {
        PdfPCell lCell = new PdfPCell(new Phrase(label, labelFont));
        lCell.setBorder(Rectangle.NO_BORDER);
        lCell.setPaddingBottom(5);
        table.addCell(lCell);

        PdfPCell vCell = new PdfPCell(new Phrase(value != null ? value : "-", valFont));
        vCell.setBorder(Rectangle.NO_BORDER);
        vCell.setPaddingBottom(5);
        table.addCell(vCell);
    }
}
