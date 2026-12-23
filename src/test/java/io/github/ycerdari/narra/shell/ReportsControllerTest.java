package io.github.ycerdari.narra.shell;

import io.github.ycerdari.narra.pilot.Session.DirectoryRow;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

class ReportsControllerTest {
    @Test void exportedColumnsFollowThePreview() {
        var records = List.of(new DirectoryRow("0024", "Luis Reyes", "Technology", "Inactive"),
                new DirectoryRow("0023", "Mara Santos", "Design", "Active"));
        assertEquals("ID,Employee,Department,Status\r\n"
                + "\"0024\",\"Luis Reyes\",\"Technology\",\"Inactive\"\r\n"
                + "\"0023\",\"Mara Santos\",\"Design\",\"Active\"\r\n", new DirectoryReport(records, true, true).csv());
        assertEquals("ID,Employee\r\n\"0024\",\"Luis Reyes\"\r\n\"0023\",\"Mara Santos\"\r\n",
                new DirectoryReport(records, false, false).csv());
    }

    @Test void csvQuotesNamesAndNeutralizesFormulaCharacters() {
        for (String prefix : List.of("=", "+", "-", "@")) {
            var row = new DirectoryRow("0010", "  " + prefix + "Last, \"First\"", "Design", "Active");
            assertTrue(new DirectoryReport(List.of(row), true, true).csv().contains("\"'" + prefix + "Last, \"\"First\"\"\""));
        }
    }

    @Test void multipagePdfPreservesOrderAndExcludesHiddenColumns(@TempDir Path folder) throws IOException {
        var rows = IntStream.range(1, 91).mapToObj(i ->
                new DirectoryRow("N" + i, "Dela Peña " + i, "Hidden Department", "Active")).toList();
        Path pdf = folder.resolve("preview.pdf");
        new DirectoryReport(rows, false, true).write(pdf, true);
        try (var document = Loader.loadPDF(pdf.toFile())) {
            assertTrue(document.getNumberOfPages() >= 3);
            String text = new PDFTextStripper().getText(document);
            assertTrue(text.indexOf("Dela Peña 1") >= 0);
            assertTrue(text.indexOf("Dela Peña 90") > text.indexOf("Dela Peña 1"));
            assertFalse(text.contains("Hidden Department"));
        }
    }
}
