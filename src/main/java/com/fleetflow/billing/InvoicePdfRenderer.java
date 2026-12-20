package com.fleetflow.billing;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.nio.charset.Charset;
import java.nio.charset.CharsetEncoder;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

import org.openpdf.text.Chunk;
import org.openpdf.text.Document;
import org.openpdf.text.DocumentException;
import org.openpdf.text.Element;
import org.openpdf.text.Font;
import org.openpdf.text.FontFactory;
import org.openpdf.text.PageSize;
import org.openpdf.text.Paragraph;
import org.openpdf.text.Phrase;
import org.openpdf.text.Rectangle;
import org.openpdf.text.pdf.ColumnText;
import org.openpdf.text.pdf.PdfContentByte;
import org.openpdf.text.pdf.PdfPCell;
import org.openpdf.text.pdf.PdfPTable;
import org.openpdf.text.pdf.PdfPageEventHelper;
import org.openpdf.text.pdf.PdfWriter;
import org.springframework.stereotype.Component;

/** Renders one invoice as a print-ready A4 PDF document. */
@Component
public class InvoicePdfRenderer {

    private static final Color BRAND = new Color(0x25, 0x63, 0xEB);
    private static final Color BRAND_SOFT = new Color(0xEF, 0xF6, 0xFF);
    private static final Color NAVY = new Color(0x0F, 0x17, 0x2A);
    private static final Color SLATE = new Color(0x47, 0x55, 0x69);
    private static final Color MUTED = new Color(0x64, 0x74, 0x8B);
    private static final Color LINE = new Color(0xE2, 0xE8, 0xF0);
    private static final Color SOFT = new Color(0xF8, 0xFA, 0xFC);
    private static final Color SUCCESS = new Color(0x05, 0x96, 0x69);
    private static final Color WARNING = new Color(0xD9, 0x77, 0x06);
    private static final Color DANGER = new Color(0xDC, 0x26, 0x26);
    private static final Color WHITE = Color.WHITE;

