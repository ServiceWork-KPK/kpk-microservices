package ru.kpk.courses_service.service;

import java.awt.Color;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import ru.kpk.courses_service.patterns.builder.Certificate;

final class CertificatePdf {
    static final String TEMPLATE_KEY = "KpkCertificateTemplate";
    private static final Color PAPER = new Color(252, 250, 245);
    private static final Color INK = new Color(38, 29, 55);
    private static final Color VIOLET = new Color(88, 57, 136);
    private static final Color GOLD = new Color(171, 130, 69);
    private static final Color MUTED = new Color(86, 78, 99);
    private static final float WIDTH = PDRectangle.A4.getHeight();
    private static final float HEIGHT = PDRectangle.A4.getWidth();
    private static final float CENTER = WIDTH / 2;
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM.uuuu");

    private CertificatePdf() {}

    static void write(Certificate certificate, Path path, Path fontPath) throws IOException {
        try (var pdf = new PDDocument();
             var textFont = fontPath == null ? font("DejaVuSans.ttf") : Files.newInputStream(fontPath);
             var titleFont = font("CormorantGaramond-Bold.ttf");
             var signatureFont = font("Caveat-Regular.ttf")) {
            var regular = PDType0Font.load(pdf, textFont);
            var heading = PDType0Font.load(pdf, titleFont);
            var signature = PDType0Font.load(pdf, signatureFont);
            var page = new PDPage(new PDRectangle(WIDTH, HEIGHT));
            pdf.addPage(page);
            pdf.getDocumentInformation().setTitle("Сертификат о прохождении курса");
            pdf.getDocumentInformation().setCustomMetadataValue(TEMPLATE_KEY, "1");
            try (var content = new PDPageContentStream(pdf, page)) {
                frame(content);
                center(content, regular, 12, VIOLET, CENTER, 512, "УЧЕБНЫЙ ЦЕНТР");
                center(content, heading, 64, INK, CENTER, 444, "Сертификат");
                center(content, regular, 16, MUTED, CENTER, 412, "о прохождении курса");
                rule(content, CENTER - 40, CENTER + 40, 389);

                centerBlock(content, regular, certificate.getStudentName(), 28, 334, 57);
                center(content, regular, 12, MUTED, CENTER, 259, "успешно завершил(а) курс");
                centerBlock(content, regular, certificate.getCourseTitle(), 23, 223, 81);

                rule(content, 80, WIDTH - 80, 130);
                footer(content, regular, signature, certificate);
            }
            pdf.save(path.toFile());
        }
    }

    private static InputStream font(String name) throws IOException {
        var stream = CertificatePdf.class.getResourceAsStream("/fonts/" + name);
        if (stream == null) throw new IOException("Шрифт сертификатов недоступен: " + name);
        return stream;
    }

    private static void frame(PDPageContentStream content) throws IOException {
        content.setNonStrokingColor(PAPER);
        content.addRect(0, 0, WIDTH, HEIGHT);
        content.fill();
        content.setStrokingColor(VIOLET);
        content.setLineWidth(1.6f);
        content.addRect(22, 22, WIDTH - 44, HEIGHT - 44);
        content.stroke();
        content.setStrokingColor(GOLD);
        content.setLineWidth(0.6f);
        content.addRect(28, 28, WIDTH - 56, HEIGHT - 56);
        content.stroke();
    }

    private static void footer(PDPageContentStream content, PDType0Font font, PDType0Font signature,
                               Certificate certificate) throws IOException {
        text(content, font, 9, MUTED, 80, 91, "Дата выдачи");
        text(content, font, 13, INK, 80, 71, DATE.format(certificate.getIssueDate()));
        text(content, font, 8, VIOLET, 80, 50, "№ " + certificate.getCertificateNumber());

        center(content, signature, 26, VIOLET, 516, 76, "А. Лаврова");
        rule(content, 452, 580, 68);
        center(content, font, 9, MUTED, 516, 50, "Куратор учебного центра");

        content.setStrokingColor(VIOLET);
        content.setLineWidth(1.3f);
        circle(content, 714, 80, 43);
        content.setLineWidth(0.6f);
        circle(content, 714, 80, 37);
        center(content, font, 9, VIOLET, 714, 83, "УЧЕБНЫЙ");
        center(content, font, 9, VIOLET, 714, 70, "ПРОЕКТ");
    }

    private static void rule(PDPageContentStream content, float left, float right, float y) throws IOException {
        content.setStrokingColor(GOLD);
        content.setLineWidth(0.7f);
        content.moveTo(left, y);
        content.lineTo(right, y);
        content.stroke();
    }

    private static void circle(PDPageContentStream content, float x, float y, float radius) throws IOException {
        float control = radius * 0.5522848f;
        content.moveTo(x + radius, y);
        content.curveTo(x + radius, y + control, x + control, y + radius, x, y + radius);
        content.curveTo(x - control, y + radius, x - radius, y + control, x - radius, y);
        content.curveTo(x - radius, y - control, x - control, y - radius, x, y - radius);
        content.curveTo(x + control, y - radius, x + radius, y - control, x + radius, y);
        content.closeAndStroke();
    }

    private static void centerBlock(PDPageContentStream content, PDType0Font font, String input,
                                    float size, float baseline, float height) throws IOException {
        var safe = new StringBuilder();
        for (int code : input.replaceAll("\\s+", " ").strip().codePoints().toArray()) {
            String glyph = new String(Character.toChars(code));
            try {
                font.encode(glyph);
                safe.append(glyph);
            } catch (IllegalArgumentException ex) {
                safe.append('?');
            }
        }
        String value = safe.toString();
        List<String> lines = wrap(font, value, size);
        while (lines.size() * size * 1.18f > height) {
            size -= 1;
            lines = wrap(font, value, size);
        }
        for (String line : lines) {
            center(content, font, size, INK, CENTER, baseline, line);
            baseline -= size * 1.18f;
        }
    }

    private static List<String> wrap(PDType0Font font, String text, float size) throws IOException {
        var lines = new ArrayList<String>();
        for (int start = 0; start < text.length();) {
            int end = start;
            int space = -1;
            float width = 0;
            while (end < text.length()) {
                int code = text.codePointAt(end);
                int length = Character.charCount(code);
                float next = width(font, text.substring(end, end + length), size);
                if (width + next > WIDTH - 190) break;
                if (code == ' ') space = end;
                end += length;
                width += next;
            }
            if (end < text.length() && space > start) end = space;
            if (end == start) end += Character.charCount(text.codePointAt(start));
            lines.add(text.substring(start, end).strip());
            start = end;
            while (start < text.length() && text.charAt(start) == ' ') start++;
        }
        return lines;
    }

    private static float width(PDType0Font font, String value, float size) throws IOException {
        return font.getStringWidth(value) * size / 1000;
    }

    private static void center(PDPageContentStream content, PDType0Font font, float size, Color color,
                               float x, float y, String value) throws IOException {
        text(content, font, size, color, x - width(font, value, size) / 2, y, value);
    }

    private static void text(PDPageContentStream content, PDType0Font font, float size, Color color,
                             float x, float y, String value) throws IOException {
        content.setNonStrokingColor(color);
        content.beginText();
        content.setFont(font, size);
        content.newLineAtOffset(x, y);
        content.showText(value);
        content.endText();
    }
}
