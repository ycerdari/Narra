package io.github.ycerdari.narra.shell;

import javafx.fxml.FXML;
import javafx.geometry.Rectangle2D;
import javafx.scene.control.*;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;

public final class WelcomeController {
    @FXML private ImageView brand, waterfront;
    @FXML private Label heading, explanation;
    @FXML private Button enter, setup;
    @FXML private TextField username;
    @FXML private PasswordField password, token;
    private boolean creating;
    @FXML private StackPane illustration;

    void init(ShellController shell) {
        enter.setOnAction(e -> {
            String pass = password.getText();
            String secret = creating ? token.getText() : null;
            if (username.getText().isBlank()) { failed("Enter your username."); return; }
            if (pass.isBlank()) { failed("Enter your passphrase."); return; }
            if (creating && (pass.strip().length() < 15 || pass.length() > 256)) {
                failed("Use a passphrase of 15 to 256 characters.");
                return;
            }
            if (creating && secret.isBlank()) { failed("Enter your setup token."); return; }
            FormFeedback.reset(explanation);
            Visuals.visible(explanation, true);
            password.clear();
            token.clear();
            explanation.setText("Opening local workspace…");
            shell.signIn(username.getText(), pass, secret);
        });
        password.setOnAction(e -> enter.fire());
        token.setOnAction(e -> enter.fire());
        setup.setOnAction(e -> mode(!creating));
        mode(false);
        illustration.prefWidthProperty().bind(illustration.getParent().layoutBoundsProperty().map(b -> b.getWidth() * .52));
        illustration.widthProperty().addListener(o -> fit());
        illustration.heightProperty().addListener(o -> fit());
    }

    private void mode(boolean create) {
        creating = create;
        FormFeedback.reset(explanation);
        Visuals.visible(explanation, true);
        Visuals.visible(token, create);
        password.clear();
        token.clear();
        heading.setText(create ? "First administrator" : "Welcome to Narra");
        enter.setText(create ? "Create administrator" : "Sign in");
        setup.setText(create ? "Back to sign in" : "Set up first administrator");
        explanation.setText(create ? "Use the setup token and a new passphrase of at least 15 characters."
                : "Sign in to Luntian Studio on this laptop.");
    }

    void reset(String reason) {
        mode(false);
        username.clear();
        if (!reason.isEmpty()) explanation.setText(reason);
    }

    void failed(String message) {
        var key = message.toLowerCase(java.util.Locale.ROOT);
        FormFeedback.show(explanation, message, key.contains("username") ? username :
                creating && key.contains("token") ? token : password);
    }

    void theme(boolean dark) {
        Visuals.wordmark(brand, dark);
        Visuals.bay(waterfront, dark);
        waterfront.setClip(null);
        fit();
    }

    private void fit() {
        double width = illustration.getWidth(), height = illustration.getHeight();
        if (width <= 0 || height <= 0 || waterfront.getImage() == null) return;
        double w = Math.min(1530, 508 * width / height), h = w * height / width;
        boolean dark = waterfront.getViewport().getMinY() > 510;
        waterfront.setViewport(new Rectangle2D((1536 - w) * .63, (dark ? 515 : 0) + (508 - h) / 2, w, h));
        waterfront.setFitWidth(width);
        waterfront.setFitHeight(height);
    }
}
