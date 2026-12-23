package io.github.ycerdari.narra.shell;

import io.github.ycerdari.narra.demo.Employee;
import io.github.ycerdari.narra.demo.Workspace;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ReportsControllerTest {
    @Test void exportContainsOnlyTheSelectedRowsAndFourDirectoryFields() {
        var data = new Workspace();
        var csv = ReportsController.csv(List.of(data.changeStatus(data.get("0024")), data.get("0023")));
        assertEquals("ID,Employee,Department,Status\r\n"
                + "\"0024\",\"Luis Reyes\",\"Technology\",\"Inactive\"\r\n"
                + "\"0023\",\"Mara Santos\",\"Design\",\"Active\"\r\n", csv);
    }

    @Test void csvQuotesNamesAndNeutralizesLeadingFormulaCharacters() {
        for (String prefix : List.of("=", "+", "-", "@")) {
            var row = new Employee("0010", "  " + prefix + "Last, \"First\"", "", "Design",
                    "", "", "", "", -1, true);
            assertTrue(ReportsController.csv(List.of(row)).contains("\"'" + prefix + "Last, \"\"First\"\"\""));
        }
    }
}
