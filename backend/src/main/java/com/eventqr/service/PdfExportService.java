package com.eventqr.service;

import com.eventqr.model.Feedback;
import com.lowagie.text.*;
import com.lowagie.text.pdf.BaseFont;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import org.springframework.stereotype.Service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Service
public class PdfExportService {

    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final List<String> CANDIDATE_UNICODE_FONTS = List.of(
            "C:/Windows/Fonts/arial.ttf",
            "C:/Windows/Fonts/tahoma.ttf",
            "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf",
            "/usr/share/fonts/truetype/liberation/LiberationSans-Regular.ttf",
            "/System/Library/Fonts/Supplemental/Arial Unicode.ttf"
    );

    public byte[] generateEventFeedbackPdf(Long eventId, List<Feedback> feedbacks) {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        Document document = new Document(PageSize.A4, 36, 36, 48, 36);
        PdfWriter.getInstance(document, baos);
        document.open();

        BaseFont unicodeBaseFont = resolveUnicodeBaseFont();
        Font titleFont = createFont(unicodeBaseFont, 16, Font.BOLD, new Color(31, 41, 55));
        Font headerFont = createFont(unicodeBaseFont, 11, Font.BOLD, Color.WHITE);
        Font cellFont = createFont(unicodeBaseFont, 10, Font.NORMAL, new Color(55, 65, 81));

        Paragraph title = new Paragraph("BÁO CÁO ĐÁNH GIÁ SỰ KIỆN #" + eventId, titleFont);
        title.setAlignment(Element.ALIGN_CENTER);
        title.setSpacingAfter(20f);
        document.add(title);

        if (feedbacks == null || feedbacks.isEmpty()) {
            document.add(new Paragraph("Không có đánh giá nào cho sự kiện này.", cellFont));
        } else {
            PdfPTable table = new PdfPTable(4);
            table.setWidthPercentage(100);
            table.setWidths(new float[]{2.4f, 1.4f, 1.2f, 5.0f});

            addHeaderCell(table, "Thời gian", headerFont);
            addHeaderCell(table, "User ID", headerFont);
            addHeaderCell(table, "Điểm", headerFont);
            addHeaderCell(table, "Nội dung đánh giá", headerFont);

            for (Feedback f : feedbacks) {
                addBodyCell(table, f.getCreatedAt() != null ? f.getCreatedAt().format(FORMATTER) : "", cellFont);
                addBodyCell(table, f.getUserId() != null ? String.valueOf(f.getUserId()) : "", cellFont);
                addBodyCell(table, f.getRating() != null ? f.getRating() + " / 5" : "", cellFont);
                addBodyCell(table, f.getComment() != null ? f.getComment() : "", cellFont);
            }
            document.add(table);
        }

        document.close();
        return baos.toByteArray();
    }

    private static BaseFont resolveUnicodeBaseFont() {
        for (String fontPath : CANDIDATE_UNICODE_FONTS) {
            try {
                if (Files.exists(Path.of(fontPath))) {
                    return BaseFont.createFont(fontPath, BaseFont.IDENTITY_H, BaseFont.EMBEDDED);
                }
            } catch (Exception ignored) {
            }
        }
        return null;
    }

    private static Font createFont(BaseFont baseFont, float size, int style, Color color) {
        if (baseFont != null) {
            return new Font(baseFont, size, style, color);
        }
        return new Font(Font.HELVETICA, size, style, color);
    }

    private static void addHeaderCell(PdfPTable table, String text, Font font) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setBackgroundColor(new Color(79, 70, 229));
        cell.setPadding(8f);
        cell.setHorizontalAlignment(Element.ALIGN_LEFT);
        table.addCell(cell);
    }

    private static void addBodyCell(PdfPTable table, String text, Font font) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setPadding(7f);
        cell.setBorderColor(new Color(229, 231, 235));
        table.addCell(cell);
    }
}
