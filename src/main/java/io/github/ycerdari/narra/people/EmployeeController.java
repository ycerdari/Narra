package io.github.ycerdari.narra.people;

import io.github.ycerdari.narra.domain.Employee;
import io.github.ycerdari.narra.domain.Workspace;
import io.github.ycerdari.narra.domain.Workspace.Issue;
import io.github.ycerdari.narra.shell.ShellController;
import io.github.ycerdari.narra.shell.SaveDialog;
import javafx.fxml.FXML;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.image.ImageView;
import javafx.scene.layout.*;

import java.util.*;
import io.github.ycerdari.narra.domain.Entry;
import io.github.ycerdari.narra.domain.Entry.Kind;
import java.time.LocalDate;
import javafx.stage.FileChooser;
import java.io.ByteArrayInputStream;
import javafx.scene.image.Image;

import static io.github.ycerdari.narra.shell.Visuals.*;

public final class EmployeeController {
    @FXML private SplitPane split;
    @FXML private HBox commands;
    @FXML private VBox directory, content;
    @FXML private StackPane details, picture;
    @FXML private ScrollPane file;
    @FXML private Parent editor;
    @FXML private EditController editorController;
    @FXML private Label crumb, name, position, code, count, empty;
    @FXML private Button collapse,contacts,career,documents,back, create, edit, report, reload, archive, sort, record, privateTab, history;
    @FXML private TextField find;
    @FXML private ComboBox<String> department, status;
    @FXML private ListView<Employee> rows;
    @FXML private ImageView skyline;

    private ShellController shell;
    private Employee person;
    private Issue task;
    private boolean collapsed;
    private boolean byName, updating, narrow, detailOnly;
    private double divider = .307;

    public void init(ShellController controller) {
        shell = controller;
        split.setDividerPositions(divider);
        editorController.init(controller, this);
        icon(create, "add");
        icon(edit, "edit");
        icon(report, "reports");
        icon(privateTab, "lock");
        icon(back, "back");
        report.setOnAction(e -> shell.showReports());
        department.getItems().add(Workspace.ALL);
        reload.setOnAction(e -> shell.refresh());
        department.setValue(Workspace.ALL);
        status.getItems().setAll("Active", "Inactive", "All");
        status.setValue("Active");
        rows.setCellFactory(list -> new ListCell<>() {
            @Override protected void updateItem(Employee p, boolean unused) {
                super.updateItem(p, unused);
                setGraphic(unused ? null : personRow(p, p.active() ? role(p) : "Inactive", p.code()));
                setAccessibleText(unused ? null : p.name() + " " + p.code());
            }
        });
        rows.setPlaceholder(label("No matching employees", "subtle"));
        rows.getSelectionModel().selectedItemProperty().addListener((o, prev, p) -> {
            if (!updating && p != null) select(p);
        });
        rows.setOnMouseClicked(e -> {
            if (person == null) return;
            detailOnly = true;
            layout();
            if (e.getClickCount() == 2 && person.active()) edit();
        });
        rows.setOnKeyPressed(e -> {
            if (e.getCode() == javafx.scene.input.KeyCode.ENTER && person != null) {
                detailOnly = true;
                layout();
            }
        });
        find.textProperty().addListener(o -> filter());
        department.valueProperty().addListener(o -> filter());
        status.valueProperty().addListener(o -> filter());
        split.widthProperty().addListener((o, prev, now) -> {
            if (now.doubleValue() <= 0) return;
            boolean compact = now.doubleValue() < 865;
            if (narrow != compact) {
                narrow = compact;
                if (!narrow) detailOnly = false;
                layout();
            }
        });
        details.widthProperty().addListener(o -> {
            skyline.setFitWidth(Math.min(300,details.getWidth()*.32));
            skyline.setFitHeight(skyline.getFitWidth()/3);
            visible(skyline, details.getWidth() > 550);
            if (person != null && record.getStyleClass().contains("chosen") && file.isVisible())
                arrangeFields();
        });
        visible(skyline, false);
    }
    public void theme(boolean dark) { bay(skyline, dark); }

