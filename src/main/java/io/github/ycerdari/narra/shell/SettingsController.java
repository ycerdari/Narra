package io.github.ycerdari.narra.shell;

import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.Region;
import java.util.List;

public final class SettingsController {
    @FXML private ToggleButton light, dark, system;
    @FXML private CheckBox compact;
    @FXML private Button reset, lock;

    void init(ShellController shell) {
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
        reset.setOnAction(e -> shell.reset());
    }

    void compact(boolean dense) { compact.setSelected(dense); }
    void select(ShellController.Theme theme) {
        light.setSelected(theme == ShellController.Theme.LIGHT);
        dark.setSelected(theme == ShellController.Theme.DARK);
        system.setSelected(theme == ShellController.Theme.SYSTEM);
    }
}
