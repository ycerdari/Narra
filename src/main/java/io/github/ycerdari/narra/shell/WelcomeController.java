package io.github.ycerdari.narra.shell;

import javafx.fxml.FXML;
import javafx.geometry.Rectangle2D;
import javafx.scene.control.*;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;

public final class WelcomeController {
    @FXML private ImageView waterfront;
    @FXML private ComboBox<String> companyChoice;
    @FXML private TextField revealed;
    @FXML private ToggleButton eye;
    @FXML private Label access;
    private static final javafx.scene.image.Image[] SHORES={shore(59),shore(760)};
    private static javafx.scene.image.Image shore(int row){
        return new javafx.scene.image.Image(WelcomeController.class.getResource("/io/github/ycerdari/narra/assets/shore-"+row+".jpg").toExternalForm());
    }
    @FXML private Label heading, explanation;
    @FXML private Button enter, setup;
    @FXML private TextField username;
    @FXML private PasswordField password, token;
    private boolean creating;
    @FXML private StackPane illustration;

    void init(ShellController shell) {
        companyChoice.getItems().add("Luntian Studio");
        companyChoice.getSelectionModel().selectFirst();
        Visuals.icon(eye,"eye");
        Visuals.icon(access,"shield");
        revealed.textProperty().bindBidirectional(password.textProperty());
        eye.selectedProperty().addListener((o,old,on)->{
            Visuals.visible(password,!on);
            Visuals.visible(revealed,on);
            eye.setAccessibleText(on?"Hide password":"Show password");
            var field=on?revealed:password;
            field.requestFocus();field.end();
        });
        revealed.setOnAction(e->enter.fire());
        enter.setOnAction(e -> {
            String pass = password.getText();
            eye.setSelected(false);
            String secret = creating ? token.getText() : null;
            if (username.getText().isBlank()) { failed("Enter your username."); return; }
            if (pass.isBlank()) { failed("Enter your password."); return; }
            if (creating && (pass.strip().length() < 15 || pass.length() > 256)) {
                failed("Use a password of 15 to 256 characters.");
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
        eye.setSelected(false);
        FormFeedback.reset(explanation);
        Visuals.visible(explanation, true);
        Visuals.visible(token, create);
        password.clear();
        token.clear();
        heading.setText(create ? "First administrator" : "Sign in");
        enter.setText(create ? "Create administrator" : "Sign in");
        setup.setText(create ? "Back to sign in" : "Set up first administrator");
        explanation.setText(create ? "Use the setup token and a new password of at least 15 characters."
                : "");
        Visuals.visible(explanation,create);
    }

    void reset(String reason) {
        mode(false);
        username.clear();
        if (!reason.isEmpty()) {Visuals.visible(explanation,true);explanation.setText(reason);}
    }

    void failed(String message) {
        Visuals.visible(explanation,true);
        var key = message.toLowerCase(java.util.Locale.ROOT);
        FormFeedback.show(explanation, message, key.contains("username") ? username :
                creating && key.contains("token") ? token : password);
    }

    void theme(boolean dark) {
        waterfront.setImage(SHORES[dark?1:0]);
        waterfront.setClip(null);
        fit();
    }

    private void fit() {
        double width = illustration.getWidth(), height = illustration.getHeight();
        if (width <= 0 || height <= 0 || waterfront.getImage() == null) return;
        double w = Math.min(578,640*width/height), h=w*height/width;
        waterfront.setViewport(new Rectangle2D((578-w)*.55,(640-h)*.48,w,h));
        waterfront.setFitWidth(width);
        waterfront.setFitHeight(height);
    }
}