    @FXML private void toggleList(){
        collapsed=!collapsed;
        layout();
    }

    private void layout() {
        visible(commands, !editor.isVisible());
        boolean showDetail = narrow && (detailOnly || editor.isVisible());
        visible(back, showDetail && !editor.isVisible());
        visible(create, !shell.reviewer());
        visible(edit, !shell.reviewer() && (!narrow || showDetail));
        visible(archive, shell.admin() && (!narrow || showDetail));
        visible(report, !narrow);
        visible(collapse,!narrow);
        collapse.setText(collapsed?"Show list":"Hide list");
        if (narrow || collapsed) {
            if (!split.getDividers().isEmpty()) divider = split.getDividerPositions()[0];
            split.getItems().setAll((showDetail || !narrow) ? details : directory);
        } else if (split.getItems().size() != 2) {
            split.getItems().setAll(directory, details);
            split.setDividerPositions(divider);
        }
    }

    @FXML private void listOnly() {
        detailOnly = false;
        shell.message("Select an employee to open their 201 file.");
        layout();
        rows.scrollTo(Math.max(0, rows.getSelectionModel().getSelectedIndex() - 1));
    }

    public void configure() {
        updating = true;
        var previous = department.getValue();
        department.getItems().setAll(Workspace.ALL);
        department.getItems().addAll(shell.data().departments());
        department.setValue(department.getItems().contains(previous) ? previous : Workspace.ALL);
        updating = false;
        visible(status, !shell.reviewer());
        visible(history, !shell.reviewer());
        for(var b:List.of(contacts,career,documents)) visible(b,!shell.reviewer());
        visible(privateTab, !shell.reviewer());
        record.setText(shell.reviewer() ? "Directory" : "201 File");
        layout();
    }

    public void refresh() {
        filter();
        layout();
    }

    @FXML private void sort() {
        byName = !byName;
        sort.setText(byName ? "Name" : "ID");
        filter();
    }

    public void reset() {
        byName = false;
        sort.setText("ID");
        person = null;
        find("");
    }

    private void filter() {
        if (updating) return;
        var matches = shell.data().people().stream()
                .filter(Workspace.search(find.getText(), department.getValue()))
                .filter(p -> "All".equals(status.getValue()) || p.active() == "Active".equals(status.getValue()))
                .sorted(Comparator.comparing(byName ? Employee::name : Employee::code, String.CASE_INSENSITIVE_ORDER))
                .toList();
        updating = true;
        if (!rows.getItems().equals(matches)) rows.getItems().setAll(matches);
        count.setText(String.valueOf(matches.size()));
        int index = 0;
        if (person != null) {
            for (int i = 0; i < matches.size(); i++) {
                if (matches.get(i).code().equals(person.code())) index = i;
            }
        }
        if (!matches.isEmpty()) rows.getSelectionModel().select(index);
        updating = false;
        rows.scrollTo(Math.max(0, index - 1));
        select(matches.isEmpty() ? null : matches.get(index));
    }

    private void select(Employee next) {
        person = next;
        task = null;
        taskControls();
        visible(empty, next == null);
        visible(file, next != null);
        if (next == null) {
            picture.getChildren().clear();
            content.getChildren().clear();
            for (Label field : List.of(crumb, name, position, code)) field.setText("");
            return;
        }
        crumb.setText("People    /    Employee Masterfile    /    " + next.code());
        name.setText(next.name());
        position.setText(role(next) + "    ·    " + next.department());
        code.setText((next.active() ? "Active" : "Inactive") + "    ·    Employee ID   " + next.code());
        picture.getChildren().setAll(portrait(next, 114, false));
        record();
    }

    public void find(String text) {
        updating = true;
        department.setValue(Workspace.ALL);
        status.setValue("Active");
        find.setText(text);
        updating = false;
        detailOnly = false;
        refresh();
    }

