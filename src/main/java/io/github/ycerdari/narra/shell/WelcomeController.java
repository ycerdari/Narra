package io.github.ycerdari.narra.shell;

import javafx.fxml.FXML;
import javafx.geometry.Rectangle2D;
import javafx.scene.control.*;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;

public final class WelcomeController {
    @FXML private ImageView brand, waterfront;
    @FXML private Label heading, explanation;
    @FXML private Button enter;
    @FXML private StackPane illustration;

    void init(ShellController shell) {
        enter.setOnAction(e -> shell.enter());
        illustration.prefWidthProperty().bind(illustration.getParent().layoutBoundsProperty().map(b -> b.getWidth() * .52));
        illustration.widthProperty().addListener(o -> fit());
        illustration.heightProperty().addListener(o -> fit());
    }

    void locked() {
        heading.setText("Workspace hidden");
        explanation.setText("Your demo is still open. Resume to return to the same screen.");
        enter.setText("Resume demo");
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
