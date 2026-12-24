package io.github.ycerdari.narra.shell;

import io.github.ycerdari.narra.domain.Employee;
import io.github.ycerdari.narra.domain.Workspace.Issue;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.image.ImageView;
import javafx.scene.layout.VBox;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

import static io.github.ycerdari.narra.shell.Visuals.*;

public final class TodayController {
    private record Row(Employee person, String text, String time, Issue issue) {}
    private ShellController shell;
    private boolean changes;
    @FXML private ListView<Row> rows;
    @FXML private Label date;
    @FXML private ImageView bay;
    @FXML private VBox detail;
    @FXML private ScrollPane detailPane;
    @FXML private ToggleButton detailsToggle;
    @FXML private SplitPane split;
    @FXML private Button live, pending, recent, create, refresh;

    void init(ShellController controller) {
        shell = controller;
        live.setOnAction(e->shell.time("Review"));
        split.setDividerPositions(.59);
        icon(create, "add");
        icon(refresh, "refresh");
        refresh.setOnAction(e -> shell.refresh());
        icon(detailsToggle, "pane");
        create.setOnAction(e -> shell.newFile());
        rows.setCellFactory(list -> new ListCell<>() {
            @Override protected void updateItem(Row row, boolean empty) {
                super.updateItem(row, empty);
                setGraphic(empty ? null : personRow(row.person, row.text, row.time));
                setAccessibleText(empty ? null : row.person.name() + " " + row.text);
            }
        });
        rows.getSelectionModel().selectedItemProperty().addListener((o, old, row) -> preview(row));
        rows.setOnMouseClicked(e -> {
            if (e.getClickCount() == 2 && rows.getSelectionModel().getSelectedItem() != null)
                open(rows.getSelectionModel().getSelectedItem());
        });
        bay.fitWidthProperty().bind(rows.widthProperty().multiply(.54));
        bay.fitHeightProperty().bind(bay.fitWidthProperty().divide(3));
        bay.visibleProperty().bind(rows.widthProperty().greaterThanOrEqualTo(425)
                .and(split.heightProperty().greaterThan(435)));
        bay.managedProperty().bind(bay.visibleProperty());
        detailsToggle.setOnAction(e -> {
            if (detailsToggle.isSelected()) reveal();
            else split.getItems().remove(detailPane);
        });
    }

    void theme(boolean dark) { bay(bay, dark); }

    private void reveal() {
        if (!split.getItems().contains(detailPane)) {
            split.getItems().add(detailPane);
            split.setDividerPositions(.59);
        }
        detailsToggle.setSelected(true);
    }

    @FXML void showPending() { changes = false; refresh(); }
    @FXML private void showRecent() { changes = true; refresh(); }

    @FXML void refresh() {
        var tasks = shell.data().tasks();
        var clock=shell.data().attendance();
        long working=clock.records.values().stream().filter(p->p.f(3).isBlank()).filter(p->clock.day(p.code(),p.day()).status().equals("Working")).count();
        live.setText("Attendance   "+working+" working   ·   "+clock.pending.size()+" requests");
        date.setText(LocalDate.now().format(DateTimeFormatter.ofPattern("d MMMM uuuu", Locale.ENGLISH)));
        pending.setText("Needs review   " + tasks.size());
        selected(changes ? recent : pending, pending, recent);
        rows.getItems().clear();
        if (changes) {
            for (var event : shell.data().history()) {
                rows.getItems().add(new Row(shell.data().get(event.code()), event.description(), event.time(), null));
            }
        } else {
            for (var task : tasks) rows.getItems().add(new Row(task.person(), task.issue().label, "›", task.issue()));
        }
        rows.setPlaceholder(label(shell.data().people().isEmpty()
                ? "No employees yet. Create a file or load examples in Settings."
                : changes ? "No changes recorded" : "All caught up", "subtle"));
        if (!rows.getItems().isEmpty()) rows.getSelectionModel().selectFirst();
        else preview(null);
    }

    private void open(Row item) { shell.open(item.person, item.issue, item.issue == null); }

    private void preview(Row row) {
        detailPane.setVvalue(0);
        detail.getChildren().setAll(label(changes ? "Selected change" : "Selected task", "subtle"));
        if (row == null) {
            detail.getChildren().clear();
            if (!changes && shell.data().tasks().isEmpty()) {
                detail.getChildren().add(label("All caught up", "title"));
                detail.getChildren().add(label("New incomplete files will appear in the review queue.", "body"));
            }
            return;
        }
        var p = row.person;
        var open = button(row.issue == null ? "View history" : "Open 201 file", "outlined", () -> open(row));
        open.setId("openRecord");
        var summary=new VBox(7,label(p.name(),"title"),label(p.code()+"    •    "+(p.role().isEmpty()?p.department():p.role()),"subtle"));
        summary.setMinWidth(0);
        var person=new javafx.scene.layout.HBox(15,portrait(p,94,false),summary);
        person.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        Visuals.reveal(detail);
        detail.getChildren().addAll(person,
                new Separator(), label(row.issue == null ? row.text : row.issue.title, "h2"),
                label(row.issue == null ? "Recorded " + row.time : row.issue.instruction, "body"), open);
    }

    void completed(Employee saved, Issue issue) {
        showPending();
        reveal();
        rows.getSelectionModel().clearSelection();
        String text = switch (issue) {
            case EXPIRY -> "Documents updated.";
            case CONTACT -> "Emergency contact added.";
            case EMAIL -> "Work email added.";
            case POSITION -> "Position assigned.";
        };
        var view = button("View history", "outlined", () -> shell.open(saved, null, true));
        view.setId("viewHistory");
        var savedTitle=label("Changes saved","title");
        savedTitle.getStyleClass().add("saved-title");
        var check=label("✓","saved-check");
        check.setAlignment(javafx.geometry.Pos.CENTER);
        savedTitle.setGraphic(check);savedTitle.setGraphicTextGap(12);
        Visuals.reveal(detail);
        detail.getChildren().setAll(savedTitle, label(saved.name() + "    /    " + saved.code(), "strong"),
                label(text, "body"), view);
    }
}