    public void open(Employee next, Issue issue, boolean showHistory) {
        person = next;
        find("");
        if (!next.active()) {
            status.setValue("Inactive");
            rows.getSelectionModel().select(next);
        }
        if(issue==Issue.EXPIRY){ detailOnly=true; layout(); documents(); return; }
        task = issue;
        taskControls();
        detailOnly = true;
        layout();

        if (showHistory) history();
        if (issue != null) shell.message(issue.instruction + "   Choose Edit to continue.");
    }

    private void taskControls() {
        edit.setDisable(person == null || !person.active());
        archive.setDisable(person == null);
        archive.setText(person != null && !person.active() ? "Reactivate" : "Mark inactive");
    }
    private String role(Employee p) { return p.role().isBlank() ? "No position" : p.role(); }
    private static String value(String field) { return field.isBlank() ? "Missing" : field; }

    @FXML private void record() {
        tab(record);
        content.getChildren().clear();
        file.setVvalue(0);
        if(!shell.reviewer())section("Personal information","Full name",person.name(),
            "Date of birth",value(single(Kind.Personal).field(5)),"Civil status",value(person.civilStatus()));
        section("Employment", "Department", person.department(), "Position", role(person),
                "Status", person.active() ? "Active" : "Inactive");
        if (!person.active()) section("Inactive record", "Date", String.valueOf(person.inactiveDate()), "Reason", person.inactiveReason());
        if (shell.reviewer()) {
            arrangeFields();
            return;
        }
        section("Employment details",
                "Employment type", value(person.type()), "Start date", person.start() == null ? "Missing" : person.start().toString());
        section("Contact details", "Work email", value(person.email()), "Mobile", value(person.mobile()));
        section("Emergency contact", "Name", value(person.contact()), "Relationship",
                person.relationship().isBlank() ? "—" : person.relationship(), "Phone", value(person.phone()));
        var extra=single(Kind.Personal);
        if(extra.edition()>0) display(extra);
        var missing=new ArrayList<String>();
        if(person.contact().isBlank()) missing.add("primary contact");
        if(person.email().isBlank()) missing.add("work email");
        if(person.role().isBlank()) missing.add("position");
        if(extra.field(5).isEmpty()) missing.add("birth date");
        if(single(Kind.Addresses).edition()==0) missing.add("address");
        add(label(missing.isEmpty()?"Core details complete":"Missing • "+String.join(", ",missing),"strong"));
        if(person.active()){
            actions("Personal details",()->form(extra,null),"Change photo",this::photo,
                "Remove photo",()->{if(shell.confirm("Remove photo?","Use initials instead.","Remove")) savePhoto(null);});
            if(person.contact().isBlank()) actions("Add emergency contact",()->begin(person,Issue.CONTACT));
        }
        arrangeFields();
    }

    private void section(String title, String... fields) {
        if (!content.getChildren().isEmpty()) content.getChildren().add(new Separator());
        GridPane grid = new GridPane();
        grid.setHgap(15);
        grid.setVgap(12);
        for (int i = 0; i < fields.length; i += 2) {
            var pair = new VBox(3, label(fields[i], "muted"), label(fields[i + 1], "strong"));
            pair.setMinWidth(0);
            grid.add(pair, i / 2, 0);
        }
        content.getChildren().addAll(label(title, "section"), grid);
    }

    private void arrangeFields() {
        for (var node : content.getChildren()) {
            if (!(node instanceof GridPane grid)) continue;
            int cols = Math.min(details.getWidth() >= 568 ? 3 : 2, grid.getChildren().size());
            if (grid.getColumnConstraints().size() == cols) continue;
            grid.getColumnConstraints().clear();
            for (int i = 0; i < cols; i++) {
                var column = new ColumnConstraints();
                column.setPercentWidth(100.0 / cols);
                grid.getColumnConstraints().add(column);
            }
            for (int i = 0; i < grid.getChildren().size(); i++)
                GridPane.setConstraints(grid.getChildren().get(i), i % cols, i / cols);
        }
    }

