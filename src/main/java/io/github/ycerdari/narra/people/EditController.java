package io.github.ycerdari.narra.people;

import io.github.ycerdari.narra.domain.Employee;
import io.github.ycerdari.narra.domain.Draft;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import io.github.ycerdari.narra.domain.Workspace.Issue;
import io.github.ycerdari.narra.shell.ShellController;
import io.github.ycerdari.narra.shell.FormFeedback;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import java.util.List;

import static io.github.ycerdari.narra.shell.Visuals.visible;

public final class EditController {
    @FXML private Label crumb, heading, error;
    @FXML private TextField fullName, email, contactName, relationship, phone, mobile, startDate;
    @FXML private ComboBox<String> department, job, type, civil;
    @FXML private VBox general;
    @FXML private ScrollPane scroll;
    @FXML private Button cancel, save;
    private Employee original;
    private Issue task;
    private List<String> baseline;
    private ShellController shell;
    private EmployeeController parent;

    void init(ShellController controller, EmployeeController owner) {
        shell = controller;
        parent = owner;
        department.valueProperty().addListener((o,a,b)->{
            var current=job.getValue();
            job.getItems().setAll("");
            shell.data().jobs().stream().filter(j->j.enabled()&&(j.department().isBlank()||j.department().equals(b)))
                    .forEach(j->job.getItems().add(j.name()));
            job.setValue(current!=null&&job.getItems().contains(current)?current:"");
        });
        type.getItems().setAll(Draft.TYPES);
        civil.getItems().setAll(Draft.CIVIL);
        cancel.setOnAction(e -> parent.cancel());
        save.setOnAction(e -> commit());
    }

    void begin(Employee person, Issue issue) {
        task = issue;
        original = person;
        boolean fresh = person == null;
        FormFeedback.reset(error);
        crumb.setText(fresh ? "People    /    ID preview    " + shell.data().nextCode() : "People    /    " + person.name() + "    /    " + person.code());
        heading.setText(fresh ? "New employee" : issue == Issue.CONTACT ? "Emergency contact" : "Edit 201 file");
        visible(general, issue != Issue.CONTACT);
        boolean structured=!fresh&&shell.data().entries().stream().anyMatch(e->e.code().equals(person.code())&&e.kind()==io.github.ycerdari.narra.domain.Entry.Kind.Personal);
        fullName.setEditable(!structured);
        fullName.setTooltip(structured?new Tooltip("Change the name under Personal details."):null);
        fullName.setText(fresh ? "" : person.name());
        job.getItems().setAll("");
        job.getItems().addAll(shell.data().jobs().stream().filter(j->j.enabled()&&(j.department().isBlank()||!fresh&&j.department().equals(person.department()))).map(j->j.name()).toList());
        job.setValue(fresh ? "" : person.role());
        department.getItems().setAll(shell.data().departments());
        department.setValue(fresh ? "" : person.department());
        type.setValue(fresh ? "" : person.type());
        civil.setValue(fresh ? "" : person.civilStatus());
        mobile.setText(fresh ? "" : person.mobile());
        startDate.setText(fresh || person.start() == null ? "" : person.start().toString());
        email.setText(fresh ? "" : person.email());
        contactName.setText(fresh ? "" : person.contact());
        relationship.setText(fresh ? "" : person.relationship());
        phone.setText(fresh ? "" : person.phone());
        baseline = values();
        scroll.setVvalue(0);
        Platform.runLater(() -> {
            var first = issue == Issue.CONTACT ? contactName : issue == Issue.EMAIL ? email : issue == Issue.POSITION ? job : fullName;
            first.requestFocus();
        });
    }

    void clear() {
        for (TextField field : List.of(fullName, email, contactName, relationship, phone, mobile, startDate)) field.clear();
        for (ComboBox<String> field : List.of(department, job, type, civil)) field.setValue("");
        original = null;
        baseline = List.of();
        crumb.setText("");
    }

    private List<String> values() {
        return List.of(fullName.getText(), job.getValue(), department.getValue(), email.getText(),
                contactName.getText(), relationship.getText(), phone.getText(), mobile.getText(),
                startDate.getText(), type.getValue(), civil.getValue());
    }
    boolean dirty() { return !values().equals(baseline); }

    void commit() {
        try {
            if (task == Issue.CONTACT && contactName.getText().isBlank())
                throw new IllegalArgumentException("Enter a contact name and a phone number.");
            if (task == Issue.POSITION && job.getValue().isBlank())
                throw new IllegalArgumentException("Enter the missing position.");
            if (task == Issue.EMAIL && email.getText().isBlank())
                throw new IllegalArgumentException("Enter the missing work email.");
            var draft = new Draft(fullName.getText(), job.getValue(), department.getValue(), email.getText(),
                    contactName.getText(), relationship.getText(), phone.getText(), mobile.getText(), civil.getValue(),
                    type.getValue(), startDate.getText().isBlank() ? null : LocalDate.parse(startDate.getText().strip()));
            if (original == null && shell.data().people().stream().anyMatch(p -> p.name().equalsIgnoreCase(draft.name()))
                    && !shell.confirm("Another file has this name", "Check for duplicate records before proceeding.", "Create anyway")) return;
            shell.work(() -> shell.session().save(original, draft), change -> {
                parent.closeEditor();
                shell.replace(change.workspace());
                Employee saved = change.saved();
                if (task != null) shell.savedTask(saved, task);
                else {
                    parent.open(saved, null, false);
                    shell.success("Saved employee " + saved.code() + ".");
                }
            }, this::failed);
        } catch (DateTimeParseException ex) {
            failed("Enter a valid start date using YYYY-MM-DD.");
        } catch (IllegalArgumentException ex) {
            failed(ex.getMessage());
        }
    }

    private void failed(String text) {
        var key = text.toLowerCase(java.util.Locale.ROOT);
        Control field = key.contains("email") ? email : key.contains("mobile") ? mobile
                : key.contains("start date") ? startDate : key.contains("department") ? department
                : key.contains("position") ? job : key.contains("relationship") ? relationship
                : key.contains("phone") || key.contains("contact") ?
                    (contactName.getText().isBlank() || key.startsWith("check contact name") ? contactName : phone)
                : key.contains("full name") ? fullName : null;
        if (field == null || (task == Issue.CONTACT && field.getParent() == general)) {
            FormFeedback.reset(error);
            error.getStyleClass().add("error");
            error.setText(text);
            visible(error, true);
            return;
        }
        FormFeedback.show(error, text, field);
        Platform.runLater(() -> {
            var content = scroll.getContent();
            double extra = content.getBoundsInLocal().getHeight() - scroll.getViewportBounds().getHeight();
            if (extra > 0) {
                double y = content.sceneToLocal(field.localToScene(field.getBoundsInLocal())).getMinY();
                scroll.setVvalue(Math.clamp((y - 55) / extra, 0, 1));
            }
        });
    }
}
