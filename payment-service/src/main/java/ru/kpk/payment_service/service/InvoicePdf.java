package ru.kpk.payment_service.service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.text.NumberFormat;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.springframework.stereotype.Component;
import ru.kpk.payment_service.model.Invoice;

@Component
public class InvoicePdf {
    private static final Color INK = new Color(32, 29, 55);
    private static final Color ACCENT = new Color(79, 53, 166);
    private static final Color MUTED = new Color(89, 84, 108);
    private static final Color PANEL = new Color(246, 243, 253);
    private static final Locale RUSSIAN = Locale.forLanguageTag("ru-RU");
    private static final DateTimeFormatter DATE = DateTimeFormatter
            .ofPattern("dd.MM.uuuu, HH:mm 'UTC'", RUSSIAN).withZone(ZoneOffset.UTC);

    public byte[] render(Invoice invoice) throws IOException {
        try (var document = new PDDocument();
             var fontStream = InvoicePdf.class.getResourceAsStream("/fonts/DejaVuSans.ttf")) {
            if (fontStream == null) throw new IOException("Шрифт квитанций недоступен");
            var font = PDType0Font.load(document, fontStream);
            var identifierFont = new PDType1Font(Standard14Fonts.FontName.COURIER);
            var page = new PDPage(PDRectangle.A4);
            document.addPage(page);
            document.getDocumentInformation().setTitle("Квитанция об оплате");

            var amount = NumberFormat.getNumberInstance(RUSSIAN);
            amount.setMinimumFractionDigits(2);
            amount.setMaximumFractionDigits(2);
            String currency = "RUB".equals(invoice.currency) ? "₽" : invoice.currency;

            try (var content = new PDPageContentStream(document, page)) {
                content.setNonStrokingColor(ACCENT);
                content.addRect(48, 786, 28, 4);
                content.fill();
                text(content, font, ACCENT, 11, 48, 762, "Учебный центр");
                text(content, font, INK, 28, 48, 721, "Квитанция об оплате");

                content.setNonStrokingColor(PANEL);
                content.addRect(48, 604, page.getMediaBox().getWidth() - 96, 84);
                content.fill();
                text(content, font, MUTED, 11, 68, 660, "Сумма оплаты");
                text(content, font, ACCENT, 25, 68, 625, amount.format(invoice.amount) + " " + currency);

                text(content, font, MUTED, 10, 48, 568, "Номер квитанции");
                text(content, identifierFont, INK, 13, 48, 548, invoice.number.toString());
                text(content, font, MUTED, 10, 48, 517, "Номер платежа");
                text(content, identifierFont, INK, 13, 48, 497, invoice.transactionId.toString());
                text(content, font, MUTED, 10, 48, 466, "Дата оплаты");
                text(content, font, INK, 13, 48, 446, DATE.format(invoice.issuedAt));
            }

            var output = new ByteArrayOutputStream();
            document.save(output);
            return output.toByteArray();
        }
    }

    private void text(PDPageContentStream content, PDFont font, Color color,
                      float size, float x, float y, String value) throws IOException {
        content.setNonStrokingColor(color);
        content.beginText();
        content.setFont(font, size);
        content.newLineAtOffset(x, y);
        content.showText(value);
        content.endText();
    }
}
