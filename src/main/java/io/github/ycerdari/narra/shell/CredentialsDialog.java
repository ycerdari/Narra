package io.github.ycerdari.narra.shell;

import io.github.ycerdari.narra.domain.Workspace.Role;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import java.util.Locale;
import java.util.function.Consumer;

/** Keep the form open until the database confirms the write. */
final class CredentialsDialog {
    private final SaveDialog dialog;
    private final TextField user = new TextField();
    private final ComboBox<Role> role = new ComboBox<>();
    private final PasswordField current = new PasswordField(), next = new PasswordField(), repeat = new PasswordField();
    private final ShellController shell;
    private final Consumer<String> created;

    CredentialsDialog(ShellController shell, Button owner, Consumer<String> created) {
        this.shell = shell;
        this.created = created;
        boolean creating = created != null;
        VBox form = new VBox(6);
        if (creating) {
            role.getItems().setAll(Role.values());
            role.setValue(Role.REVIEWER);
            role.setMaxWidth(Double.MAX_VALUE);
            field(form, "Username", user, "localName");
            field(form, "Account role", role, "localRole");
        } else field(form, "Current passphrase", current, "oldPass");
        field(form, "New passphrase (15–256 characters)", next, "newPass");
        field(form, "Confirm new passphrase", repeat, "confirmPass");
        dialog = new SaveDialog(shell, owner, creating ? "New local account" : "Change passphrase",
                creating ? "Create account" : "Save passphrase", form, this::save);
    }

    private void field(VBox form, String title, Control field, String id) {
        var label = new Label(title);
        label.setLabelFor(field);
        field.setId(id);
        form.getChildren().addAll(label, field);
    }

    void show() { dialog.show(); }

    private void save() {
        var name = user.getText().strip().toLowerCase(Locale.ROOT);
        var old = current.getText();
        var secret = next.getText();
        var access = role.getValue();
        if (created != null && !name.matches("[a-z0-9][a-z0-9._-]{2,47}")) {
            dialog.error(user, "Use 3–48 characters. Start with a letter or digit. Periods, hyphens and underscores are allowed.");
        } else if (created == null && old.isBlank()) {
            dialog.error(current, "Enter your current passphrase.");
        } else if (secret.strip().length() < 15 || secret.length() > 256) {
            dialog.error(next, "Use a passphrase of 15 to 256 characters.");
        } else if (!secret.equals(repeat.getText())) {
            repeat.clear();
            dialog.error(repeat, "Passphrases do not match. Confirm your new passphrase again.");
        } else if (created == null && old.equals(secret)) {
            dialog.error(next, "Choose a different passphrase.");
        } else {
            dialog.busy();
            var session = shell.session();
            if (created != null) {
                shell.work(() -> session.createAccount(name, secret, access), result -> {
                    shell.replace(result);
                    dialog.finish();
                    created.accept(name);
                }, message -> dialog.error(user, message));
            } else {
                shell.work(() -> {
                    session.changePassword(old, secret);
                    return true;
                }, done -> {
                    dialog.finish();
                    shell.success("Passphrase updated.");
                }, message -> dialog.error(current, message));
            }
        }
    }
}
