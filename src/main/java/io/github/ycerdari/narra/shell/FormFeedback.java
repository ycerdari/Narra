package io.github.ycerdari.narra.shell;

import javafx.application.Platform;
import javafx.scene.control.Control;
import javafx.scene.control.Label;

public final class FormFeedback {
    private FormFeedback() {}

    public static void reset(Label message) {
        if (message.getProperties().remove("invalid") instanceof Control field)
            field.getStyleClass().remove("invalid");
        message.getStyleClass().removeAll("error", "accent");
        message.setText("");
        Visuals.visible(message, false);
    }

    public static void show(Label message, String text, Control field) {
        reset(message);
        message.setText(text);
        message.getStyleClass().add(field == null ? "accent" : "error");
        Visuals.visible(message, true);
        if (field != null) {
            field.getStyleClass().add("invalid");
            message.getProperties().put("invalid", field);
            Platform.runLater(field::requestFocus);
        }
    }
}
