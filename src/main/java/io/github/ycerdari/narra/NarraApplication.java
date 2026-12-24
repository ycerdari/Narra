package io.github.ycerdari.narra;

import io.github.ycerdari.narra.shell.ShellController;
import javafx.application.Application;
import io.github.ycerdari.narra.pilot.Pilot;
import java.util.function.Supplier;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Rectangle2D;
import javafx.scene.Scene;
import javafx.stage.Screen;
import javafx.stage.Stage;

public final class NarraApplication extends Application {
    @Override
    public void start(Stage stage) throws Exception {
        io.github.ycerdari.narra.shell.Opening.play(()->{
            try{start(stage,Pilot::local);}
            catch(Exception error){
                error.printStackTrace();
                new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.ERROR,
                    "Narra could not open. Check the installation and local configuration.").showAndWait();
                javafx.application.Platform.exit();
            }
        });
    }

    public void start(Stage stage, Supplier<Pilot> connection) throws Exception {
        Rectangle2D bounds = Screen.getPrimary().getVisualBounds();
        var loader = new FXMLLoader(NarraApplication.class.getResource("shell/main-view.fxml"));
        var scene = new Scene(loader.load(), Math.min(1280, bounds.getWidth() - 32),
                Math.min(800, bounds.getHeight() - 64));
        stage.setScene(scene);
        stage.setMinWidth(Math.min(820, bounds.getWidth()));
        stage.setMinHeight(Math.min(510, bounds.getHeight()));
        stage.setTitle("Narra  ·  Luntian Studio  ·  Laptop pilot");
        ShellController shell = loader.getController();
        shell.start(stage, connection);
        stage.show();
        stage.centerOnScreen();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
