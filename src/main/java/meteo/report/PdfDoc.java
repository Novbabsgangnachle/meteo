package meteo.report;

import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.Image;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.BaseFont;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import java.awt.Color;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

public final class PdfDoc implements AutoCloseable {

    private static final String FONT_PATH = resolveFontPath();

    private final Document document;
    private final Font titleFont;
    private final Font headingFont;
    private final Font normalFont;
    private final Font tableHeaderFont;

    private static String resolveFontPath() {
        String fromEnv = System.getenv("METEO_PDF_FONT");
        return fromEnv == null || fromEnv.isBlank() ? "C:/Windows/Fonts/arial.ttf" : fromEnv;
    }

    public PdfDoc(Path outputPath) {
        try {
            BaseFont base = BaseFont.createFont(FONT_PATH, BaseFont.IDENTITY_H, BaseFont.EMBEDDED);
            this.titleFont = new Font(base, 20, Font.BOLD);
            this.headingFont = new Font(base, 14, Font.BOLD);
            this.normalFont = new Font(base, 11, Font.NORMAL);
            this.tableHeaderFont = new Font(base, 10, Font.BOLD);

            this.document = new Document(PageSize.A4, 48, 48, 54, 54);
            OutputStream out = Files.newOutputStream(outputPath);
            PdfWriter.getInstance(document, out);
            document.open();
        } catch (IOException e) {
            throw new ReportException("Не удалось создать PDF: " + outputPath, e);
        }
    }

    public void title(String text) {
        Paragraph paragraph = new Paragraph(text, titleFont);
        paragraph.setSpacingAfter(16);
        add(paragraph);
    }

    public void heading(String text) {
        Paragraph paragraph = new Paragraph(text, headingFont);
        paragraph.setSpacingBefore(12);
        paragraph.setSpacingAfter(8);
        add(paragraph);
    }

    public void paragraph(String text) {
        Paragraph paragraph = new Paragraph(text, normalFont);
        paragraph.setSpacingAfter(6);
        add(paragraph);
    }

    public void image(byte[] png) {
        try {
            Image image = Image.getInstance(png);
            image.scaleToFit(500, 280);
            image.setAlignment(Element.ALIGN_CENTER);
            image.setSpacingBefore(6);
            image.setSpacingAfter(10);
            document.add(image);
        } catch (IOException e) {
            throw new ReportException("Не удалось добавить изображение в PDF", e);
        }
    }

    public void table(List<String> headers, List<List<String>> rows) {
        PdfPTable table = new PdfPTable(headers.size());
        table.setWidthPercentage(100);
        table.setSpacingBefore(6);
        table.setSpacingAfter(12);
        for (String header : headers) {
            PdfPCell cell = new PdfPCell(new Phrase(header, tableHeaderFont));
            cell.setBackgroundColor(new Color(225, 232, 240));
            cell.setPadding(5);
            table.addCell(cell);
        }
        for (List<String> row : rows) {
            for (String value : row) {
                PdfPCell cell = new PdfPCell(new Phrase(value, normalFont));
                cell.setPadding(4);
                table.addCell(cell);
            }
        }
        document.add(table);
    }

    public void pageBreak() {
        document.newPage();
    }

    private void add(Paragraph paragraph) {
        document.add(paragraph);
    }

    @Override
    public void close() {
        document.close();
    }
}