    // Extended 201 file
    private void tab(Button chosen){
        if(chosen!=record || task!=null) shell.message(person.name()+"    /    "+chosen.getText());
        io.github.ycerdari.narra.shell.Visuals.reveal(content);
        selected(chosen,record,contacts,career,documents,privateTab,history);
        content.getChildren().clear();
        file.setVvalue(0);
    }

    private void add(javafx.scene.Node... nodes){content.getChildren().addAll(nodes);}
    private void actions(String label,Runnable action){
        add(new FlowPane(8,5,button(label,"outlined",action)));
    }
    private void actions(String label,Runnable action,String second,Runnable other){
        add(new FlowPane(8,5,button(label,"outlined",action),button(second,"outlined",other)));
    }
    private void actions(String label,Runnable action,String second,Runnable other,String third,Runnable last){
        add(new FlowPane(8,5,button(label,"outlined",action),button(second,"outlined",other),button(third,"outlined",last)));
    }
    private List<Entry> entries(Kind k){
        return shell.data().entries().stream().filter(e->e.code().equals(person.code())&&e.kind()==k).toList();
    }
    private Entry single(Kind k){
        return entries(k).stream().findFirst().orElseGet(()->Entry.fresh(person.code(),k));
    }
    private void display(Entry e){
        var fields=new ArrayList<String>();
        for(int i=0;i<e.fields().size();i++){
            fields.add(e.kind().labels.get(i));
            fields.add(e.kind()==Kind.Addresses&&i==1&&e.field(i).isBlank()?"Same as residential":value(e.field(i)));
        }
        section(e.kind().name(),fields.toArray(String[]::new));
        arrangeFields();
    }
    private void collection(Kind k,String title){
        add(label(title,"h2"));
        if(person.active()) actions("Add "+k.name().toLowerCase(),()->form(Entry.fresh(person.code(),k),null));
        for(var e:entries(k)) if(!e.archived()){
            display(e);
            if(person.active()) actions("Edit",()->form(e,null),"Archive",()->archive(e));
        }
    }
    @FXML private void contacts(){
        tab(contacts);
        var a=single(Kind.Addresses);
        if(a.edition()>0) display(a);
        if(person.active()) actions("Edit addresses",()->form(a,null),"Edit primary contact",this::edit);
        section("Primary emergency contact","Name",value(person.contact()),"Relationship",value(person.relationship()),"Phone",value(person.phone()));
        collection(Kind.Contact,"Alternate contacts");
        arrangeFields();
    }
    @FXML private void career(){
        tab(career);
        section("Current assignment","Department",person.department(),"Position",role(person),"Since",Objects.toString(person.start(),"Missing"));
        collection(Kind.Employment,"Employment history");
        collection(Kind.Education,"Education and certifications");
        arrangeFields();
    }
    private void archive(Entry e){
        if(!shell.confirm("Archive "+e.kind()+"?","Earlier versions will be retained.","Archive"))return;
        var p=person;
        var session=shell.session();
        shell.work(()->session.store(p,e.revise(e.fields(),e.expires(),true),null,null),
            w->saved(w,e.kind()),shell::failure);
    }
    private void saved(Workspace w,Kind k){
        shell.replace(w);
        refresh();
        switch(k){
            case Contact,Addresses -> contacts();
            case Document -> documents();
            case Pay -> restricted();
            case Education,Employment -> career();
            default -> record();
        }
        shell.success(k+" saved.");
    }
    private java.io.File choose(boolean doc){
        var picker=new FileChooser();
        picker.getExtensionFilters().add(new FileChooser.ExtensionFilter("Images","*.png","*.jpg","*.jpeg"));
        if(doc){
            var pdf=new FileChooser.ExtensionFilter("PDF","*.pdf");
            picker.getExtensionFilters().add(pdf);
            picker.setSelectedExtensionFilter(pdf);
        }
        return picker.showOpenDialog(file.getScene().getWindow());
    }
    private void photo(){
        var source=choose(false);
        if(source==null) return;
        shell.work(()->Media.image(Media.read(source)),image->{
            var x=new Slider(0,1,.5);
            var y=new Slider(0,1,.5);
            var zoom=new Slider(1,4,1);
            var preview=new ImageView();
            preview.setFitHeight(190);
            preview.setFitWidth(190);
            Runnable draw=()->preview.setImage(new Image(new ByteArrayInputStream(Media.crop(image,x.getValue(),y.getValue(),zoom.getValue()))));
            for(var slider:List.of(x,y,zoom)) slider.valueProperty().addListener(o->draw.run());
            draw.run();
            var box=new VBox(4,preview,new Label("Horizontal"),x,new Label("Vertical"),y,new Label("Zoom"),zoom);
            class Crop {
                final SaveDialog d=new SaveDialog(shell,record,"Crop profile photo","Use photo",box,this::save);
                void save(){
                    var bytes=Media.crop(image,x.getValue(),y.getValue(),zoom.getValue());
                    var p=person;
                    var session=shell.session();
                    d.busy();
                    shell.work(()->session.photo(p,bytes),w->{d.finish();saved(w,Kind.Personal);},msg->d.error(x,msg));
                }
            }
            new Crop().d.show();
        },shell::failure);
    }
    private void savePhoto(byte[] bytes){
        var p=person;
        var session=shell.session();
        shell.work(()->session.photo(p,bytes),w->saved(w,Kind.Personal),shell::failure);
    }

