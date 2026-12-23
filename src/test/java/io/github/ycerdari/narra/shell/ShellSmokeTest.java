package io.github.ycerdari.narra.shell;

import io.github.ycerdari.narra.NarraApplication;
import io.github.ycerdari.narra.pilot.Pilot;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.image.PixelFormat;
import javafx.scene.layout.BorderPane;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import javafx.stage.Window;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

/** Invoked only against the synthetic database in PilotTest, never against narra_dev. */
public final class ShellSmokeTest {
    private Scene scene;
    private Stage stage;
    private volatile Throwable fxError;

    private <T> T fx(Callable<T> operation) throws Exception {
        var task = new FutureTask<>(operation);
        Platform.runLater(task);
        return task.get(25, TimeUnit.SECONDS);
    }

    private void ready() throws Exception {
        for (int i=0; i<300; i++) {
            if (fxError != null) throw new AssertionError(fxError);
            if (fx(() -> !scene.getRoot().isDisabled())) return;
            Thread.sleep(40);
        }
        fail("The window did not finish the operation");
    }

    public void exercise(Pilot pilot, String pass, String token) throws Exception {
        Platform.startup(() -> {});
        try {
            fx(() -> {
                Thread.currentThread().setUncaughtExceptionHandler((t,e) -> fxError=e);
                stage = new Stage();
                new NarraApplication().start(stage, () -> pilot);
                scene = stage.getScene();
                if (!Boolean.getBoolean("javafx.enablePreview")) {
                    assertEquals(StageStyle.DECORATED, stage.getStyle());
                    assertSame(node("#header"), ((BorderPane)scene.getRoot()).getTop());
                }
                return null;
            });
            snap("welcome");
            click("#appearance");
            snap("welcome-dark");
            click("#appearance");
            click("#setup");
            pair("bootstrap");
            type("#username", "owner");
            type("#welcome #password", pass);
            type("#token", token);
            click("#enter");
            assertTrue(fx(() -> node("#settings").isVisible()), fx(() -> ((Label)node("#explanation")).getText()));
            snap("empty-settings");
            fx(() -> {
                Platform.runLater(() -> {
                    var dialog = (DialogPane)Window.getWindows().stream().map(w -> w.getScene().getRoot())
                            .filter(DialogPane.class::isInstance).findFirst().orElseThrow();
                    ((Button)dialog.lookupButton(dialog.getButtonTypes().getFirst())).fire();
                });
                ((Button)node("#examples")).fire();
                return null;
            });
            ready();
            assertTrue(fx(() -> node("#today").isVisible()), fx(() -> ((Label)node("#explanation")).getText()));
            assertEquals(3, fx(() -> ((ListView<?>)node("#today #rows")).getItems().size()));
            pair("today");
            click("#openRecord");
            assertEquals("Mara Santos", fx(() -> ((Label)node("#people #name")).getText()));
            pair("people");
            click("#edit");
            click("#save");
            assertTrue(fx(() -> node("#error").isVisible()));
            click("#cancel");
            click("#edit");
            type("#contactName", "Ana Santos");
            fx(() -> {
                Platform.runLater(() -> {
                    var dialog = (DialogPane)Window.getWindows().stream().map(w -> w.getScene().getRoot())
                            .filter(DialogPane.class::isInstance).findFirst().orElseThrow();
                    ((Button)dialog.lookupButton(ButtonType.CANCEL)).fire();
                });
                ((Button) node("#todayNav")).fire();
                return null;
            });
            assertTrue(fx(() -> node("#editor").isVisible()));
            type("#relationship", "Sister");
            type("#phone", "0917 000 0023");
            pair("edit");
            click("#save");
            assertEquals(2, fx(() -> ((ListView<?>)node("#today #rows")).getItems().size()));
            pair("complete");
            click("#viewHistory");
            pair("history");
            click("#people #create");
            pair("new");
            click("#cancel");
            click("#reportsNav");
            pair("reports");
            type("#reports #find", "0023");
            assertEquals(1, fx(() -> ((TableView<?>)node("#table")).getItems().size()));
            type("#reports #find", "no such employee");
            assertTrue(fx(() -> node("#export").isDisabled()));
            click("#settingsNav");
            pair("settings");
            fx(() -> { ((ScrollPane)node("#settings")).setVvalue(1); return null; });
            pair("access");
            click("#header #lock");
            assertTrue(fx(() -> node("#welcome").isVisible()));
            assertFalse(fx(() -> node("#people").isVisible()));
            try (var admin = pilot.signIn("owner", pass)) {
                admin.createAccount("reader", pass, io.github.ycerdari.narra.domain.Workspace.Role.REVIEWER);
            }
            login("reader", pass);
            assertTrue(fx(() -> node("#people").isVisible()));
            assertFalse(fx(() -> node("#people #create").isVisible()));
            click("#reportsNav");
            assertTrue(fx(() -> node("#pdf").isDisabled()));
            snap("reviewer");
            click("#header #lock");
            assertNull(fx(() -> fxError));
        } finally {
            fx(() -> { if (stage != null) stage.hide(); return null; });
            Platform.exit();
        }
    }

    private void login(String user, String password) throws Exception {
        type("#username", user);
        type("#welcome #password", password);
        click("#enter");
    }

    private void pair(String name) throws Exception {
        snap(name);
        click("#appearance");
        snap(name+"-dark");
        click("#appearance");
    }

    private Node node(String selector) {
        Node node = scene.lookup(selector);
        assertNotNull(node, selector);
        return node;
    }

    private void click(String selector) throws Exception {
        fx(() -> {
            var button = (ButtonBase) node(selector);
            assertFalse(button.isDisabled(), selector);
            for (Node n = button; n != null; n = n.getParent()) assertTrue(n.isVisible(), selector);
            button.fire();
            return null;
        });
        ready();
    }

    private void type(String selector, String value) throws Exception {
        fx(() -> { ((TextField)node(selector)).setText(value); return null; });
    }

    private void snap(String name) throws Exception {
        String dir = System.getProperty("narra.previewDir");
        if (dir == null) return;
        // Let virtualized rows and newly shown panes complete their first layout.
        fx(() -> { scene.getRoot().applyCss(); scene.getRoot().layout(); return null; });
        Thread.sleep(100);
        fx(() -> {
            var image = scene.snapshot(null);
            int w = (int)image.getWidth(), h = (int)image.getHeight();
            int[] pixels = new int[w*h];
            image.getPixelReader().getPixels(0,0,w,h, PixelFormat.getIntArgbInstance(),pixels,0,w);
            var out = new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
            out.setRGB(0,0,w,h,pixels,0,w);
            ImageIO.write(out, "png", Files.createDirectories(Path.of(dir)).resolve(name+".png").toFile());
            return null;
        });
    }
}