    private static final Font BODY = font(9.5f, Font.NORMAL, SLATE);
    private static final Font BODY_SMALL = font(8.5f, Font.NORMAL, MUTED);
    private static final Font LABEL = font(7.5f, Font.BOLD, MUTED);
    private static final Font VALUE = font(10f, Font.BOLD, NAVY);
    private static final Font TITLE = font(26f, Font.NORMAL, NAVY);
    private static final Font BRAND_MARK = font(16f, Font.BOLD, BRAND);
    private static final Font BADGE = font(7.5f, Font.BOLD, WHITE);
    private static final Font TABLE_HEAD = font(7.5f, Font.BOLD, WHITE);
    private static final Font TABLE_BODY = font(9.5f, Font.NORMAL, NAVY);
    private static final Font TOTAL_LABEL = font(9f, Font.NORMAL, MUTED);
    private static final Font TOTAL_VALUE = font(9.5f, Font.BOLD, NAVY);
    private static final Font GRAND_TOTAL = font(13f, Font.BOLD, BRAND);
    private static final Font NOTES = font(8.5f, Font.NORMAL, MUTED);
    private static final Font FOOTER = font(7.5f, Font.NORMAL, MUTED);

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);
    private static final DateTimeFormatter TIMESTAMP =
            DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", Locale.ENGLISH);
    private static final Charset PDF_CHARSET = Charset.forName("windows-1252");

    public byte[] render(InvoiceExportData data) {
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            Document document = new Document(PageSize.A4, 42, 42, 38, 56);
            PdfWriter writer = PdfWriter.getInstance(document, out);
            writer.setPageEvent(new InvoiceFooter(data.invoiceNumber()));
            document.open();

            drawTopBar(writer, document);
            document.add(header(data));
            document.add(meta(data));
            document.add(billToAndBalance(data));
            document.add(items(data));
            document.add(totals(data));
            document.add(notes(data));

            document.close();
            return out.toByteArray();
        } catch (DocumentException e) {
            throw new IllegalStateException("Could not render invoice PDF", e);
        }
    }

    private static void drawTopBar(PdfWriter writer, Document document) {
        float width = document.getPageSize().getWidth();
        float height = document.getPageSize().getHeight();
        PdfContentByte canvas = writer.getDirectContent();
        canvas.setColorFill(BRAND);
        canvas.rectangle(0, height - 5, width, 5);
        canvas.fill();
    }

    private static PdfPTable header(InvoiceExportData data) {
        PdfPTable header = new PdfPTable(new float[] {60, 40});
        header.setWidthPercentage(100);
        header.setSpacingAfter(16);

        PdfPCell left = borderlessCell();
        Paragraph brand = new Paragraph("FLEETFLOW", BRAND_MARK);
        brand.setSpacingAfter(5);
        left.addElement(brand);
        left.addElement(new Paragraph(text(data.companyName()), font(11.5f, Font.BOLD, NAVY)));

        Paragraph contact = new Paragraph();
        if (hasText(data.companyEmail())) contact.add(new Chunk(text(data.companyEmail()), BODY_SMALL));
        if (hasText(data.companyPhone())) {
            if (!contact.isEmpty()) contact.add(new Chunk("  ·  ", BODY_SMALL));
            contact.add(new Chunk(text(data.companyPhone()), BODY_SMALL));
        }
        if (!contact.isEmpty()) {
            contact.setSpacingBefore(3);
            left.addElement(contact);
        }
        header.addCell(left);

        PdfPCell right = borderlessCell();
        Paragraph title = new Paragraph("INVOICE", TITLE);
        title.setAlignment(Element.ALIGN_RIGHT);
        title.setSpacingAfter(1);
        right.addElement(title);

        Paragraph number = new Paragraph(text(data.invoiceNumber()), font(10f, Font.NORMAL, MUTED));
        number.setAlignment(Element.ALIGN_RIGHT);
        right.addElement(number);

        Paragraph badge = new Paragraph(new Chunk("  " + paymentLabel(data.paymentStatus()) + "  ",
                BADGE).setBackground(paymentColor(data.paymentStatus())));
        badge.setAlignment(Element.ALIGN_RIGHT);
        badge.setSpacingBefore(9);
        right.addElement(badge);
        header.addCell(right);
        return header;
    }

    private static PdfPTable meta(InvoiceExportData data) {
        PdfPTable meta = new PdfPTable(new float[] {1, 1, 1});
        meta.setWidthPercentage(100);
        meta.setSpacingAfter(18);
        meta.addCell(metaCell("ISSUED", formatDate(data.issueDate())));
        meta.addCell(metaCell("DUE", formatDate(data.dueDate())));
        meta.addCell(metaCell("SHIPMENT", hasText(data.shipmentReference()) ? data.shipmentReference() : "—"));
        return meta;
    }

    private static PdfPCell metaCell(String label, String value) {
        PdfPCell cell = new PdfPCell();
        cell.setBorder(Rectangle.NO_BORDER);
        cell.setBackgroundColor(SOFT);
        cell.setPadding(10);
        Paragraph heading = new Paragraph(label, LABEL);
        heading.setSpacingAfter(2);
        cell.addElement(heading);
        cell.addElement(new Paragraph(text(value), VALUE));
        return cell;
    }

    private static PdfPTable billToAndBalance(InvoiceExportData data) {
        PdfPTable row = new PdfPTable(new float[] {58, 42});
        row.setWidthPercentage(100);
        row.setSpacingAfter(18);

        PdfPCell billTo = borderlessCell();
        billTo.setPaddingRight(18);
        Paragraph heading = new Paragraph("BILL TO", LABEL);
        heading.setSpacingAfter(4);
        billTo.addElement(heading);
        Paragraph customer = new Paragraph(text(data.customerName()), font(11f, Font.BOLD, NAVY));
        customer.setSpacingAfter(4);
        billTo.addElement(customer);

        List<CustomerContactExportData> contacts = data.customerContacts();
        int shown = 0;
        if (contacts != null) {
            for (CustomerContactExportData contact : contacts) {
                if (shown >= 3) break;
                if (contact == null) continue;
                Paragraph line = new Paragraph();
                line.add(new Chunk(text(contact.name()), font(8.5f, Font.BOLD, SLATE)));
                if (hasText(contact.jobTitle())) {
                    line.add(new Chunk("  ·  " + text(contact.jobTitle()), BODY_SMALL));
                }
                if (hasText(contact.email())) {
                    line.add(new Chunk("\n" + text(contact.email()), BODY_SMALL));
                }
                if (hasText(contact.phone())) {
                    line.add(new Chunk("  ·  " + text(contact.phone()), BODY_SMALL));
                }
                line.setSpacingAfter(2);
                billTo.addElement(line);
                shown++;
            }
        }
        row.addCell(billTo);

        PdfPCell balance = new PdfPCell();
        balance.setBorder(Rectangle.NO_BORDER);
        balance.setBackgroundColor(BRAND_SOFT);
        balance.setPadding(14);
        balance.addElement(new Paragraph("BALANCE DUE", LABEL));
        Paragraph amount = new Paragraph(money(balance(data), data.currency()), font(20f, Font.BOLD, BRAND));
        amount.setSpacingBefore(2);
        balance.addElement(amount);
        Paragraph due = dueLine(data);
        due.setSpacingBefore(3);
        balance.addElement(due);
        row.addCell(balance);
        return row;
    }

    private static Paragraph dueLine(InvoiceExportData data) {
        Paragraph line = new Paragraph();
        if (balance(data).signum() <= 0) {
            line.add(new Chunk("Paid in full", BODY_SMALL));
        } else if (data.dueDate() != null && data.dueDate().isBefore(LocalDate.now())) {
            line.add(new Chunk("Due " + formatDate(data.dueDate()) + "  ·  ", BODY_SMALL));
            line.add(new Chunk("overdue", font(8.5f, Font.BOLD, DANGER)));
        } else {
            line.add(new Chunk("Due by " + formatDate(data.dueDate()), BODY_SMALL));
        }
        return line;
    }

    private static PdfPTable items(InvoiceExportData data) {
        PdfPTable items = new PdfPTable(new float[] {56, 24, 20});
        items.setWidthPercentage(100);
        items.setSpacingAfter(14);
        items.setHeaderRows(1);
        items.addCell(itemsHeader("DESCRIPTION", Element.ALIGN_LEFT));
        items.addCell(itemsHeader("REFERENCE", Element.ALIGN_LEFT));
        items.addCell(itemsHeader("AMOUNT", Element.ALIGN_RIGHT));

        PdfPCell description = itemsBody();
        description.addElement(new Paragraph("Freight services", TABLE_BODY));
        description.addElement(new Paragraph("Customer: " + text(data.customerName()), BODY_SMALL));
        items.addCell(description);

        PdfPCell reference = itemsBody();
        reference.addElement(new Paragraph(
                hasText(data.shipmentReference()) ? text(data.shipmentReference()) : "—", TABLE_BODY));
        items.addCell(reference);

        PdfPCell amount = itemsBody();
        Paragraph value = new Paragraph(money(data.amount(), data.currency()), TABLE_BODY);
        value.setAlignment(Element.ALIGN_RIGHT);
        amount.addElement(value);
        items.addCell(amount);
        return items;
    }

    private static PdfPCell itemsHeader(String label, int alignment) {
        PdfPCell cell = new PdfPCell(new Phrase(label, TABLE_HEAD));
        cell.setBackgroundColor(NAVY);
        cell.setBorder(Rectangle.NO_BORDER);
        cell.setPadding(8);
        cell.setHorizontalAlignment(alignment);
        return cell;
    }

    private static PdfPCell itemsBody() {
        PdfPCell cell = new PdfPCell();
        cell.setBorder(Rectangle.BOTTOM);
        cell.setBorderColor(LINE);
        cell.setPadding(8);
        return cell;
    }

    private static PdfPTable totals(InvoiceExportData data) {
        PdfPTable outer = new PdfPTable(new float[] {55, 45});
        outer.setWidthPercentage(100);
        outer.setSpacingAfter(18);

        PdfPCell spacer = borderlessCell();
        outer.addCell(spacer);

        PdfPTable totals = new PdfPTable(new float[] {60, 40});
        totals.setWidthPercentage(100);
        totals.addCell(totalCell("Total", TOTAL_LABEL, Element.ALIGN_LEFT, false));
        totals.addCell(totalCell(money(data.amount(), data.currency()), TOTAL_VALUE, Element.ALIGN_RIGHT, false));
        totals.addCell(totalCell("Paid", TOTAL_LABEL, Element.ALIGN_LEFT, false));
        totals.addCell(totalCell(money(data.paidAmount(), data.currency()), TOTAL_VALUE, Element.ALIGN_RIGHT, false));
        totals.addCell(totalCell("Balance due", font(10f, Font.BOLD, NAVY), Element.ALIGN_LEFT, true));
        totals.addCell(totalCell(money(balance(data), data.currency()), GRAND_TOTAL, Element.ALIGN_RIGHT, true));

        PdfPCell wrapper = borderlessCell();
        wrapper.addElement(totals);
        outer.addCell(wrapper);
        return outer;
    }

    private static PdfPCell totalCell(String value, Font font, int alignment, boolean topBorder) {
        PdfPCell cell = new PdfPCell(new Phrase(value, font));
        cell.setBorder(topBorder ? Rectangle.TOP : Rectangle.NO_BORDER);
        cell.setBorderColor(LINE);
        cell.setPadding(6);
        cell.setHorizontalAlignment(alignment);
        return cell;
    }

    private static PdfPTable notes(InvoiceExportData data) {
        PdfPTable table = new PdfPTable(1);
        table.setWidthPercentage(100);
        PdfPCell note = new PdfPCell();
        note.setBorder(Rectangle.NO_BORDER);
        note.setBackgroundColor(SOFT);
        note.setPadding(12);
        note.addElement(new Paragraph("PAYMENT DETAILS", LABEL));
        String reference = hasText(data.invoiceNumber()) ? data.invoiceNumber() : "this invoice";
        String message = balance(data).signum() <= 0
                ? "This invoice is settled. Thank you."
                : "Please quote " + reference + " with your payment. Payment is due by "
                        + formatDate(data.dueDate()) + ".";
        note.addElement(new Paragraph(text(message), NOTES));
        Paragraph generated = new Paragraph(
                "Generated " + TIMESTAMP.format(LocalDateTime.now()) + " by FleetFlow", font(7.5f, Font.NORMAL, MUTED));
        generated.setSpacingBefore(6);
        note.addElement(generated);
        table.addCell(note);
        return table;
    }

    private static BigDecimal balance(InvoiceExportData data) {
        return amount(data.amount()).subtract(amount(data.paidAmount()));
    }

    private static BigDecimal amount(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private static String money(BigDecimal value, String currency) {
        DecimalFormat format = new DecimalFormat("#,##0.00", DecimalFormatSymbols.getInstance(Locale.US));
        String number = format.format(amount(value));
        return hasText(currency) ? currency.trim().toUpperCase(Locale.ROOT) + " " + number : number;
    }

    private static String paymentLabel(String status) {
        if (status == null) return "UNKNOWN";
        return switch (status.toUpperCase(Locale.ROOT)) {
            case "PAID" -> "PAID";
            case "PARTIALLY_PAID" -> "PARTIALLY PAID";
            case "UNPAID" -> "UNPAID";
            default -> status.replace('_', ' ').toUpperCase(Locale.ROOT);
        };
    }

    private static Color paymentColor(String status) {
        if (status == null) return MUTED;
        return switch (status.toUpperCase(Locale.ROOT)) {
            case "PAID" -> SUCCESS;
            case "PARTIALLY_PAID" -> BRAND;
            case "UNPAID" -> WARNING;
            default -> MUTED;
        };
    }

    private static String formatDate(LocalDate date) {
        return date == null ? "—" : DATE.format(date);
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    /** Keeps the built-in Helvetica font (WinAnsi) from choking on characters it cannot encode. */
    private static String text(String value) {
        if (value == null) return "";
        CharsetEncoder encoder = PDF_CHARSET.newEncoder();
        StringBuilder safe = new StringBuilder(value.length());
        for (char c : value.toCharArray()) {
            if (c == '\n' || c == '\r' || c == '\t') {
                safe.append(' ');
            } else if (encoder.canEncode(c)) {
                safe.append(c);
            } else {
                safe.append('?');
            }
        }
        return safe.toString();
    }

    private static Font font(float size, int style, Color color) {
        return FontFactory.getFont(FontFactory.HELVETICA, size, style, color);
    }

    private static PdfPCell borderlessCell() {
        PdfPCell cell = new PdfPCell();
        cell.setBorder(Rectangle.NO_BORDER);
        cell.setPadding(0);
        return cell;
    }

    private static final class InvoiceFooter extends PdfPageEventHelper {
        private final String invoiceNumber;

        private InvoiceFooter(String invoiceNumber) {
            this.invoiceNumber = invoiceNumber;
        }

        @Override
        public void onEndPage(PdfWriter writer, Document document) {
            PdfContentByte canvas = writer.getDirectContent();
            float width = document.getPageSize().getWidth();
            float y = 30;
            canvas.setColorStroke(LINE);
            canvas.setLineWidth(0.6f);
            canvas.moveTo(42, y + 14);
            canvas.lineTo(width - 42, y + 14);
            canvas.stroke();
            ColumnText.showTextAligned(canvas, Element.ALIGN_LEFT,
                    new Phrase("FleetFlow  ·  " + text(invoiceNumber), FOOTER), 42, y, 0);
            ColumnText.showTextAligned(canvas, Element.ALIGN_RIGHT,
                    new Phrase("Page " + writer.getPageNumber(), FOOTER), width - 42, y, 0);
        }
    }
}
