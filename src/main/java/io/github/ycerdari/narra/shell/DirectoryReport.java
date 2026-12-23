package io.github.ycerdari.narra.shell;

import io.github.ycerdari.narra.pilot.Session.DirectoryRow;
import org.apache.pdfbox.pdmodel.*;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.*;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** A report receives a directory projection. It has no access to contact or private fields. */
record DirectoryReport(List<DirectoryRow> rows, boolean department, boolean status) {
    List<String> columns(DirectoryRow row) {
        var cells = new ArrayList<String>();
        cells.add(row.code());
        cells.add(row.name());
        if (department) cells.add(row.department());
        if (status) cells.add(row.status());
        return cells;
    }

    List<String> headings() {
        return columns(new DirectoryRow("ID", "Employee", "Department", "Status"));
    }

    private static String quote(String value) {
        String safe = value.strip();
        if (!safe.isEmpty() && "=+-@".indexOf(safe.charAt(0)) >= 0) safe = "'" + safe;
        return "\"" + safe.replace("\"", "\"\"") + "\"";
    }

    String csv() {
        StringBuilder content = new StringBuilder(String.join(",", headings())).append("\r\n");
        for (var row : rows)
            content.append(String.join(",", columns(row).stream().map(DirectoryReport::quote).toList())).append("\r\n");
        return content.toString();
    }

    void write(Path file, boolean pdf) throws IOException {
        Path temp = Files.createTempFile(file.toAbsolutePath().getParent(), ".narra-", ".tmp");
        try {
            if (pdf) writePdf(temp);
            else Files.writeString(temp, csv(), StandardCharsets.UTF_8);
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    private PDFont font(PDDocument doc) throws IOException {
        String windows = System.getenv().getOrDefault("WINDIR", "C:\\Windows");
        for (Path file : List.of(Path.of(windows, "Fonts", "arial.ttf"),
                Path.of("/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf"))) {
            if (Files.isReadable(file)) return PDType0Font.load(doc, file.toFile());
        }
        return new PDType1Font(Standard14Fonts.FontName.HELVETICA);
    }

    private static void text(PDPageContentStream out, PDFont font, float size, float x, float y, String value)
            throws IOException {
        out.beginText();
        out.setFont(font, size);
        out.newLineAtOffset(x, y);
        out.showText(value);
        out.endText();
    }

    private static List<String> wrap(String value, PDFont font, float width) throws IOException {
        var lines = new ArrayList<String>();
        StringBuilder line = new StringBuilder();
        for (int cp : value.codePoints().toArray()) {
            String next = new String(Character.toChars(cp));
            if (!line.isEmpty() && font.getStringWidth(line.toString() + next) * .009f > width) {
                lines.add(line.toString());
                line.setLength(0);
            }
            line.append(next);
        }
        lines.add(line.toString());
        return lines;
    }

    private void writePdf(Path path) throws IOException {
        try (PDDocument doc = new PDDocument()) {
            doc.getDocumentInformation().setTitle("Narra employee directory");
            PDFont font = font(doc);
            int index = 0;
            var x = new ArrayList<>(List.of(38f, 113f));
            if (department) x.add(status ? 329f : 370f);
            if (status) x.add(485f);
            x.add(565f);
            do {
                var page = new PDPage(PDRectangle.A4);
                doc.addPage(page);
                try (var out = new PDPageContentStream(doc, page)) {
                    out.setNonStrokingColor(0f, .34f, .24f);
                    text(out,font,19,38,788,"Narra   /   Employee directory");
                    text(out,font,9,38,764, LocalDate.now() + "     Luntian Studio     /     " + rows.size() + " records");
                    out.addRect(34,717,527,25);
                    out.fill();
                    out.setNonStrokingColor(1f);
                    for (int i=0; i<headings().size(); i++) text(out,font,10,x.get(i),725,headings().get(i));
                    out.setNonStrokingColor(.08f, .16f, .13f);
                    float y = 698;
                    while (index < rows.size()) {
                        var cells = columns(rows.get(index));
                        var lines = new ArrayList<List<String>>();
                        int height = 1;
                        for (int i=0; i<cells.size(); i++) {
                            var wrapped = wrap(cells.get(i), font, x.get(i+1)-x.get(i)-8);
                            lines.add(wrapped);
                            height = Math.max(height, wrapped.size());
                        }
                        if (y - height*13 < 55) break;
                        for (int i=0; i<lines.size(); i++)
                            for (int j=0; j<lines.get(i).size(); j++)
                                text(out,font,9,x.get(i),y-j*13,lines.get(i).get(j));
                        y -= 13*height + 10;
                        index++;
                    }
                    text(out,font,9,38,32,"Laptop pilot   /   Directory only");
                    text(out,font,9,490,32,String.format(Locale.ROOT, "Page %d",doc.getNumberOfPages()));
                }
            } while (index < rows.size());
            doc.save(path.toFile());
        }
    }
}
