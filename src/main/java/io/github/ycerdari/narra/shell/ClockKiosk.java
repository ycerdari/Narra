package io.github.ycerdari.narra.shell;

import javafx.animation.*;
import javafx.util.Duration;
import javafx.scene.*;
import javafx.scene.control.*;
import javafx.scene.image.ImageView;
import javafx.scene.layout.*;
import javafx.stage.*;
import javafx.geometry.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.CompletableFuture;
import javafx.application.Platform;
import static io.github.ycerdari.narra.shell.Visuals.*;
import static io.github.ycerdari.narra.domain.Attendance.MANILA;

final class ClockKiosk {
    private final Stage stage=new Stage(StageStyle.UNDECORATED);
    private final ShellController shell;
    private final Runnable closed;
    private final TextField employee=new TextField();
    private final PasswordField secret=new PasswordField();
    private final Label status=label("Enter your employee ID and PIN.","section");
    private final VBox form=new VBox(14);
    private final Timeline clock=new Timeline();
    private final PauseTransition reset=new PauseTransition(Duration.seconds(6));
    private boolean exiting;

    ClockKiosk(ShellController shell,Button owner,Runnable closed){
        this.shell=shell;this.closed=closed;
        stage.initOwner(owner.getScene().getWindow());
        stage.initModality(Modality.APPLICATION_MODAL);
        stage.setOnCloseRequest(e->e.consume());
        var bay=new ImageView();bay(bay,shell.isDark());
        bay.fitHeightProperty().bind(bay.fitWidthProperty().multiply(508.0/1536));
        bay.setPreserveRatio(true);
        var time=label("","title");time.setStyle("-fx-font-size:54;");
        var date=label("","section");
        Runnable update=()->{
            var now=ZonedDateTime.now(MANILA);
            time.setText(now.format(DateTimeFormatter.ofPattern("hh:mm:ss a",java.util.Locale.ENGLISH)));
            date.setText(now.format(DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy",java.util.Locale.ENGLISH)));
        };
        clock.getKeyFrames().add(new KeyFrame(Duration.seconds(1),e->update.run()));
        clock.setCycleCount(Animation.INDEFINITE);update.run();
        var left=new VBox(20,bay,time,date);left.setAlignment(Pos.CENTER);
        bay.fitWidthProperty().bind(left.widthProperty().multiply(.88));
        left.setMinWidth(0);left.setPrefWidth(480);HBox.setHgrow(left,Priority.ALWAYS);
        form.setPrefWidth(365);form.setAlignment(Pos.CENTER_LEFT);
        var center=new HBox(30,left,form);center.setPadding(new Insets(32));
        var logo=new ImageView();wordmark(logo,shell.isDark());logo.setFitWidth(148);logo.setPreserveRatio(true);
        var root=new BorderPane(center);root.getStyleClass().add("surface");
        var header=new HBox(20,logo,label("Luntian Studio","strong"));header.setAlignment(Pos.CENTER_LEFT);header.setPadding(new Insets(16));
        root.setTop(header);
        root.getStylesheets().setAll(owner.getScene().getRoot().getStylesheets());
        stage.setScene(new Scene(root,940,620));
        stage.setFullScreenExitKeyCombination(javafx.scene.input.KeyCombination.NO_MATCH);
        stage.setFullScreenExitHint("");
        reset.setOnFinished(e->start());
        stage.setOnHidden(e->{shell.kiosk=false;clock.stop();reset.stop();secret.clear();});
    }
    void open(){start();clock.play();stage.setFullScreen(true);stage.show();shell.kiosk=true;}
    private void start(){
        reset.stop();exiting=false;employee.clear();secret.clear();status.setText("Enter your employee ID and PIN.");
        employee.setPromptText("Employee ID");secret.setPromptText("Private PIN");
        var pad=new GridPane();pad.setHgap(8);pad.setVgap(8);
        for(int i=0;i<4;i++){
            int index=i;var b=button(new String[]{"Clock in","Start break","End break","Clock out"}[i],"primary",()->submit(index));
            b.setPrefSize(155,58);pad.add(b,i%2,i/2);
        }
        form.getChildren().setAll(status,employee,secret,pad,button("Exit kiosk","outlined",()->{
            exiting=true;employee.clear();secret.clear();status.setText("Administrator authorization");
            secret.setPromptText("Administrator passphrase");
            form.getChildren().setAll(status,secret,button("Exit kiosk","primary",()->submit(-1)),button("Cancel","outlined",this::start));
        }));
        employee.requestFocus();
    }
    private void submit(int index){
        reset.stop();
        var id=employee.getText().strip();var password=secret.getText();secret.clear();
        var session=shell.session();form.setDisable(true);
        CompletableFuture.supplyAsync(()->{
            if(index<0){session.exitClock(password);return "";}
            return session.punch(id,password,index);
        }).whenComplete((text,error)->Platform.runLater(()->{
            form.setDisable(false);
            if(error!=null){
                var cause=error.getCause();
                if(cause instanceof io.github.ycerdari.narra.pilot.Pilot.Expired){stage.hide();shell.lock();return;}
                status.setText(cause instanceof IllegalArgumentException||cause instanceof SecurityException?cause.getMessage():"Clock unavailable. Contact HR.");
                reset.playFromStart();return;
            }
            if(exiting){stage.hide();closed.run();return;}
            var p=shell.data().get(id);
            status.setText(text);
            form.getChildren().setAll(portrait(p,112,false),label(p.name()+" • "+id,"h2"),status,
                label("Clears automatically in 6 seconds.","muted"),button("Done","primary",this::start));
            reset.playFromStart();
        }));
    }
}
