package io.github.ycerdari.narra.shell;

import javafx.event.ActionEvent;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;

/** The dialog stays open until the database confirms the write. */
public final class SaveDialog {
    private final Dialog<ButtonType> dialog = new Dialog<>();
    private final ButtonType submit;
    private final Label feedback = new Label();
    private boolean saving;

    public SaveDialog(ShellController shell, Control owner, String title, String action, VBox form, Runnable save) {
        dialog.initOwner(owner.getScene().getWindow());
        dialog.setTitle("Narra");
        dialog.setHeaderText(title);
        DialogPane pane = dialog.getDialogPane();
        pane.getStylesheets().setAll(owner.getScene().getRoot().getStylesheets());
        form.setPrefWidth(390);
        feedback.setId("dialogFeedback");
        feedback.setWrapText(true);
        feedback.setMinHeight(48);
        form.getChildren().add(feedback);
        if(form.getChildren().size()>11){
            var scroll=new ScrollPane(form);
            scroll.setFitToWidth(true);
            scroll.setPrefViewportHeight(395);
            scroll.setPrefViewportWidth(415);
            pane.setContent(scroll);
        } else pane.setContent(form);
        submit = new ButtonType(action, ButtonBar.ButtonData.OK_DONE);
        pane.getButtonTypes().addAll(submit, ButtonType.CANCEL);
        var button = (Button)pane.lookupButton(submit);
        button.setId("submitForm");
        button.getStyleClass().add("primary");
        button.addEventFilter(ActionEvent.ACTION, event -> {
            event.consume();
            if (!saving) save.run();
        });
        dialog.setOnCloseRequest(e -> { if (saving) e.consume(); });
        dialog.setOnHidden(e -> {
            shell.activeDialog(null);
            for (var node : form.getChildren()) if (node instanceof PasswordField field) field.clear();
        });
        dialog.setOnShown(e -> {shell.activeDialog(this);Visuals.reveal(form);});
    }

    private boolean forced;

    public void protect(ShellController shell,java.util.List<TextField> fields){
        var initial=fields.stream().map(TextField::getText).toList();
        dialog.setOnCloseRequest(event->{
            if(saving || (!forced && dialog.getResult()!=submit &&
                !initial.equals(fields.stream().map(TextField::getText).toList())&&!shell.allowDiscard())) event.consume();
        });
    }

    public void show() { dialog.show(); }

    public void error(Control field, String text) {
        saving = false;
        dialog.getDialogPane().setDisable(false);
        FormFeedback.show(feedback, text, field);
        if(dialog.getDialogPane().getContent() instanceof ScrollPane scroll) javafx.application.Platform.runLater(()->scroll.setVvalue(1));
        if (field instanceof TextField input) input.selectAll();
    }

    public void busy() {
        saving = true;
        FormFeedback.reset(feedback);
        feedback.setText("Saving…");
        Visuals.visible(feedback, true);
        dialog.getDialogPane().setDisable(true);
    }

    public void finish() {
        saving = false;
        dialog.setResult(submit);
    }

    void expire() {
        saving = false;
        forced=true;
        dialog.close();
    }
}
