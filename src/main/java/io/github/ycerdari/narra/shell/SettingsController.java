package io.github.ycerdari.narra.shell;

import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import java.util.List;

import static io.github.ycerdari.narra.shell.Visuals.visible;

public final class SettingsController {
    @FXML private ToggleButton light, dark, system;
    @FXML private CheckBox compact, reduce;
    @FXML private Button backup,verify,extract,timeRules, examples, lock, password, manage, addOption, refresh;
    @FXML private VBox administration, organization;
    @FXML private Label feedback;
    @FXML private ComboBox<String> option;
    @FXML private TextField optionName;
    @FXML private ListView<String> audit;
    private ShellController shell;

    void init(ShellController shell) {
        this.shell = shell;
        backup.setOnAction(e->archive(true,false));
        verify.setOnAction(e->archive(false,false));
        extract.setOnAction(e->archive(false,true));
        timeRules.setOnAction(e->shell.time("Policies"));
        int i = 0;
        for (var button : List.of(light, dark, system)) {
            var mode = ShellController.Theme.values()[i++];
            Region swatch = new Region();
            swatch.setPrefSize(118, 57);
            swatch.getStyleClass().addAll("swatch", "swatch-" + button.getId());
            button.setGraphic(swatch);
            button.setOnAction(e -> shell.chooseTheme(mode));
        }
        reduce.setSelected(!Visuals.motion);
        reduce.setOnAction(e->shell.reduceMotion(reduce.isSelected()));
        compact.setOnAction(e -> shell.setCompact(compact.isSelected()));
        lock.setOnAction(e -> shell.lock());
        password.setOnAction(e -> new CredentialsDialog(shell, password, null).show());
        manage.setOnAction(e -> shell.showAccounts());
        option.getItems().setAll("Department", "Position");
        option.getSelectionModel().selectFirst();
        refresh.setOnAction(e -> shell.refresh());
        examples.setOnAction(e -> {
            if (shell.confirm("Add eight fictional employees?", "These files will stay in the pilot database. The first ID will be 0023.", "Load examples"))
                shell.work(shell.session()::loadExamples, data -> {
                    shell.replace(data);
                    shell.showToday();
                }, shell::failure);
        });
        addOption.setOnAction(e -> {
            boolean department = option.getSelectionModel().getSelectedIndex() == 0;
            String name = optionName.getText();
            shell.work(() -> shell.session().addOption(department, name), data -> {
                shell.replace(data);
                optionName.clear();
                FormFeedback.show(feedback, "Added " + name.strip() + ".", null);
            }, message -> FormFeedback.show(feedback, message, optionName));
        });
        clear();
    }

    private void archive(boolean create,boolean extract){
        var picker=new javafx.stage.FileChooser();
        var window=backup.getScene().getWindow();
        picker.setInitialFileName("Narra-"+java.time.LocalDate.now()+".narra7");
        var file=create?picker.showSaveDialog(window):picker.showOpenDialog(window);
        if(file==null)return;
        picker.setInitialFileName("Narra-recovery.sql");
        var sql=extract?picker.showSaveDialog(window):null;
        if(extract&&sql==null)return;
        var pass=new PasswordField();
        var form=new VBox(8,new Label("Administrator password"),pass);
        var session=shell.session();
        class Check {
            final SaveDialog dialog=new SaveDialog(shell,backup,extract?"Create a sensitive plaintext SQL file?":create?"Encrypt pilot database":"Verify encrypted archive","Continue",form,this::submit);
            void submit(){
                var secret=pass.getText();pass.clear();dialog.busy();
                shell.work(()->{
                    session.backup(file.toPath(),sql==null?null:sql.toPath(),create,secret);
                    return create?"Encrypted archive created.":extract?"SQL saved. Restore only into an empty recovery database.":"Archive authenticated.";
                },msg->{dialog.finish();shell.success(msg);},msg->dialog.error(pass,msg));
            }
        }
        new Check().dialog.show();
    }
    void clear() {
        visible(administration, false);
        organization.getChildren().clear();
        audit.getItems().clear();
        optionName.clear();
        FormFeedback.reset(feedback);
    }