    @FXML private void documents(){
        tab(documents);
        var query=new TextField();
        query.setPromptText("Find by title or category");
        var archived=new CheckBox("Include archived");
        var list=new VBox(10);
        add(label("Employee documents","h2"),query,archived);
        if(person.active()) actions("Upload document",()->form(Entry.fresh(person.code(),Kind.Document),null));
        add(list);
        Runnable render=()->{
            list.getChildren().clear();
            for(var e:entries(Kind.Document)){
                if((!archived.isSelected()&&e.archived())||!String.join(" ",e.fields()).toLowerCase().contains(query.getText().strip().toLowerCase()))continue;
                var bar=new FlowPane(7,4);
                if(e.edition()>1){
                    var versions=new ComboBox<Integer>();
                    versions.setPromptText("Previous version");
                    versions.setAccessibleText("Open previous document version");
                    for(int v=e.edition()-1;v>0;v--) versions.getItems().add(v);
                    versions.setOnAction(event->{
                        if(versions.getValue()!=null) preview(new Entry(e.code(),e.kind(),e.slot(),versions.getValue(),e.fields(),null,false,e.by()),0);
                    });
                    bar.getChildren().add(versions);
                }
                if(!e.archived()){
                    bar.getChildren().add(button("Open","outlined",()->preview(e,0)));
                    if(person.active()) bar.getChildren().addAll(button("Replace","outlined",()->form(e,null)),button("Archive","outlined",()->archive(e)));
                }
                list.getChildren().addAll(new Separator(),label(e.field(0)+"   ·   "+e.field(3)+"   v"+e.edition(),"strong"),
                    label(e.field(1)+"   /   "+(e.archived()?"Archived":e.field(2))+"   ·   "+e.by()+
                    (e.expires()==null?"":"   ·   Expires "+e.expires()),"body"),bar);
            }
            if(list.getChildren().isEmpty()) list.getChildren().add(label("No matching documents.","muted"));
        };
        query.textProperty().addListener(o->render.run());
        archived.setOnAction(o->render.run());
        render.run();
    }
    private void preview(Entry e,int index){
        var session=shell.session();
        shell.work(()->Media.preview(session.document(e),index),page->{
            tab(documents);
            add(label(e.field(0)+"   v"+e.edition()+"    "+(index+1)+" / "+page.pages(),"section"));
            actions("Back to documents",this::documents);
            if(index>0) actions("Previous page",()->preview(e,index-1));
            if(index+1<page.pages()) actions("Next page",()->preview(e,index+1));
            var view=new ImageView(page.image());
            view.setPreserveRatio(true);
            view.fitWidthProperty().bind(content.widthProperty().subtract(60));
            add(view);
        },shell::failure);
    }
    @FXML private void restricted(){
        tab(privateTab);
        add(label("Restricted information","h2"));
        for(String title:Kind.Pay.labels) add(label(title+"     ••••••••","body"));
        add(label("Administrator password required. Access is recorded.","subtle"));
        if(!shell.admin())return;
        var pass=new PasswordField();
        pass.setPromptText("Administrator password");
        var p=person;
        class Unlock {
            final SaveDialog d=new SaveDialog(shell,privateTab,"Access pay and identifiers","Continue",new VBox(5,pass),this::read);
            void read(){
                String secret=pass.getText();
                var session=shell.session();
                d.busy();
                shell.work(()->session.pay(p.code(),secret),entry->{d.finish();form(entry,secret);},msg->d.error(pass,msg));
            }
        }
        actions("Request access",()->new Unlock().d.show());
    }
    private void form(Entry e,String secret){
        var k=e.kind();
        boolean doc=k==Kind.Document;
        var source=doc?choose(true):null;
        if(doc&&source==null)return;
        var inputs=new ArrayList<TextField>();
        var box=new VBox(4);
        for(int i=0;i<k.labels.size();i++){
            var input=new TextField(e.field(i));
            String title=k.labels.get(i);
            input.setAccessibleText(title);
            inputs.add(input);
            if(doc&&i==3)continue;
            box.getChildren().addAll(new Label(title),input);
        }
        if(k==Kind.Addresses){
            var same=new CheckBox("Same as residential address");
            same.setSelected(e.field(1).isBlank());
            inputs.get(1).disableProperty().bind(same.selectedProperty());
            box.getChildren().add(same);
        }
        var expiry=new TextField(Objects.toString(e.expires(),""));
        if(k==Kind.Personal&&e.edition()==0){
            String[] name=person.name().split(" ",2);
            inputs.get(0).setText(name[0]);
            if(name.length>1) inputs.get(2).setText(name[1]);
        }
        if(doc){
            box.getChildren().addAll(new Label("Expiry (optional YYYY-MM-DD)"),expiry);
            if(e.edition()==0){
                inputs.get(0).setText(source.getName());
                inputs.get(2).setText("Pending");
            }
        }
        var p=person;
        class Form {
            final SaveDialog d=new SaveDialog(shell,record,p.name()+" • "+k,p.active()?"Save changes":"Close",box,this::save);
            void save(){
                if(!p.active()){d.finish();return;}
                var values=new ArrayList<String>();
                for(var input:inputs.subList(0,k.labels.size())) values.add(input.isDisabled()?"":input.getText().strip());
                LocalDate date;
                try {date=expiry.getText().isBlank()?null:LocalDate.parse(expiry.getText().strip());}
                catch(java.time.DateTimeException bad){d.error(expiry,"Use YYYY-MM-DD.");return;}
                var session=shell.session();
                d.busy();
                shell.work(()->{
                    byte[] bytes=null;
                    if(doc){
                        bytes=Media.read(source);
                        Media.preview(bytes,0);
                        values.set(3,bytes[0]=='%'?"PDF":bytes[0]==(byte)137?"PNG":"JPEG");
                    }
                    return session.store(p,e.revise(values,date,false),bytes,secret);
                },w->{d.finish();saved(w,k);},msg->{
                    int i=0;
                    for(int n=0;n<k.labels.size();n++) if(msg.contains(k.labels.get(n)))i=n;
                    d.error(inputs.get(i),msg);
                });
            }
        }
        var editor=new Form();
        inputs.add(expiry);
        editor.d.protect(shell,inputs);
        editor.d.show();
    }

