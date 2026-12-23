package io.github.ycerdari.narra.people;

import io.github.ycerdari.narra.domain.Employee;
import io.github.ycerdari.narra.domain.Workspace;
import io.github.ycerdari.narra.domain.Workspace.Issue;
import io.github.ycerdari.narra.shell.ShellController;
import io.github.ycerdari.narra.shell.SaveDialog;
import javafx.fxml.FXML;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.image.ImageView;
import javafx.scene.layout.*;

import java.util.*;

import static io.github.ycerdari.narra.shell.Visuals.*;

public final class EmployeeController {
    @FXML private SplitPane split;
    @FXML private HBox commands;
    @FXML private VBox directory, content;
    @FXML private StackPane details, picture;
    @FXML private ScrollPane file;
    @FXML private Parent editor;
    @FXML private EditController editorController;
    @FXML private Label crumb, name, position, code, count, empty;
    @FXML private Button back, create, edit, report, reload, archive, sort, record, privateTab, history;
    @FXML private TextField find;
    @FXML private ComboBox<String> department, status;
    @FXML private ListView<Employee> rows;
    @FXML private ImageView skyline;

    private ShellController shell;
    private Employee person;
    private Issue task;
    private boolean byName, updating, narrow, detailOnly;
    private double divider = .307;

    public void init(ShellController controller) {
        shell = controller;
        split.setDividerPositions(divider);
        editorController.init(controller, this);
        icon(create, "add");
        icon(edit, "edit");
        icon(report, "reports");
        icon(privateTab, "lock");
        icon(back, "back");
        report.setOnAction(e -> shell.showReports());
        department.getItems().add(Workspace.ALL);
        reload.setOnAction(e -> shell.refresh());
        department.setValue(Workspace.ALL);
        status.getItems().setAll("Active", "Inactive", "All");
        status.setValue("Active");
        rows.setCellFactory(list -> new ListCell<>() {
            @Override protected void updateItem(Employee p, boolean unused) {
                super.updateItem(p, unused);
                setGraphic(unused ? null : personRow(p, p.active() ? role(p) : "Inactive", p.code()));
                setAccessibleText(unused ? null : p.name() + " " + p.code());
            }
        });
        rows.setPlaceholder(label("No matching employees", "subtle"));
        rows.getSelectionModel().selectedItemProperty().addListener((o, prev, p) -> {
            if (!updating && p != null) select(p);
        });
        rows.setOnMouseClicked(e -> {
            if (person == null) return;
            detailOnly = true;
            layout();
            if (e.getClickCount() == 2 && person.active()) edit();
        });
        rows.setOnKeyPressed(e -> {
            if (e.getCode() == javafx.scene.input.KeyCode.ENTER && person != null) {
                detailOnly = true;
                layout();
            }
        });
        find.textProperty().addListener(o -> filter());
        department.valueProperty().addListener(o -> filter());
        status.valueProperty().addListener(o -> filter());
        split.widthProperty().addListener((o, prev, now) -> {
            if (now.doubleValue() <= 0) return;
            boolean compact = now.doubleValue() < 865;
            if (narrow != compact) {
                narrow = compact;
                if (!narrow) detailOnly = false;
                layout();
            }
        });
        details.widthProperty().addListener(o -> {
            visible(skyline, details.getWidth() > 780);
            if (person != null && record.getStyleClass().contains("chosen") && file.isVisible())
                arrangeFields();
        });
        visible(skyline, false);
    }
    public void theme(boolean dark) { bay(skyline, dark); }

    private void layout() {
        visible(commands, !editor.isVisible());
        boolean showDetail = narrow && (detailOnly || editor.isVisible());
        visible(back, showDetail && !editor.isVisible());
        visible(create, !shell.reviewer());
        visible(edit, !shell.reviewer() && (!narrow || showDetail));
        visible(archive, shell.admin() && (!narrow || showDetail));
        visible(report, !narrow);
        if (narrow) {
            if (!split.getDividers().isEmpty()) divider = split.getDividerPositions()[0];
            split.getItems().setAll(showDetail ? details : directory);
        } else if (split.getItems().size() != 2) {
            split.getItems().setAll(directory, details);
            split.setDividerPositions(divider);
        }
    }