    void configure() {
        FormFeedback.reset(feedback);
        visible(administration, shell.admin());
        organization.getChildren().clear();
        if(shell.admin()) organization();
        visible(examples, shell.admin() && shell.data().people().isEmpty() && "0001".equals(shell.data().nextCode()));
        audit.getItems().setAll(shell.data().audit());
    }

    void compact(boolean dense) { compact.setSelected(dense); }
    void select(ShellController.Theme theme) {
        light.setSelected(theme == ShellController.Theme.LIGHT);
        dark.setSelected(theme == ShellController.Theme.DARK);
        system.setSelected(theme == ShellController.Theme.SYSTEM);
    }

    private void organization(){
        var data=shell.data();
        var units=new ListView<String>();
        var jobs=new ListView<String>();
        units.setAccessibleText("Departments");
        jobs.setAccessibleText("Positions");
        units.setPrefHeight(156);
        jobs.setPrefHeight(156);
        units.getItems().addAll(data.departments());
        var summary=new Label();
        var editUnit=Visuals.button("Edit department","outlined",()->edit(true,units.getSelectionModel().getSelectedItem()));
        var editJob=Visuals.button("Edit position","outlined",()->edit(false,jobs.getSelectionModel().getSelectedItem()));
        editUnit.disableProperty().bind(units.getSelectionModel().selectedItemProperty().isNull());
        editJob.disableProperty().bind(jobs.getSelectionModel().selectedItemProperty().isNull());
        units.getSelectionModel().selectedItemProperty().addListener((o,a,b)->{
            jobs.getItems().setAll(data.jobs().stream().filter(j->j.department().isBlank()||j.department().equals(b))
                .map(j->j.name()).toList());
            jobs.getSelectionModel().selectFirst();
        });
        jobs.getSelectionModel().selectedItemProperty().addListener((o,a,b)->{
            summary.setText("");
            data.jobs().stream().filter(j->j.name().equals(b)).findFirst().ifPresent(j->summary.setText(
                (j.department().isEmpty()?"All departments":j.department())+"   ·   "+(j.enabled()?"Active":"Inactive")+
                "   ·   "+data.people().stream().filter(p->p.role().equals(b)).count()+" assigned"));
        });
        units.getSelectionModel().selectFirst();
        var left=new VBox(5,units,editUnit);
        var right=new VBox(5,jobs,editJob);
        HBox.setHgrow(left,Priority.ALWAYS);
        HBox.setHgrow(right,Priority.ALWAYS);
        organization.getChildren().addAll(new HBox(12,left,right),summary);
    }

    private void edit(boolean department,String old){
        var name=new TextField(old);
        var unit=new ComboBox<String>();
        unit.getItems().setAll(shell.data().departments());
        unit.getItems().addFirst("All departments");
        var active=new CheckBox("Active");
        var box=new VBox(5,new Label("Name"),name);
        if(!department){
            var job=shell.data().jobs().stream().filter(j->j.name().equals(old)).findFirst().orElseThrow();
            active.setSelected(job.enabled());
            unit.setValue(job.department().isBlank()?"All departments":job.department());
            box.getChildren().addAll(new Label("Department"),unit,active);
        }
        class Editor {
            final SaveDialog dialog=new SaveDialog(shell,addOption,"Edit "+old,"Save changes",box,this::save);
            void save(){
                String value=name.getText(),group=unit.getSelectionModel().getSelectedIndex()>0?unit.getValue():"";
                boolean enabled=active.isSelected();
                var session=shell.session();
                dialog.busy();
                shell.work(()->session.organize(department,old,value,group,enabled),w->{
                    dialog.finish();
                    shell.replace(w);
                    shell.success("Organization updated.");
                },msg->dialog.error(name,msg));
            }
        }
        new Editor().dialog.show();
    }
}
