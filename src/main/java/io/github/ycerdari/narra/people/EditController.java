package io.github.ycerdari.narra.people;

import io.github.ycerdari.narra.demo.Employee;
import io.github.ycerdari.narra.demo.Workspace;
import io.github.ycerdari.narra.demo.Workspace.Issue;
import io.github.ycerdari.narra.shell.ShellController;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import java.util.List;

import static io.github.ycerdari.narra.shell.Visuals.visible;

public final class EditController {
    @FXML private Label crumb, heading, error;
    @FXML private TextField fullName, job, email, contactName, relationship, phone;
    @FXML private ComboBox<String> department;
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
        department.getItems().setAll(Workspace.DEPARTMENTS);
        cancel.setOnAction(e -> parent.cancel());
        save.setOnAction(e -> commit());
    }

    void begin(Employee person, Issue issue) {
        task = issue;
        original = person;
        boolean fresh = person == null;
        visible(error, false);
        crumb.setText(fresh ? "People    /    ID preview    " + shell.data().nextCode() : "People    /    " + person.name() + "    /    " + person.code());
        heading.setText(fresh ? "New employee" : issue == Issue.CONTACT ? "Emergency contact" : "Edit 201 file");
        visible(general, issue != Issue.CONTACT);
        fullName.setText(fresh ? "" : person.name());
        job.setText(fresh ? "" : person.role());
        department.setValue(fresh ? Workspace.DEPARTMENTS.getFirst() : person.department());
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

    private List<String> values() {
        return List.of(fullName.getText(), job.getText(), department.getValue(), email.getText(),
                contactName.getText(), relationship.getText(), phone.getText());
    }
    boolean dirty() { return !values().equals(baseline); }

    void commit() {
        try {
            if (task == Issue.CONTACT && contactName.getText().isBlank())
                throw new IllegalArgumentException("Enter a contact name and a phone number.");
            if (task == Issue.POSITION && job.getText().isBlank())
                throw new IllegalArgumentException("Enter the missing position.");
            if (task == Issue.EMAIL && email.getText().isBlank())
                throw new IllegalArgumentException("Enter the missing work email.");
            Employee saved = shell.data().save(original, fullName.getText().strip(), job.getText().strip(),
                    department.getValue(), email.getText().strip(), contactName.getText().strip(),
                    relationship.getText().strip(), phone.getText().strip());
            parent.closeEditor();
            if (task != null) shell.savedTask(saved, task);
            else {
                parent.open(saved, null, false);
                shell.message("Saved " + saved.code() + " for this session.");
            }
        } catch (IllegalArgumentException e) {
            error.setText(e.getMessage());
            visible(error, true);
        }
    }
}