    @FXML private void listOnly() {
        detailOnly = false;
        shell.message("Select an employee to open their 201 file.");
        layout();
        rows.scrollTo(Math.max(0, rows.getSelectionModel().getSelectedIndex() - 1));
    }

    public void configure() {
        updating = true;
        var previous = department.getValue();
        department.getItems().setAll(Workspace.ALL);
        department.getItems().addAll(shell.data().departments());
        department.setValue(department.getItems().contains(previous) ? previous : Workspace.ALL);
        updating = false;
        visible(status, !shell.reviewer());
        visible(history, !shell.reviewer());
        visible(privateTab, !shell.reviewer());
        record.setText(shell.reviewer() ? "Directory" : "201 File");
        layout();
    }

    public void refresh() {
        filter();
        layout();
    }

    @FXML private void sort() {
        byName = !byName;
        sort.setText(byName ? "Name" : "ID");
        filter();
    }

    public void reset() {
        byName = false;
        sort.setText("ID");
        person = null;
        find("");
    }

    private void filter() {
        if (updating) return;
        var matches = shell.data().people().stream()
                .filter(Workspace.search(find.getText(), department.getValue()))
                .filter(p -> "All".equals(status.getValue()) || p.active() == "Active".equals(status.getValue()))
                .sorted(Comparator.comparing(byName ? Employee::name : Employee::code, String.CASE_INSENSITIVE_ORDER))
                .toList();
        updating = true;
        if (!rows.getItems().equals(matches)) rows.getItems().setAll(matches);
        count.setText(String.valueOf(matches.size()));
        int index = 0;
        if (person != null) {
            for (int i = 0; i < matches.size(); i++) {
                if (matches.get(i).code().equals(person.code())) index = i;
            }
        }
        if (!matches.isEmpty()) rows.getSelectionModel().select(index);
        updating = false;
        rows.scrollTo(Math.max(0, index - 1));
        select(matches.isEmpty() ? null : matches.get(index));
    }

    private void select(Employee next) {
        person = next;
        task = null;
        taskControls();
        visible(empty, next == null);
        visible(file, next != null);
        if (next == null) {
            picture.getChildren().clear();
            content.getChildren().clear();
            for (Label field : List.of(crumb, name, position, code)) field.setText("");
            return;
        }
        crumb.setText("People    /    Employee Masterfile    /    " + next.code());
        name.setText(next.name());
        position.setText(role(next) + "    ·    " + next.department());
        code.setText((next.active() ? "Active" : "Inactive") + "    ·    Employee ID   " + next.code());
        picture.getChildren().setAll(portrait(next, 114, false));
        record();
    }

    public void find(String text) {
        updating = true;
        department.setValue(Workspace.ALL);
        status.setValue("Active");
        find.setText(text);
        updating = false;
        detailOnly = false;
        refresh();
    }

    public void open(Employee next, Issue issue, boolean showHistory) {
        person = next;
        find("");
        if (!next.active()) {
            status.setValue("Inactive");
            rows.getSelectionModel().select(next);
        }
        task = issue;
        taskControls();
        detailOnly = true;
        layout();

        if (showHistory) history();
        if (issue != null) shell.message(issue.instruction + "   Choose Edit to continue.");
    }

    private void taskControls() {
        edit.setDisable(person == null || !person.active());
        archive.setDisable(person == null);
        archive.setText(person != null && !person.active() ? "Reactivate" : "Mark inactive");
    }
    private String role(Employee p) { return p.role().isBlank() ? "No position" : p.role(); }
    private static String value(String field) { return field.isBlank() ? "Missing" : field; }

    @FXML private void record() {
        selected(record, record, privateTab, history);
        content.getChildren().clear();
        file.setVvalue(0);
        section("Employment", "Department", person.department(), "Position", role(person),
                "Status", person.active() ? "Active" : "Inactive");
        if (!person.active()) section("Inactive record", "Date", String.valueOf(person.inactiveDate()), "Reason", person.inactiveReason());
        if (shell.reviewer()) {
            arrangeFields();
            return;
        }
        section("Personal and employment details", "Civil status", value(person.civilStatus()),
                "Employment type", value(person.type()), "Start date", person.start() == null ? "Missing" : person.start().toString());
        section("Contact details", "Work email", value(person.email()), "Mobile", value(person.mobile()));
        section("Emergency contact", "Name", value(person.contact()), "Relationship",
                person.relationship().isBlank() ? "—" : person.relationship(), "Phone", value(person.phone()));
        arrangeFields();
    }

