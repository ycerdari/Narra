package io.github.ycerdari.narra.shell;

import io.github.ycerdari.narra.domain.Employee;
import io.github.ycerdari.narra.domain.Workspace;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.fxml.FXML;
import javafx.print.PrinterJob;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.FileChooser;

import java.io.IOException;
import io.github.ycerdari.narra.pilot.Session.DirectoryRow;
import io.github.ycerdari.narra.pilot.Session.Output;
import java.util.function.Consumer;
import java.util.List;

import static io.github.ycerdari.narra.shell.Visuals.icon;

public final class ReportsController {
    @FXML private TableView<Employee> table;
    @FXML private TableColumn<Employee, String> code, name, team, state;
    @FXML private Label count;
    @FXML private ComboBox<String> department, status;
    @FXML private TextField find;
    @FXML private Button insights, attendanceReports, export, print, pdf, refresh;
    @FXML private CheckBox showTeam, showState;
    private ShellController shell;

    void init(ShellController controller) {
        shell = controller;
        insights.setOnAction(e->shell.time("Analytics"));
        attendanceReports.setOnAction(e->shell.time("Reports"));
        icon(export, "export");
        department.getItems().add(Workspace.ALL);
        refresh.setOnAction(e -> shell.refresh());
        showTeam.setOnAction(e -> team.setVisible(showTeam.isSelected()));
        showState.setOnAction(e -> state.setVisible(showState.isSelected()));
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

    void configure() {
        Visuals.visible(insights,!shell.reviewer());
        Visuals.visible(attendanceReports,!shell.reviewer());
        var selected = department.getValue();
        department.getItems().setAll(Workspace.ALL);
        department.getItems().addAll(shell.data().departments());
        department.setValue(department.getItems().contains(selected) ? selected : Workspace.ALL);
        Visuals.visible(status, !shell.reviewer());
        refresh();
    }

    @FXML void clear() {
        team.setVisible(true);
        state.setVisible(true);
        showTeam.setSelected(true);
        showState.setSelected(true);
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
        for (var command : List.of(export, pdf, print))
            command.setDisable(filtered.isEmpty() || shell.reviewer());
        count.setText(filtered.size() + (filtered.size() == 1 ? " record" : " records")
                + "    /    Contact details, salary and government IDs excluded");
    }

    private void authorized(Output type, Consumer<DirectoryReport> action) {
        var preview = table.getItems().stream().map(e -> new DirectoryRow(e.code(), e.name(), e.department(), statusOf(e))).toList();
        var codes = preview.stream().map(DirectoryRow::code).toList();
        shell.work(() -> shell.session().directory(codes, type), rows -> {
            if (!preview.equals(rows)) {
                count.setText("Records changed. Refresh the directory before exporting.");
                return;
            }
            action.accept(new DirectoryReport(rows, team.isVisible(), state.isVisible()));
        }, count::setText);
    }

    @FXML private void export() { save(false); }
    @FXML private void pdf() { save(true); }
    @FXML private void print() { authorized(Output.PRINT, this::printReport); }

    private void save(boolean asPdf) {
        String ext = asPdf ? "pdf" : "csv";
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Save employee directory");
        chooser.setInitialFileName("Narra-directory." + ext);
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter(asPdf ? "PDF" : "CSV", "*." + ext));
        var target = chooser.showSaveDialog(table.getScene().getWindow());
        if (target == null) return;
        authorized(asPdf ? Output.PDF : Output.CSV, report -> shell.work(() -> {
            try {
                report.write(target.toPath(), asPdf);
                return "Saved " + report.rows().size() + " rows to " + target.getName();
            } catch (IOException | SecurityException | IllegalArgumentException ex) {
                throw new IllegalStateException("Cannot save this report. Check the target and installed fonts, or try CSV.", ex);
            }
        }, count::setText, count::setText));
    }

    private void printReport(DirectoryReport report) {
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
        var items = report.rows();
        for (int first = 0; first < items.size(); first += perPage) {
            var sheet = new VBox(4, new Label("Narra    /    Employee directory    /    Page " + (first / perPage + 1)));
            sheet.setPrefWidth(page.getPrintableWidth());
            sheet.setStyle("-fx-font-size: 10pt; -fx-background-color: white;");
            sheet.getChildren().add(printRow(report.headings()));
            for (var e : items.subList(first, Math.min(first + perPage, items.size()))) {
                sheet.getChildren().add(printRow(report.columns(e)));
            }
            if (!job.printPage(sheet)) {
                job.cancelJob();
                count.setText("Printing stopped. Check the printer and retry.");
                return;
            }
        }
        count.setText(job.endJob() ? "Directory sent to the printer." : "Printing failed.");
    }

    private GridPane printRow(List<String> values) {
        var row = new GridPane();
        for (int i=0; i<values.size(); i++) {
            var column = new ColumnConstraints();
            column.setPercentWidth(i == 0 ? 15 : 85.0 / (values.size()-1));
            row.getColumnConstraints().add(column);
        }
        for (int i = 0; i < values.size(); i++) row.add(new Label(values.get(i)), i, 0);
        return row;
    }
}
