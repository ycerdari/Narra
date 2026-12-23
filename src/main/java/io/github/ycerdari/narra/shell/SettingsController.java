package io.github.ycerdari.narra.shell;

import io.github.ycerdari.narra.domain.Workspace;
import io.github.ycerdari.narra.domain.Workspace.Account;
import io.github.ycerdari.narra.domain.Workspace.Role;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import java.util.List;
import java.util.function.Supplier;

import static io.github.ycerdari.narra.shell.Visuals.visible;

public final class SettingsController {
    @FXML private ToggleButton light, dark, system;
    @FXML private CheckBox compact, enabled;
    @FXML private Button examples, lock, password, addAccount, updateAccount, addOption, refresh;
    @FXML private VBox administration;
    @FXML private ComboBox<Account> accounts;
    @FXML private ComboBox<Role> role;
    @FXML private ComboBox<String> option;
    @FXML private TextField optionName;
    @FXML private ListView<String> audit;
    private ShellController shell;

    void init(ShellController shell) {
        this.shell = shell;
        int i = 0;
        for (var button : List.of(light, dark, system)) {
            var mode = ShellController.Theme.values()[i++];
            Region swatch = new Region();
            swatch.setPrefSize(118, 57);
            swatch.getStyleClass().addAll("swatch", "swatch-" + button.getId());
            button.setGraphic(swatch);
            button.setOnAction(e -> shell.chooseTheme(mode));
        }
        compact.setOnAction(e -> shell.setCompact(compact.isSelected()));
        lock.setOnAction(e -> shell.lock());
        password.setOnAction(e -> credentials(false));
        addAccount.setOnAction(e -> credentials(true));
        role.getItems().setAll(Role.values());
        option.getItems().setAll("Department", "Position");
        option.getSelectionModel().selectFirst();
        refresh.setOnAction(e -> shell.refresh());
        examples.setOnAction(e -> {
            if (shell.confirm("Add eight fictional employees?", "These files will stay in the pilot database. The first ID will be 0023.", "Load examples"))
                shell.work(shell.session()::loadExamples, data -> {
                    shell.replace(data);
                    shell.showToday();
                }, shell::message);
        });
        accounts.valueProperty().addListener((o, old, next) -> {
            updateAccount.setDisable(next == null || next.username().equals(shell.session().username()));
            role.setValue(next == null ? Role.REVIEWER : next.role());
            enabled.setSelected(next != null && next.enabled());
        });
        updateAccount.setOnAction(e -> {
            var target = accounts.getValue();
            var selected = role.getValue();
            boolean allow = enabled.isSelected();
            if (target != null && shell.confirm("Change access for " + target.username() + "?",
                    allow ? "Assign " + selected + " access." : "Disable sign-in for this account.", "Apply"))
                save(() -> shell.session().updateAccount(target.username(), selected, allow), "Access updated.");
        });
        addOption.setOnAction(e -> {
            boolean department = option.getSelectionModel().getSelectedIndex() == 0;
            String name = optionName.getText();
            save(() -> shell.session().addOption(department, name), "Added " + name.strip() + ".");
        });
        clear();
    }

    private void save(Supplier<Workspace> action, String message) {
        shell.work(action, result -> {
            shell.replace(result);
            optionName.clear();
            shell.message(message);
        }, shell::message);
    }

    private void credentials(boolean creating) {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.initOwner(lock.getScene().getWindow());
        dialog.setTitle("Narra");
        dialog.setHeaderText(creating ? "New local account" : "Change passphrase");
        DialogPane pane = dialog.getDialogPane();
        pane.getStylesheets().setAll(lock.getScene().getRoot().getStylesheets());
        TextField user = new TextField();
        user.setPromptText("Username");
        ComboBox<Role> access = new ComboBox<>();
        access.getItems().setAll(Role.values());
        access.setValue(Role.REVIEWER);
        var current = new PasswordField();
        current.setPromptText("Current passphrase");
        var next = new PasswordField();
        next.setPromptText("New passphrase");
        var repeat = new PasswordField();
        repeat.setPromptText("Confirm new passphrase");
        var form = new VBox(10);
        form.setPrefWidth(360);
        if (creating) form.getChildren().addAll(user, access);
        else form.getChildren().add(current);
        form.getChildren().addAll(next, repeat, new Label("Use at least 15 characters."));
        pane.setContent(form);
        pane.getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        if (dialog.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) return;
        String name = user.getText(), secret = next.getText(), old = current.getText();
        var chosen = access.getValue();
        if (!secret.equals(repeat.getText())) {
            shell.message("Passphrases did not match. Try again.");
            return;
        }
        if (creating) save(() -> shell.session().createAccount(name, secret, chosen), "Local account created.");
        else shell.work(() -> {
            shell.session().changePassword(old, secret);
            return true;
        }, ignored -> shell.message("Passphrase updated."), shell::message);
    }

    void clear() {
        visible(administration, false);
        audit.getItems().clear();
        accounts.getItems().clear();
        role.setValue(Role.REVIEWER);
        enabled.setSelected(false);
        optionName.clear();
        updateAccount.setDisable(true);
    }

    void configure() {
        visible(administration, shell.admin());
        visible(examples, shell.admin() && shell.data().people().isEmpty() && "0001".equals(shell.data().nextCode()));
        accounts.getItems().setAll(shell.data().accounts());
        accounts.getSelectionModel().clearSelection();
        updateAccount.setDisable(true);
        audit.getItems().setAll(shell.data().audit());
    }

    void compact(boolean dense) { compact.setSelected(dense); }
    void select(ShellController.Theme theme) {
        light.setSelected(theme == ShellController.Theme.LIGHT);
        dark.setSelected(theme == ShellController.Theme.DARK);
        system.setSelected(theme == ShellController.Theme.SYSTEM);
    }
}