    @FXML private void history(){
        tab(history);
        var events=shell.data().history().stream().filter(h->h.code().equals(person.code())).toList();
        var actor=new ComboBox<String>();
        var action=new ComboBox<String>();
        actor.getItems().add("All users");
        action.getItems().add("All actions");
        actor.getItems().addAll(events.stream().map(Workspace.Event::actor).distinct().toList());
        action.getItems().addAll(events.stream().map(Workspace.Event::description).distinct().toList());
        actor.getSelectionModel().selectFirst();
        action.getSelectionModel().selectFirst();
        var start=new DatePicker();
        var end=new DatePicker();
        start.setPromptText("From");
        end.setPromptText("Through");
        var list=new VBox(9);
        add(label("Employee audit log","h2"),new FlowPane(6,6,start,end,action,actor),list);
        Runnable render=()->{
            list.getChildren().clear();
            for(var h:events){
                var date=LocalDate.parse(h.time().substring(0,10));
                if(start.getValue()!=null&&date.isBefore(start.getValue())||end.getValue()!=null&&date.isAfter(end.getValue())
                    ||actor.getSelectionModel().getSelectedIndex()>0&&!actor.getValue().equals(h.actor())
                    ||action.getSelectionModel().getSelectedIndex()>0&&!action.getValue().equals(h.description()))continue;
                list.getChildren().addAll(label(h.description()+"   ·   "+h.actor(),"strong"),label(h.time()+"   /   "+h.details(),"body"),new Separator());
            }
            if(list.getChildren().isEmpty())list.getChildren().add(label("No matching changes.","subtle"));
        };
        for(var ctrl:List.<ComboBoxBase<?>>of(actor,action,start,end)) ctrl.setOnAction(a->render.run());
        render.run();
    }
    @FXML private void changeStatus() {
        String action = archive.getText();
        var employee = person;
        var reason = new TextField();
        reason.setAccessibleText("Reason");
        reason.setPromptText("Reason for this change");
        var form = new VBox(6, new Label("Reason"), reason);
        class StatusForm {
            final SaveDialog dialog = new SaveDialog(shell, archive, action + " for " + employee.name() + "?",
                            action, form, this::save);
            void save() {
                String text = reason.getText().strip();
                if (text.isEmpty() || text.length() > 160) {
                    dialog.error(reason, "Enter a reason of 1 to 160 characters.");
                    return;
                }
                var session = shell.session();
                dialog.busy();
                shell.work(() -> session.changeStatus(employee, text), change -> {
                    dialog.finish();
                    shell.replace(change.workspace());
                    open(change.saved(), null, false);
                    shell.success(change.saved().active() ? "Employee reactivated." : "Employee marked inactive.");
                }, error -> dialog.error(reason, error));
            }
        }
        new StatusForm().dialog.show();
    }

    @FXML public void add() { begin(null, null); }
    @FXML private void edit() { begin(person, task); }

    private void begin(Employee p, Issue issue) {
        if (shell.reviewer()) return;
        editorController.begin(p, issue);
        visible(file, false);
        visible(empty, false);
        visible(editor, true);
        directory.setDisable(true);
        shell.message("Editing a 201 file. Save or cancel to return.");
        layout();
    }

    public boolean dirty() { return editor.isVisible() && editorController.dirty(); }
    public void saveIfEditing() { if (editor.isVisible()) editorController.commit(); }
    void cancel() {
        if (!dirty() || shell.allowDiscard()) closeEditor();
    }

    public void closeEditor() {
        if (!editor.isVisible()) return;
        visible(editor, false);
        editorController.clear();
        visible(file, person != null);
        visible(empty, person == null);
        directory.setDisable(false);
        shell.message("Local workspace");
        layout();
    }
}
