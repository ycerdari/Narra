package io.github.ycerdari.narra.shell;

import io.github.ycerdari.narra.NarraApplication;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.stage.Stage;
import javafx.stage.Window;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

/** Run with -Dnarra.uiTests=true on a desktop. The test opens and closes its own window. */
@EnabledIfSystemProperty(named = "narra.uiTests", matches = "true")
class ShellSmokeTest {
    private Scene scene;

    @Test void demoWorkflow() throws Exception {
        Platform.startup(() -> {});
        var run = new FutureTask<Void>(() -> {
            var stage = new Stage();
            try {
                new NarraApplication().start(stage);
                scene = stage.getScene();
                click("#enter");
                assertTrue(node("#today").isVisible());
                assertEquals(3, ((ListView<?>) node("#today #rows")).getItems().size());
                click("#openRecord");
                assertEquals("Mara Santos", ((Label) node("#people #name")).getText());
                click("#edit");
                click("#save");
                assertTrue(node("#error").isVisible());

                type("#contactName", "Test Relative");
                click("#header #lock");
                assertTrue(node("#welcome").isVisible());
                assertFalse(node("#people").isVisible());
                click("#enter");
                answerDialog(ButtonType.CANCEL);
                click("#todayNav");
                assertTrue(node("#editor").isVisible());
                type("#phone", "0917 000 0023");
                click("#save");
                assertEquals(2, ((ListView<?>) node("#today #rows")).getItems().size());
                click("#viewHistory");
                assertTrue(node("#history").getStyleClass().contains("chosen"));
                click("#privateTab");
                assertTrue(node("#privateTab").getStyleClass().contains("chosen"));

                click("#people #create");
                type("#fullName", "Demo Person");
                click("#save");
                assertTrue(((Label) node("#people #code")).getText().contains("0031"));
                click("#reportsNav");
                type("#reports #find", "0031");
                assertEquals(1, ((TableView<?>) node("#table")).getItems().size());
                type("#reports #find", "no such employee");
                assertTrue(node("#export").isDisabled());

                click("#settingsNav");
                ToggleButton original = (ToggleButton) node(".choice:selected");
                try {
                    click("#dark");
                    assertTrue(scene.getRoot().getStylesheets().stream().anyMatch(s -> s.endsWith("/dark.css")));
                    click("#light");
                    assertTrue(scene.getRoot().getStylesheets().stream().anyMatch(s -> s.endsWith("/light.css")));
                } finally {
                    original.fire();
                }
                return null;
            } finally {
                stage.hide();
            }
        });
        Platform.runLater(run);
        try {
            run.get(40, TimeUnit.SECONDS);
        } finally {
            Platform.exit();
        }
    }

    private Node node(String selector) {
        Node node = scene.lookup(selector);
        assertNotNull(node, selector);
        return node;
    }

    private void click(String selector) {
        var button = (ButtonBase) node(selector);
        assertFalse(button.isDisabled(), selector);
        for (Node n = button; n != null; n = n.getParent()) assertTrue(n.isVisible(), selector);
        button.fire();
        scene.getRoot().applyCss();
        scene.getRoot().layout();
    }

    private void type(String selector, String value) {
        ((TextField) node(selector)).setText(value);
    }

    private void answerDialog(ButtonType type) {
        Platform.runLater(() -> {
            var pane = (DialogPane) Window.getWindows().stream()
                    .map(w -> w.getScene().getRoot()).filter(DialogPane.class::isInstance).findFirst().orElseThrow();
            ((Button) pane.lookupButton(type)).fire();
        });
    }
}
