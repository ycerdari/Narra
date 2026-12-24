package io.github.ycerdari.narra.shell;

import javafx.animation.*;
import javafx.application.Platform;
import javafx.application.ColorScheme;
import javafx.scene.*;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.stage.*;
import javafx.util.Duration;
import java.util.prefs.Preferences;

/** The supplied landscape has a printed meter. Cover it with a live launch transition. */
public final class Opening {
    private Opening(){}
    static Pane artwork(boolean dark){
        var track=new Rectangle(dark?231:227,234,244,16);
        track.setArcWidth(16);track.setArcHeight(16);
        track.setFill(Color.web(dark?"#0B3528":"#FCF6E5"));
        track.setStroke(Color.web(dark?"#ACF2BD":"#006442"));
        var fill=new Rectangle(track.getX()+1,235,0,14);
        fill.setFill(track.getStroke());fill.setArcHeight(14);fill.setArcWidth(14);fill.setId("launchFill");
        var pane=new Pane(Visuals.splash(dark),track,fill);
        pane.setPrefSize(695,380);
        return pane;
    }
    public static void play(Runnable ready){
        var prefs=Preferences.userNodeForPackage(ShellController.class).node("display");
        if(prefs.getBoolean("reduceMotion",false)){ready.run();return;}
        String mode=prefs.get("mode","SYSTEM");
        boolean dark=mode.equals("DARK")||mode.equals("SYSTEM")&&Platform.getPreferences().getColorScheme()==ColorScheme.DARK;
        var splash=new Stage(StageStyle.UNDECORATED);
        var pane=artwork(dark);
        splash.setScene(new Scene(pane));
        splash.getIcons().add(Visuals.icon(dark));
        splash.setTitle("Narra");
        var fill=(Rectangle)pane.lookup("#launchFill");
        var animation=new Timeline(new KeyFrame(Duration.millis(830),new KeyValue(fill.widthProperty(),242,Interpolator.EASE_BOTH)));
        animation.setOnFinished(e->{try{ready.run();}finally{splash.hide();}});
        splash.setOnHidden(e->animation.stop());
        splash.show();
        splash.centerOnScreen();
        animation.play();
    }
}
