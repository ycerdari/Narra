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

    public void exercise(Pilot pilot, String pass, String token, Runnable seedAccounts) throws Exception {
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
            var done=new CountDownLatch(1);
            fx(()->{
                for(boolean dark:new boolean[]{false,true}){
                    var image=Visuals.icon(dark);
                    var px=image.getPixelReader();
                    assertEquals(0,px.getArgb(6,6)>>>24);
                    assertEquals(0,px.getArgb(110,35)>>>24);
                    assertEquals(255,px.getArgb(132,80)>>>24);
                    var art=Opening.artwork(dark);
                    ((javafx.scene.shape.Rectangle)art.lookup("#launchFill")).setWidth(142);
                    var main=scene;
                    scene=new Scene(art,695,380);
                    try{saveFrame(dark?"opening-dark":"opening");}finally{scene=main;}
                }
                Opening.play(done::countDown);
                return null;
            });
            assertTrue(done.await(8,TimeUnit.SECONDS),"Opening transition did not finish");
            type("#welcome #password","synthetic sample");
            click("#eye");
            assertTrue(fx(()->node("#revealed").isVisible()));
            assertEquals("synthetic sample",fx(()->((TextField)node("#revealed")).getText()));
            click("#eye");
            assertFalse(fx(()->node("#revealed").isVisible()));
            type("#welcome #password","");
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
            click("#reduce");
            assertFalse(fx(()->Visuals.motion));
            click("#reduce");
            assertTrue(fx(()->Visuals.motion));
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
            click("#timeNav");
            for(var tab:java.util.List.of("Daily","Calendar","Leave","Review","Approvals","Periods","Reports","Analytics","Payroll","Policies","Admin")){
                click("#time"+tab);
                pair("time-"+tab);
            }
            click("#schedulesNav");
            pair("time-Roster");
            click("#timeShifts");
            pair("time-Shifts");
            click("#todayNav");
            click("#openRecord");
            assertEquals("Mara Santos", fx(() -> ((Label)node("#people #name")).getText()));
            pair("people");
            for(String tab: java.util.List.of("contacts","career","documents","privateTab","history","record")){
                click("#people #"+tab);
                pair("expanded-"+tab);
            }
            // PAYCHECK
            if(System.getenv("NARRA_FILE_KEY")!=null){
                click("#people #privateTab");
                fx(()->{
                    var request=node("#people #content").lookupAll(".button").stream().map(Button.class::cast)
                        .filter(btn->btn.getText().equals("Request access")).findFirst().orElseThrow();
                    request.fire();
                    ((PasswordField)dialog().lookup(".password-field")).setText(pass);
                    ((Button)dialog().lookup("#submitForm")).fire();
                    return null;
                });
                ready();
                fx(()->{
                    var pane=dialog();
                    assertTrue(pane.getHeaderText().contains("Pay"));
                    ((Button)pane.lookupButton(ButtonType.CANCEL)).fire();
                    return null;
                });
                click("#people #record");
            }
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
            click("#settings #password");
            credentials(pass, false);
            seedAccounts.run();
            click("#accountsNav");
            click("#addAccount");
            credentials(pass, true);
            assertTrue(fx(() -> ((Label)node("#selectedName")).getText().equals("reader")));
            assertTrue(fx(() -> ((Label)node("#notice")).getText().contains("created")));
            if (Boolean.getBoolean("narra.largeDirectory"))
                assertEquals(1000, fx(() -> ((ListView<?>)node("#accountList")).getItems().size()));
            pair("accounts");
            toggleAccess(false);
            toggleAccess(true);
            type("#accountSearch", "REAd");
            assertEquals(1, fx(() -> ((ListView<?>)node("#accountList")).getItems().size()));
            fx(() -> {
                ((ComboBox<?>)node("#statusFilter")).getSelectionModel().select(2);
                assertTrue(((ListView<?>)node("#accountList")).getItems().isEmpty());
                assertFalse(node("#accountDetail").isVisible());
                return null;
            });
            click("#header #lock");
            assertTrue(fx(() -> node("#welcome").isVisible()));
            assertFalse(fx(() -> node("#people").isVisible()));
            login("reader", pass);
            assertTrue(fx(() -> node("#people").isVisible()));
            assertFalse(fx(() -> node("#people #create").isVisible()));
            assertFalse(fx(() -> node("#accountsNav").isVisible()));
            assertTrue(fx(() -> ((ListView<?>)node("#accountList")).getItems().isEmpty()));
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

    private void toggleAccess(boolean expected) throws Exception {
        click("#accounts #enabled");
        fx(() -> {
            Platform.runLater(() -> {
                var pane = dialog();
                ((Button)pane.lookupButton(pane.getButtonTypes().getFirst())).fire();
            });
            ((Button)node("#updateAccount")).fire();
            return null;
        });
        ready();
        assertEquals(expected, fx(() -> ((CheckBox)node("#accounts #enabled")).isSelected()));
        assertTrue(fx(() -> ((Label)node("#notice")).getText().contains("Updated access")));
    }

    private DialogPane dialog() {
        return Window.getWindows().stream().map(w -> w.getScene().getRoot())
                .filter(DialogPane.class::isInstance).map(DialogPane.class::cast).findFirst().orElseThrow();
    }

    private void credentials(String pass, boolean create) throws Exception {
        fx(() -> {
            var pane = dialog();
            ((TextField)pane.lookup(create ? "#localName" : "#oldPass")).setText(create ? "owner" : pass);
            ((TextField)pane.lookup("#newPass")).setText(create ? pass : pass + "test");
            var repeat = (TextField)pane.lookup("#confirmPass");
            repeat.setText("different");
            var submit = (Button)pane.lookup("#submitForm");
            submit.fire();
            assertSame(pane, dialog());
            assertTrue(((Label)pane.lookup("#dialogFeedback")).getText().contains("do not match"));
            assertTrue(repeat.getText().isEmpty());
            if (create) {
                assertEquals("owner", ((TextField)pane.lookup("#localName")).getText());
                repeat.setText(pass);
                submit.fire();
            } else ((Button)pane.lookupButton(ButtonType.CANCEL)).fire();
            return null;
        });
        ready();
        if (!create) return;
        fx(() -> {
            var pane = dialog();
            assertTrue(((Label)pane.lookup("#dialogFeedback")).getText().contains("already taken"));
            ((TextField)pane.lookup("#localName")).setText("reader");
            ((Button)pane.lookup("#submitForm")).fire();
            return null;
        });
        ready();
        assertFalse(fx(() -> Window.getWindows().stream().anyMatch(w -> w.getScene().getRoot() instanceof DialogPane)));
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
        Thread.sleep(210);
        fx(() -> { saveFrame(name); return null; });
    }

    private void saveFrame(String name) throws Exception {
        String dir=System.getProperty("narra.previewDir");
        if(dir==null)return;
            var image = scene.snapshot(null);
            int w = (int)image.getWidth(), h = (int)image.getHeight();
            int[] pixels = new int[w*h];
            image.getPixelReader().getPixels(0,0,w,h, PixelFormat.getIntArgbInstance(),pixels,0,w);
            var out = new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
            out.setRGB(0,0,w,h,pixels,0,w);
            ImageIO.write(out, "png", Files.createDirectories(Path.of(dir)).resolve(name+".png").toFile());
    }
}