    private void section(String title, String... fields) {
        if (!content.getChildren().isEmpty()) content.getChildren().add(new Separator());
        GridPane grid = new GridPane();
        grid.setHgap(15);
        grid.setVgap(12);
        for (int i = 0; i < fields.length; i += 2) {
            var pair = new VBox(3, label(fields[i], "muted"), label(fields[i + 1], "strong"));
            pair.setMinWidth(0);
            grid.add(pair, i / 2, 0);
        }
        content.getChildren().addAll(label(title, "section"), grid);
    }

    private void arrangeFields() {
        for (var node : content.getChildren()) {
            if (!(node instanceof GridPane grid)) continue;
            int cols = Math.min(details.getWidth() >= 646 ? 3 : 2, grid.getChildren().size());
            if (grid.getColumnConstraints().size() == cols) continue;
            grid.getColumnConstraints().clear();
            for (int i = 0; i < cols; i++) {
                var column = new ColumnConstraints();
                column.setPercentWidth(100.0 / cols);
                grid.getColumnConstraints().add(column);
            }
            for (int i = 0; i < grid.getChildren().size(); i++)
                GridPane.setConstraints(grid.getChildren().get(i), i % cols, i / cols);
        }
    }

    @FXML private void restricted() {
        selected(privateTab, record, privateTab, history);
        content.getChildren().setAll(label("Restricted information", "h2"),
                label("Pay and government identifiers are outside the laptop pilot.", "subtle"));
    }

    @FXML private void history() {
        selected(history, record, privateTab, history);
        content.getChildren().setAll(label("Employment history", "h2"));
        var items = shell.data().history().stream().filter(e -> e.code().equals(person.code())).toList();
        if (items.isEmpty()) content.getChildren().add(label("No changes recorded.", "subtle"));
        for (var item : items) {
            content.getChildren().add(label(item.time() + "     " + item.description() + "    ·    " + item.actor() + "\n" + item.details(), "body"));
        }
    }

    @FXML private void changeStatus() {
        String action = archive.getText();
        var employee = person;
        var reason = new TextField();
        reason.setAccessibleText("Reason");
        reason.setPromptText("Reason for this change");
        var form = new VBox(6, new Label("Reason"), reason);
        class StatusForm {
            final SaveDialog dialog = new SaveDialog(shell, archive, action + " for " + employee.name() + "?",
                            action, form, this::save);
            void save() {
                String text = reason.getText().strip();
                if (text.isEmpty() || text.length() > 160) {
                    dialog.error(reason, "Enter a reason of 1 to 160 characters.");
                    return;
                }
                var session = shell.session();
                dialog.busy();
                shell.work(() -> session.changeStatus(employee, text), change -> {
                    dialog.finish();
                    shell.replace(change.workspace());
                    open(change.saved(), null, false);
                    shell.success(change.saved().active() ? "Employee reactivated." : "Employee marked inactive.");
                }, error -> dialog.error(reason, error));
            }
        }
        new StatusForm().dialog.show();
    }

    @FXML public void add() { begin(null, null); }
    @FXML private void edit() { begin(person, task); }

    private void begin(Employee p, Issue issue) {
        if (shell.reviewer()) return;
        editorController.begin(p, issue);
        visible(file, false);
        visible(empty, false);
        visible(editor, true);
        directory.setDisable(true);
        shell.message("Editing a 201 file. Save or cancel to return.");
        layout();
    }

    public boolean dirty() { return editor.isVisible() && editorController.dirty(); }
    public void saveIfEditing() { if (editor.isVisible()) editorController.commit(); }
    void cancel() {
        if (!dirty() || shell.allowDiscard()) closeEditor();
    }

    public void closeEditor() {
        if (!editor.isVisible()) return;
        visible(editor, false);
        editorController.clear();
        visible(file, person != null);
        visible(empty, person == null);
        directory.setDisable(false);
        shell.message("Local workspace");
        layout();
    }
}
