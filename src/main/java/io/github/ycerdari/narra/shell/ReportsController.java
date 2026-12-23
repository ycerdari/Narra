package io.github.ycerdari.narra.shell;

import io.github.ycerdari.narra.demo.Employee;
import io.github.ycerdari.narra.demo.Workspace;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.fxml.FXML;
import javafx.print.PrinterJob;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.FileChooser;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;

import static io.github.ycerdari.narra.shell.Visuals.icon;

public final class ReportsController {
    @FXML private TableView<Employee> table;
    @FXML private TableColumn<Employee, String> code, name, team, state;
    @FXML private Label count;
    @FXML private ComboBox<String> department, status;
    @FXML private TextField find;
    @FXML private Button export, print;
    private ShellController shell;

    void init(ShellController controller) {
        shell = controller;
        icon(export, "export");
        department.getItems().add(Workspace.ALL);
        department.getItems().addAll(Workspace.DEPARTMENTS);
        status.getItems().addAll("Active", "Inactive", "All");
        code.setCellValueFactory(cell -> new ReadOnlyStringWrapper(cell.getValue().code()));
        name.setCellValueFactory(cell -> new ReadOnlyStringWrapper(cell.getValue().name()));
        team.setCellValueFactory(cell -> new ReadOnlyStringWrapper(cell.getValue().department()));
        state.setCellValueFactory(cell -> new ReadOnlyStringWrapper(statusOf(cell.getValue())));
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        table.setPlaceholder(new Label("No matching employees"));
        clear();
        department.valueProperty().addListener(o -> refresh());
        status.valueProperty().addListener(o -> refresh());
        find.textProperty().addListener(o -> refresh());
    }

    private static String statusOf(Employee e) { return e.active() ? "Active" : "Inactive"; }

    @FXML void clear() {
        department.setValue(Workspace.ALL);
        status.setValue("Active");
        find.clear();
        table.getSortOrder().clear();
        refresh();
    }

    void refresh() {
        var filtered = shell.data().people().stream()
                .filter(Workspace.search(find.getText(), department.getValue()))
                .filter(p -> "All".equals(status.getValue()) || statusOf(p).equals(status.getValue())).toList();
        table.getItems().setAll(filtered);
        table.sort();
        export.setDisable(filtered.isEmpty());
        print.setDisable(filtered.isEmpty());
        count.setText(filtered.size() + (filtered.size() == 1 ? " record" : " records")
                + "    /    Contact details, salary and government IDs excluded");
    }

    private static String field(String value) {
        String safe = value.strip();
        if (!safe.isEmpty() && "=+-@".indexOf(safe.charAt(0)) >= 0) safe = "'" + safe;
        return "\"" + safe.replace("\"", "\"\"") + "\"";
    }

    static String csv(List<Employee> records) {
        var out = new StringBuilder("ID,Employee,Department,Status\r\n");
        for (Employee e : records) {
            out.append(String.join(",", field(e.code()), field(e.name()), field(e.department()), field(statusOf(e)))).append("\r\n");
        }
        return out.toString();
    }

    @FXML private void export() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Save directory preview");
        chooser.setInitialFileName("Narra-demo-directory.csv");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV file", "*.csv"));
        var target = chooser.showSaveDialog(table.getScene().getWindow());
        if (target == null) return;
        try {
            Files.writeString(target.toPath(), csv(table.getItems()), StandardCharsets.UTF_8);
            count.setText("Exported " + table.getItems().size() + " rows to " + target.getName());
        } catch (IOException | SecurityException ex) {
            count.setText("Unable to save. Choose another location or close the file and retry.");
        }
    }

    @FXML private void print() {
        var job = PrinterJob.createPrinterJob();
        if (job == null) {
            count.setText("No printer available. Use Export CSV or install a PDF printer.");
            return;
        }
        if (!job.showPrintDialog(table.getScene().getWindow())) {
            job.cancelJob();
            return;
        }
        var page = job.getJobSettings().getPageLayout();
        int perPage = Math.max(1, (int) ((page.getPrintableHeight() - 70) / 24));
        var items = table.getItems();
        for (int first = 0; first < items.size(); first += perPage) {
            var sheet = new VBox(4, new Label("Narra    /    Sample directory    /    Page " + (first / perPage + 1)));
            sheet.setPrefWidth(page.getPrintableWidth());
            sheet.setStyle("-fx-font-size: 10pt; -fx-background-color: white;");
            sheet.getChildren().add(printRow("ID", "Employee", "Department", "Status"));
            for (var e : items.subList(first, Math.min(first + perPage, items.size()))) {
                sheet.getChildren().add(printRow(e.code(), e.name(), e.department(), statusOf(e)));
            }
            if (!job.printPage(sheet)) {
                job.cancelJob();
                count.setText("Printing stopped. Check the printer and retry.");
                return;
            }
        }
        count.setText(job.endJob() ? "Directory sent to the printer." : "Printing failed.");
    }

    private GridPane printRow(String... values) {
        var row = new GridPane();
        for (double width : new double[]{14, 40, 28, 18}) {
            var column = new ColumnConstraints();
            column.setPercentWidth(width);
            row.getColumnConstraints().add(column);
        }
        for (int i = 0; i < values.length; i++) row.add(new Label(values[i]), i, 0);
        return row;
    }
}
