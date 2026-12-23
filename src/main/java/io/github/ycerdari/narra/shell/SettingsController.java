package io.github.ycerdari.narra.shell;

import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import java.util.List;

import static io.github.ycerdari.narra.shell.Visuals.visible;

public final class SettingsController {
    @FXML private ToggleButton light, dark, system;
    @FXML private CheckBox compact;
    @FXML private Button examples, lock, password, manage, addOption, refresh;
    @FXML private VBox administration;
    @FXML private Label feedback;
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
        password.setOnAction(e -> new CredentialsDialog(shell, password, null).show());
        manage.setOnAction(e -> shell.showAccounts());
        option.getItems().setAll("Department", "Position");
        option.getSelectionModel().selectFirst();
        refresh.setOnAction(e -> shell.refresh());
        examples.setOnAction(e -> {
            if (shell.confirm("Add eight fictional employees?", "These files will stay in the pilot database. The first ID will be 0023.", "Load examples"))
                shell.work(shell.session()::loadExamples, data -> {
                    shell.replace(data);
                    shell.showToday();
                }, shell::failure);
        });
        addOption.setOnAction(e -> {
            boolean department = option.getSelectionModel().getSelectedIndex() == 0;
            String name = optionName.getText();
            shell.work(() -> shell.session().addOption(department, name), data -> {
                shell.replace(data);
                optionName.clear();
                FormFeedback.show(feedback, "Added " + name.strip() + ".", null);
            }, message -> FormFeedback.show(feedback, message, optionName));
        });
        clear();
    }

    void clear() {
        visible(administration, false);
        audit.getItems().clear();
        optionName.clear();
        FormFeedback.reset(feedback);
    }

    void configure() {
        FormFeedback.reset(feedback);
        visible(administration, shell.admin());
        visible(examples, shell.admin() && shell.data().people().isEmpty() && "0001".equals(shell.data().nextCode()));
        audit.getItems().setAll(shell.data().audit());
    }

    void compact(boolean dense) { compact.setSelected(dense); }
    void select(ShellController.Theme theme) {
        light.setSelected(theme == ShellController.Theme.LIGHT);
        dark.setSelected(theme == ShellController.Theme.DARK);
        system.setSelected(theme == ShellController.Theme.SYSTEM);
    }
}
