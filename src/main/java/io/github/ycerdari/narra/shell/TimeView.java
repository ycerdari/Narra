package io.github.ycerdari.narra.shell;

import io.github.ycerdari.narra.domain.*;
import io.github.ycerdari.narra.domain.Attendance.*;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.geometry.*;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.FileChooser;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.function.*;
import static io.github.ycerdari.narra.domain.Attendance.*;
import static io.github.ycerdari.narra.shell.Visuals.*;

final class TimeView extends BorderPane {
    private final ShellController shell;
    private final VBox body=new VBox(14);
    private final ScrollPane pane=new ScrollPane(body);
    private String page="Daily", code="", department=Workspace.ALL, search="";
    private LocalDate date=today(), from=date.withDayOfMonth(1), until=date;
    private String report="Individual DTR";
    private Attendance data;
    private final Label notice=label("","subtle");
    private final Button refresh=action("Refresh",()->reload("Updated from MariaDB."));
    private final List<String> headings=List.of("ID","Employee","In","Break out","Break in","Out","Worked","Status");

    TimeView(ShellController shell){
        this.shell=shell;
        getStyleClass().add("surface");
        setId("timeWorkspace");
        body.setPadding(new Insets(20));
        pane.setFitToWidth(true);
        setCenter(pane);
        setBottom(notice);
        notice.setPadding(new Insets(7,20,7,20));
        setMinSize(0,0);
    }
    void clear(){
        data=null;code="";search="";department=Workspace.ALL;date=today();
        body.getChildren().clear();setTop(null);notice.setText("");
    }
    private static Button action(String text,Runnable r){return button(text,"outlined",r);}
    private static Button primary(String text,Runnable r){return button(text,"primary",r);}
    private static FlowPane row(Node... items){
        var bar=new FlowPane(8,7,items);
        bar.setAlignment(Pos.CENTER_LEFT);
        return bar;
    }
    private static TextField input(String title,String value){
        var t=new TextField(value);t.setPromptText(title);t.setAccessibleText(title);return t;
    }
    private static <T> ComboBox<T> choice(Collection<T> items,T value){
        var c=new ComboBox<T>();c.getItems().setAll(items);c.setValue(value);return c;
    }
    private static List<String> line(String... s){return List.of(s);}
    static TableView<List<String>> table(List<String> headings){
        var t=new TableView<List<String>>();
        if(headings.size()<9)t.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        for(int i=0;i<headings.size();i++){
            int n=i;
            var c=new TableColumn<List<String>,String>(headings.get(i));
            c.setMinWidth(Math.max(headings.get(n).equals("Status")?125:72,headings.get(n).length()*8+28));c.setPrefWidth(n==1?175:110);
            c.setCellFactory(column->new TableCell<>(){
                protected void updateItem(String value,boolean empty){
                    super.updateItem(value,empty);
                    setText(empty?null:value);
                    setTooltip(empty||value==null||value.isBlank()?null:new Tooltip(value));
                }
            });
            c.setCellValueFactory(cell->new ReadOnlyStringWrapper(cell.getValue().get(n)));
            t.getColumns().add(c);
        }
        t.setPlaceholder(label("No matching records","subtle"));
        t.setPrefHeight(335);
        return t;
    }
    private void add(Node... nodes){body.getChildren().addAll(nodes);}
    private List<Employee> employees(){
        return shell.data().people().stream().filter(p->p.active()||data.records.values().stream().anyMatch(e->e.code().equals(p.code())))
            .filter(Workspace.search(search,department)).toList();
    }
    private String name(String id){return id.isEmpty()?"Period":shell.data().get(id).name();}
    private ComboBox<String> employee(){
        var c=choice(shell.data().people().stream().map(Employee::code).toList(),code);
        c.setConverter(new javafx.util.StringConverter<>(){
            public String toString(String v){return v==null||v.isBlank()?"Select employee":name(v)+" · "+v;}
            public String fromString(String s){return s;}
        });
        c.setAccessibleText("Employee");
        c.setOnAction(e->{code=c.getValue();show(page);});
        return c;
    }
    private ComboBox<String> units(){
        var list=new ArrayList<>(shell.data().departments());list.addFirst(Workspace.ALL);
        var c=choice(list,department);
        c.setOnAction(e->{department=c.getValue();show(page);});return c;
    }
    private DatePicker date(LocalDate d,Consumer<LocalDate> change){
        var picker=new DatePicker(d);picker.setEditable(false);
        picker.setOnAction(e->{if(picker.getValue()!=null){change.accept(picker.getValue());show(page);}});
        return picker;
    }
    private void reload(String message){
        var s=shell.session();
        shell.work(s::load,w->{shell.replace(w);show(page);shell.success(message);},shell::failure);
    }
    private void post(List<Event> batch,SaveDialog dialog,Control field){
        var s=shell.session();long expected=data.revision;
        if(dialog!=null)dialog.busy();
        shell.work(()->{s.post(expected,batch);return s.load();},w->{
            if(dialog!=null)dialog.finish();
            shell.replace(w);show(page);shell.success("Saved "+batch.size()+" attendance changes.");
        },msg->{if(dialog==null)shell.failure(msg);else dialog.error(field,msg);});
    }
    private void form(String title,String save,Map<String,Control> controls,Supplier<List<Event>> create){
        var box=new VBox(5);
        var fields=new ArrayList<TextField>();
        controls.forEach((k,v)->{
            v.setAccessibleText(k);box.getChildren().addAll(new Label(k),v);
            if(v instanceof TextField t)fields.add(t);
        });
        var first=controls.values().iterator().next();
        class Editor {
            final SaveDialog dialog=new SaveDialog(shell,refresh,title,save,box,this::submit);
            void submit(){
                try{var events=create.get();require(!events.isEmpty(),"Nothing to save.");post(events,dialog,first);}
                catch(RuntimeException ex){dialog.error(first,ex instanceof IllegalArgumentException?ex.getMessage():"Check the dates and values.");}
            }
        }
        var d=new Editor().dialog;d.protect(shell,fields);d.show();
    }
    private static Map<String,Control> fields(Object... kv){
        Map<String,Control> m=new LinkedHashMap<>();
        for(int i=0;i<kv.length;i+=2)m.put((String)kv[i],(Control)kv[i+1]);
        return m;
    }
    void show(String section){
        if(shell.reviewer())return;
        data=shell.data().attendance();
        page=section;
        if(code.isBlank()&&!shell.data().people().isEmpty())code=shell.data().people().getFirst().code();
        body.getChildren().clear();pane.setVvalue(0);
        Visuals.reveal(body);
        boolean schedule=List.of("Roster","Shifts").contains(page);
        var nav=row();
        nav.getStyleClass().add("commands");
        var tabs=new ArrayList<>(schedule?line("Roster","Shifts"):line("Daily","Calendar","Leave","Review","Approvals","Periods","Reports","Analytics"));
        if(shell.admin()&&!schedule)tabs.addAll(line("Payroll","Policies","Admin"));
        for(String title:tabs){
            var b=button(title,"pivot",()->show(title));
            b.setId("time"+title);
            if(title.equals(page))b.getStyleClass().add("chosen");
            nav.getChildren().add(b);
        }
        nav.getChildren().add(refresh);setTop(nav);
        notice.setText("Asia/Manila    ·    "+data.revision+" recorded events");
        if(code.isEmpty()){add(label("Add an employee in People to begin.","h2"));return;}
        switch(page){
            case "Leave" -> leave();
            case "Daily" -> daily();
            case "Calendar" -> calendar();
            case "Review" -> review();
            case "Approvals" -> approvals();
            case "Roster" -> roster();
            case "Shifts" -> shifts();
            case "Policies" -> policies();
            case "Periods" -> periods();
            case "Reports" -> reports();
            case "Analytics" -> analytics();
            case "Payroll" -> {if(shell.admin())payroll();}
            case "Admin" -> admin();
        }
    }
    private void leave(){
        add(row(label("Leave management","title"),employee(),date(date,d->date=d)),
            label("Annual balances  ·  "+date.getYear()+"    /    "+name(code),"h2"));
        var balances=table(line("Category","Remaining days","Pending","Available"));
        balances.setPrefHeight(195);
        for(String kind:LEAVE_TYPES){
            int days=data.balance(code,date.getYear(),kind);
            long held=data.pending.values().stream().filter(q->q.type()==Type.LEAVE&&q.code().equals(code)
                &&q.day().getYear()==date.getYear()&&q.f(0).equals(kind)).count();
            boolean paid=!kind.equals("Unpaid");
            balances.getItems().add(line(kind,paid?""+days:"—",""+held,paid?""+(days-held):"—"));
        }
        var buttons=row(primary("Request leave",()->leaveForm(Type.LEAVE)),action("Request cancellation",()->leaveForm(Type.CANCEL_LEAVE)),
            action("Approvals",()->show("Approvals")));
        if(shell.admin())buttons.getChildren().add(action("Grant credits",()->leaveForm(Type.CREDIT)));
        var days=table(line("Work date","Category","Status","Requested by"));
        data.leave.values().stream().filter(e->e.code().equals(code)).sorted(Comparator.comparing(Event::day)).forEach(e->
            days.getItems().add(line(e.day().toString(),e.f(0),"Approved",e.actor())));
        for(var q:data.pending.values())if(q.code().equals(code)&&(q.type()==Type.LEAVE||q.type()==Type.CANCEL_LEAVE))
            days.getItems().add(line(q.day().toString(),q.f(0),q.type()==Type.LEAVE?"Pending":"Cancellation pending",q.actor()));
        add(balances,buttons,label("Select the date above to request or cancel full workdays. Review decisions in Approvals.","subtle"),days);
    }
    private void leaveForm(Type type){
        var kind=choice(LEAVE_TYPES,"Vacation");
        var reason=input("No medical details","");
        var end=new DatePicker(date);
        var count=input("Days","1");
        var controls=fields("Category",kind);
        if(type==Type.CREDIT)controls.put("Days credited for "+date.getYear(),count);
        if(type==Type.LEAVE)controls.put("Through (assigned workdays only)",end);
        if(type==Type.CANCEL_LEAVE)controls.clear();
        controls.put("Reason",reason);
        form(name(code)+"  ·  "+date,"Submit",controls,()->{
            String note=reason.getText().strip();
            if(type==Type.CREDIT)return List.of(event(type,code,date,kind.getValue(),count.getText(),note));
            if(type==Type.CANCEL_LEAVE){
                var existing=data.leave.get(code+"/"+date);
                require(existing!=null,"Select an approved leave date first.");
                return List.of(event(type,code,date,existing.f(0),note));
            }
            require(end.getValue()!=null&&!end.getValue().isBefore(date)&&end.getValue().isBefore(date.plusDays(366)),"Choose 1–366 days.");
            var batch=new ArrayList<Event>();
            for(var d=date;!d.isAfter(end.getValue());d=d.plusDays(1)){
                if(data.holidays.containsKey(d))continue;
                require(data.assignments.containsKey(code+"/"+d),"Assign a shift or rest day for "+d);
                if(data.shift(code,d)!=null)batch.add(event(type,code,d,kind.getValue(),note));
            }
            return batch;
        });
    }
    private void daily(){
        var commands=row(primary("Add entry",()->entry(false)),action("Import CSV",()->importFile(false)));
        if(shell.admin())commands.getChildren().addAll(action("Launch kiosk",()->new ClockKiosk(shell,refresh,()->reload("Kiosk closed.")).open()),action("Set PIN",this::pin));
        add(commands,row(label("Daily attendance","title"),date(date,d->date=d)));
        var filter=input("Find by name or ID",search);
        var t=table(headings);
        Runnable fill=()->{
            t.getItems().clear();
            for(var p:employees()){
                var r=data.day(p.code(),date);var a=data.punches(p.code(),date);
                t.getItems().add(line(p.code(),p.name(),a.get(0),a.get(1),a.get(2),a.get(3),a.equals(EMPTY)?"—":duration(r.worked()),r.status()));
                if(p.code().equals(code))t.getSelectionModel().selectLast();
            }
            if(t.getSelectionModel().isEmpty())t.getSelectionModel().selectFirst();
            commands.getChildren().getFirst().setDisable(t.getItems().isEmpty());
            if(shell.admin())commands.getChildren().getLast().setDisable(t.getItems().isEmpty());
        };
        var info=label("","strong");
        t.getSelectionModel().selectedItemProperty().addListener((o,a,b)->{
            if(b==null){info.setText("");return;}
            code=b.getFirst();info.setText(name(code)+"    ·    "+Objects.toString(data.shift(code,date),"No shift")+"    ·    "+data.day(code,date).status());
        });
        filter.textProperty().addListener(o->{search=filter.getText();fill.run();});
        fill.run();
        var options=row(action("Open DTR",()->show("Calendar")),action("Request correction",()->entry(true)),action("Request overtime",()->request(Type.OVERTIME,date)));
        options.disableProperty().bind(t.getSelectionModel().selectedItemProperty().isNull());
        add(row(filter,units()),t,info,options);
    }
    private void entry(boolean correction){
        var a=data.punches(code,date);
        var times=new ArrayList<TextField>();
        var values=new LinkedHashMap<String,Control>();
        for(String title:line("Clock in","Break out","Break in","Clock out")){
            var t=input("HH:mm",a.get(times.size()));times.add(t);values.put(title,t);
        }
        var reason=input("Required","");values.put("Remarks / reason",reason);
        var total=input("","");total.setEditable(false);values.put("Worked · late · undertime · overtime",total);
        Supplier<List<String>> punches=()->times.stream().map(t->t.getText().strip()).toList();
        Runnable update=()->{
            try{
                var r=calculate(data.shift(code,date),data.policy(date),punches.get(),false);
                total.setText(r.incomplete()?"Incomplete":duration(r.worked())+"   ·   "+r.late()+"m   ·   "+r.shortfall()+"m   ·   "+r.extra()+"m");
            }catch(Exception ex){total.setText(ex.getMessage());}
        };
        times.forEach(t->t.textProperty().addListener(o->update.run()));update.run();
        form(name(code)+"   /   "+date,correction?"Submit correction":"Save entry",values,()->{
            var f=new ArrayList<>(punches.get());f.add(reason.getText().strip());
            return List.of(new Event(0,correction?Type.CORRECTION:Type.ENTRY,code,date,f,"",""));
        });
    }
    private void calendar(){
        var month=YearMonth.from(date);
        add(row(label("Individual DTR","title"),employee(),action("‹",()->{date=date.minusMonths(1);calendarRefresh();}),
            label(date.format(DateTimeFormatter.ofPattern("MMMM yyyy",Locale.ENGLISH)),"h2"),action("›",()->{date=date.plusMonths(1);calendarRefresh();})));
        var grid=new GridPane();grid.setHgap(4);grid.setVgap(4);
        for(int i=0;i<7;i++){
            var col=new ColumnConstraints();col.setPercentWidth(100.0/7);grid.getColumnConstraints().add(col);
            grid.add(new Label(line("Mon","Tue","Wed","Thu","Fri","Sat","Sun").get(i)),i,0);
        }
        for(int i=1;i<=month.lengthOfMonth();i++){
            var d=month.atDay(i);var r=data.day(code,d);
            var b=button(i+"\n"+(r.status().equals("Present")?duration(r.worked()):r.status()),date.equals(d)?"primary":"outlined",()->{date=d;calendarRefresh();});
            b.setMaxWidth(Double.MAX_VALUE);b.setMinWidth(0);
            b.setTooltip(new Tooltip(data.holidays.getOrDefault(d,r.status())+" • "+String.join("  ",data.punches(code,d))));
            int pos=i+month.atDay(1).getDayOfWeek().getValue()-2;
            grid.add(b,pos%7,pos/7+1);
        }
        var r=data.day(code,date);
        add(grid,label(date+"   ·   "+data.holidays.getOrDefault(date,r.status())+"   ·   "+String.join("    ",data.punches(code,date)),"section"),
            label("Gross "+duration(r.gross())+"    Break "+duration(r.meal())+"    Net "+duration(r.worked())+"    Late "+r.late()+"m    Undertime "+r.shortfall()+"m    OT "+r.extra()+"m","body"),
            row(action("Request correction",()->entry(true)),action("Table / Print DTR",()->{from=month.atDay(1);until=month.atEndOfMonth();report="Individual DTR";show("Reports");})));
    }
    private void calendarRefresh(){show("Calendar");}
    private void request(Type type,LocalDate day){
        var reason=input("Required","");
        form(type==Type.REOPEN?"Reopen period "+day:name(code)+" • "+day,"Submit request",fields("Reason",reason),
            ()->List.of(event(type,type==Type.REOPEN?"":code,day,reason.getText().strip())));
    }
    private void review(){
        add(label("Attendance review","title"),row(date(date,d->date=d),action("Pending approvals · "+data.pending.size(),()->show("Approvals")),action("Review periods",()->show("Periods"))));
        var t=table(line("ID","Employee","Date","Status","Late","OT pending"));
        var keys=new TreeMap<String,LocalDate>();
        for(var p:shell.data().people())if(p.active())keys.put(p.code()+"/"+date,date);
        for(var e:data.records.values())if(!e.day().isAfter(today())&&!data.locked(e.day()))keys.put(e.key(),e.day());
        keys.forEach((k,d)->{
            var id=k.substring(0,k.lastIndexOf('/'));var r=data.day(id,d);
            long pending=data.denied(k)?0:r.extra()-r.approved();
            if(!d.equals(date)&&!r.incomplete()&&pending==0)return;
            if(!r.status().endsWith(" leave")&&!List.of("Present","Rest","Holiday","Scheduled","Overtime").contains(r.status())||pending>0)
                t.getItems().add(line(id,name(id),d.toString(),r.status(),r.late()+"m",pending+"m"));
        });
        var open=action("Open time record",()->{
            var value=t.getSelectionModel().getSelectedItem();code=value.get(0);date=LocalDate.parse(value.get(2));search="";department=Workspace.ALL;show("Daily");
        });
        open.disableProperty().bind(t.getSelectionModel().selectedItemProperty().isNull());
        add(t,open);
    }
    private void approvals(){
        add(label("Pending approvals","title"));
        if(data.pending.isEmpty())add(label("No requests awaiting a decision.","body"));
        for(var q:data.pending.values()){
            add(new Separator(),label(name(q.code())+"   ·   "+q.type()+"   ·   "+q.day(),"section"),
                label("Submitted by "+q.actor()+"   /   "+q.at()+"   ·   "+q.fields().getLast(),"body"));
            if(q.type()==Type.CORRECTION) add(label("Before    "+String.join(" / ",data.punches(q.code(),q.day()))+
                "\nProposed    "+String.join(" / ",q.fields().subList(0,4)),"strong"));
            if(q.type()==Type.LEAVE||q.type()==Type.CANCEL_LEAVE)add(label(q.f(0)+" · 1 day","strong"));
            if(q.type()==Type.OVERTIME)add(label(duration(data.day(q.code(),q.day()).extra())+" overtime","strong"));
            if(shell.admin()&&!shell.session().username().equals(q.actor())){
                var note=input("Review note","");
                var decision=fields("Decision note",note);
                for(var type:List.of(Type.APPROVE,Type.REJECT)){
                    var title=type==Type.APPROVE?"Approve":"Reject";
                    add(action(title,()->form(title+" request "+q.id(),title,decision,
                        ()->List.of(event(type,q.code(),q.day(),String.valueOf(q.id()),note.getText())))));
                }
            }else add(label("Requires a different HR administrator.","muted"));
        }
        audit();
    }
    private void audit(){
        var log=table(line("Time","Action","Actor","ID","Work date","Details"));
        for(var e:data.events.reversed())log.getItems().add(line(e.at(),e.type().name(),e.actor(),e.code(),e.day().toString(),(data.superseded(e)?"Superseded · ":"")+String.join(" · ",e.fields())));
        add(label("Audit trail","h2"),log);
    }
    private void shifts(){
        add(row(label("Shift templates","title"),action("Weekly roster",()->show("Roster"))));
        for(var s:data.shifts.values()){
            add(new Separator(),label(s.toString(),"section"),label("Unpaid break "+s.meal()+"m    ·    Net "+duration(s.span()-s.meal())+(s.flexible()?"   ·   Flexible":""),"body"));
            if(shell.admin())add(action("Edit template",()->shiftForm(s)));
        }
        if(shell.admin())add(primary("New shift",()->shiftForm(null)));
    }
    private void shiftForm(Shift old){
        var title=input("Name",old==null?"":old.name());title.setEditable(old==null);
        var start=input("HH:mm",old==null?"08:00":old.start().toString());
        var end=input("HH:mm",old==null?"17:00":old.end().toString());
        var meal=input("Minutes",old==null?"60":""+old.meal());
        var flex=new CheckBox("Flexible start");flex.setSelected(old!=null&&old.flexible());
        form("Shift • existing assignments keep their times","Save template",fields("Name",title,"Start",start,"End (earlier = next day)",end,"Unpaid break",meal,"Schedule",flex),()->{
            if(old==null)require(!data.shifts.containsKey(title.getText().strip()),"Use a unique name.");
            return List.of(event(Type.SHIFT,"",today(),title.getText().strip(),start.getText(),end.getText(),meal.getText(),""+flex.isSelected()));
        });
    }
    private void roster(){
        var monday=date.minusDays(date.getDayOfWeek().getValue()-1);
        var columns=new ArrayList<>(line("ID","Employee"));
        for(int i=0;i<7;i++)columns.add(monday.plusDays(i).format(DateTimeFormatter.ofPattern("EEE d",Locale.ENGLISH)));
        var grid=table(columns);
        for(var p:employees()){
            var values=new ArrayList<>(line(p.code(),p.name()));
            for(int i=0;i<7;i++){
                var assigned=data.assignments.get(p.code()+"/"+monday.plusDays(i));
                values.add(assigned==null?"—":assigned.f(0));
            }
            grid.getItems().add(values);
        }
        add(row(label("Weekly roster","title"),date(date,d->date=d),units(),action("Shift templates",()->show("Shifts"))),grid);
        if(shell.admin())add(row(employee(),primary("Assign rotation",this::rotation)));
        add(label("Rotation history","h2"));
        var log=table(line("Date","Employee","Shift","Assigned by","Recorded"));
        for(var e:data.events.reversed())if(e.type()==Type.ASSIGN)log.getItems().add(line(e.day().toString(),name(e.code()),e.f(0),e.actor(),e.at()));
        add(log);
    }
    private void rotation(){
        var start=new DatePicker(date);var end=new DatePicker(date.plusDays(6));
        var scope=choice(line("Employee","Department"),"Employee");
        var pattern=input("Comma-separated cycle","Regular,Regular,Regular,Regular,Regular,Rest,Rest");
        var replace=new CheckBox("Replace future assignments only");
        form("Assign • "+name(code)+" / "+department,"Apply rotation",fields("Scope",scope,"From",start,"Through",end,
            "Daily sequence • "+String.join(", ",data.shifts.keySet())+", Rest",pattern,"Overlaps",replace),()->{
            var cycle=pattern.getText().split(",",-1);
            var first=start.getValue();var last=end.getValue();
            require(!last.isBefore(first)&&last.isBefore(first.plusDays(366)),"Choose 1–366 days.");
            boolean group=scope.getValue().equals("Department");
            require(!group||!department.equals(Workspace.ALL),"Select a department on the roster first.");
            var batch=new ArrayList<Event>();
            for(var p:shell.data().people())if(p.active()&&(group?p.department().equals(department):p.code().equals(code))){
                int n=0;
                for(var d=first;!d.isAfter(last);d=d.plusDays(1)){
                    var shift=cycle[n++%cycle.length].strip();
                    require(data.shifts.containsKey(shift)||shift.equals("Rest"),"Unknown shift: "+shift);
                    require(!data.assignments.containsKey(p.code()+"/"+d)||replace.isSelected()&&d.isAfter(today()),"Conflict: "+p.name()+" on "+d);
                    batch.add(event(Type.ASSIGN,p.code(),d,shift,replace.isSelected()?"Replace":"New"));
                }
            }
            return batch;
        });
    }
    private void policies(){
        var p=data.policy(date);
        add(row(label("Attendance policies","title"),date(date,d->date=d)),label("Effective on "+date+"   ·   Manila time","subtle"));
        var grace=input("Grace",p.grace()+"");var standard=input("Standard minutes",p.standard()+"");
        var rounding=choice(List.of(1,5,10,15),p.rounding());
        var meal=choice(line("Actual punches","Scheduled deduction"),p.planned()?"Scheduled deduction":"Actual punches");
        var approve=new CheckBox("Overtime requires approval");approve.setSelected(p.approval());
        add(row(new Label("Grace (min)"),grace,new Label("Flexible target (min)"),standard),
            row(new Label("Break"),meal,new Label("Round net minutes to nearest"),rounding),approve,
            label("Overnight shifts follow their start date. Lateness beyond grace counts from scheduled start.","muted"),
            primary("Save policy",()->post(List.of(event(Type.POLICY,"",date,grace.getText(),standard.getText(),""+meal.getValue().startsWith("Scheduled"),""+approve.isSelected(),rounding.getValue()+"")),null,null)));
        var title=input("Holiday name","");
        add(new Separator(),label("Philippines and company holidays","h2"),
            row(title,action("Add on selected date",()->post(List.of(event(Type.HOLIDAY,"",date,title.getText())),null,null)),action("Import calendar",()->importFile(true))));
        data.holidays.forEach((d,text)->add(label(d+"     "+text,"body")));
    }
    private void pin(){
        var a=new PasswordField();var b=new PasswordField();
        var box=new VBox(6,new Label("Private PIN • 6–12 digits"),a,new Label("Confirm PIN"),b);
        class Pin {
            final SaveDialog dialog=new SaveDialog(shell,refresh,name(code)+" • "+code,"Save PIN",box,this::save);
            void save(){
                String secret=a.getText();
                if(!secret.equals(b.getText())){b.clear();dialog.error(b,"PINs do not match.");return;}
                var s=shell.session();dialog.busy();
                shell.work(()->{s.setPin(code,secret);return s.load();},w->{dialog.finish();shell.replace(w);show(page);shell.success("PIN updated.");},msg->dialog.error(a,msg));
            }
        }
        new Pin().dialog.show();
    }
    private void periods(){
        add(label("Attendance periods","title"),row(date(from,d->from=d),date(until,d->until=d),action("Preview summary",()->{report="Payroll summary";department=Workspace.ALL;show("Reports");})));
        if(shell.admin()){
            var checked=new CheckBox("I reviewed assignments, absences, corrections and overtime.");
            var close=primary("Close period",()->{
                if(shell.confirm("Lock attendance?","Prevent changes from "+from+" through "+until,"Close period"))
                    post(List.of(event(Type.CLOSE,"",from,until.toString())),null,null);
            });
            close.disableProperty().bind(checked.selectedProperty().not());add(checked,close);
        }
        for(var e:data.closed.values()){
            var controls=row(label(e.day()+" – "+e.end()+"   •   Locked by "+e.actor(),"strong"),
                action("Payroll summary",()->{from=e.day();until=e.end();department=Workspace.ALL;report="Payroll summary";show("Reports");}));
            if(shell.admin())controls.getChildren().add(action("Request reopening",()->request(Type.REOPEN,e.day())));
            add(controls);
        }
        add(label("Reopening supersedes earlier payroll exports. Reconcile any distributed copies.","subtle"));audit();
    }
        private void payroll(){
        add(row(label("Payroll & payslips","title"),employee()));
        var periods=data.closed.values().stream().sorted(Comparator.comparing(Event::day).reversed()).toList();
        if(periods.isEmpty()){
            add(label("Close a reviewed attendance period to prepare payroll.","body"),action("Review periods",()->show("Periods")));
            return;
        }
        var period=periods.stream().filter(p->p.day().equals(from)).findFirst().orElse(periods.getFirst());
        var pick=choice(periods.stream().map(p->p.day()+" – "+p.end()).toList(),period.day()+" – "+period.end());
        pick.setOnAction(e->{from=periods.get(pick.getSelectionModel().getSelectedIndex()).day();show(page);});
        add(row(pick,primary("Prepare draft",()->payAction(Payroll.Action.PREPARE,period,null)),
            action("Open payslip",()->payAction(Payroll.Action.VIEW,period,null))),
            label("Pilot  ·  PHP  ·  Monthly salary ÷ monthly hours × eligible hours. Enter verified deductions manually.","subtle"));
    }
    private void payAction(Payroll.Action type,Event period,Payroll.Slip previous){
        var pass=new PasswordField();
        var box=new VBox(6);
        var inputs=new ArrayList<TextField>();
        if(type==Payroll.Action.PREPARE){
            for(String title:Payroll.INPUTS){
                var field=input(title,inputs.size()<2?"":"0");
                inputs.add(field);box.getChildren().addAll(new Label(title),field);
            }
        }
        if(type==Payroll.Action.APPROVE||type==Payroll.Action.REJECT){
            var note=input("Review note","");
            inputs.add(note);box.getChildren().addAll(new Label("Review note"),note);
        }
        box.getChildren().addAll(new Label("Administrator password"),pass);
        var session=shell.session();
        var id=code;
        class Secure {
            final SaveDialog dialog=new SaveDialog(shell,refresh,type+"  ·  "+name(id)+"  ·  "+period.day(),"Continue",box,this::save);
            void save(){
                var fields=inputs.stream().map(TextField::getText).map(String::strip).toList();
                var secret=pass.getText();pass.clear();dialog.busy();
                shell.work(()->session.payroll(type,period.id(),id,previous==null?0:previous.id(),fields,secret),slip->{
                    dialog.finish();
                    displaySlip(period,slip);
                    if(type==Payroll.Action.EXPORT){
                        var file=destination("Payslip-"+id+"-"+period.day()+"-"+slip.id()+".pdf");
                        if(file!=null){
                            var doc=payslip(slip);
                            shell.work(()->{doc.write(file.toPath(),"PDF");return "Saved payslip.";},shell::success,shell::failure);
                        }
                    }
                },msg->dialog.error(pass,msg));
            }
        }
        var d=new Secure().dialog;d.protect(shell,inputs);d.show();
    }
    private TimeReport payslip(Payroll.Slip slip){
        var rows=new ArrayList<List<String>>();
        for(int i=0;i<Payroll.LABELS.size();i++)rows.add(line(Payroll.LABELS.get(i),slip.values().get(i)));
        rows.add(line("Prepared by",slip.maker()));
        rows.add(line("Reviewed by",slip.reviewer()));
        return new TimeReport("Pilot payslip #"+slip.id()+"   /   "+slip.status(),line("Item","Value"),rows);
    }
    private void displaySlip(Event period,Payroll.Slip slip){
        var doc=payslip(slip);
        body.getChildren().clear();
        var bar=row(action("Hide payslip",()->show("Payroll")));
        if(slip.status().equals("Draft")&&!shell.session().username().equals(slip.maker()))
            bar.getChildren().addAll(primary("Approve",()->payAction(Payroll.Action.APPROVE,period,slip)),action("Reject",()->payAction(Payroll.Action.REJECT,period,slip)));
        if(slip.status().equals("Approved"))bar.getChildren().add(primary("Export PDF",()->payAction(Payroll.Action.EXPORT,period,slip)));
        var details=table(doc.headings());details.getItems().setAll(doc.rows());
        add(label(doc.title(),"title"),label(slip.values().getFirst()+"    ·    Net PHP "+slip.values().getLast(),"h2"),
            bar,label(slip.note(),"subtle"),details);
    }
    private void analytics(){
        add(row(label("Workforce analytics","title"),units()),row(date(from,d->from=d),date(until,d->until=d)));
        if(until.isBefore(from)||!until.isBefore(from.plusDays(366))){add(new Label("Select 1–366 days."));return;}
        var rows=new ArrayList<List<String>>();
        var titles=line("Department","Active","Present","Absent","Leave","Late","Missing","Approved OT");
        var totals=new TreeMap<String,long[]>();
        long all=0,present=0;
        for(var p:employeesForReport()){
            var a=totals.computeIfAbsent(p.department(),k->new long[7]);
            if(p.active())a[0]++;
            for(var d=from;!d.isAfter(until);d=d.plusDays(1)){
                if(data.shift(p.code(),d)==null||d.isAfter(today()))continue;
                var r=data.day(p.code(),d);
                if(r.status().equals("Scheduled"))continue;
                if(r.status().equals("Absent")){a[2]++;all++;}
                else if(r.status().endsWith(" leave"))a[3]++;
                else if(r.incomplete())a[5]++;
                else if(!r.status().equals("Holiday")){a[1]++;present++;all++;}
                if(r.late()>0)a[4]++;
                a[6]+=r.approved();
            }
        }
        totals.forEach((team,a)->rows.add(line(team,""+a[0],""+a[1],""+a[2],""+a[3],""+a[4],""+a[5],duration(a[6]))));
        var grid=table(titles);grid.getItems().setAll(rows);
        var bar=row();
        for(String format:line("CSV","PDF","Print"))bar.getChildren().add(action(format,()->output(format,titles,List.copyOf(grid.getItems()))));
        add(label(all==0?"No completed attendance outcomes":String.format(Locale.ENGLISH,"%.1f%% attendance   ·   %d present   /   %d present or absent",100.0*present/all,present,all),"h2"),
            label("Current teams and active headcount. Other counts are scheduled employee-days. Open shifts and missing punches are excluded from the rate.","subtle"),bar,grid);
    }
    private void reports(){
        var kinds=choice(line("Individual DTR","Daily attendance","Monthly summary","Late and undertime","Absences","Overtime","Missing punches","Shift assignments","Payroll summary"),report);
        kinds.setOnAction(e->{report=kinds.getValue();show(page);});
        add(row(label("Attendance reports","title"),kinds),row(date(from,d->from=d),date(until,d->until=d),report.equals("Individual DTR")?employee():units()));
        if(until.isBefore(from)||!until.isBefore(from.plusDays(366))){add(label("Choose 1–366 days.","error"));return;}
        var rows=new ArrayList<List<String>>();
        boolean aggregate=report.endsWith("summary");
        var titles=aggregate?line("ID","Employee","Regular","Approved OT","Late min","Short min","Absent","Missing"):
            line("ID","Employee","Date","Shift","In","Break out","Break in","Out","Net","Late min","Short min","OT","Status");
        for(var p:report.equals("Individual DTR")?List.of(shell.data().get(code)):employeesForReport()){
            long net=0,extra=0,late=0,early=0,absent=0,missing=0;
            for(var d=from;!d.isAfter(until);d=d.plusDays(1)){
                if(p.start()!=null&&p.start().isAfter(d)&&!data.records.containsKey(p.code()+"/"+d))continue;
                String id=p.code();
                var r=data.day(id,d);
                var a=data.punches(id,d);var shift=data.shift(id,d);
                if(aggregate){
                    if(!r.incomplete()){net+=r.worked()-r.extra();extra+=r.approved();}
                    late+=r.late();early+=r.shortfall();
                    if(r.status().equals("Absent"))absent++;
                    if(r.incomplete())missing++;
                    continue;
                }
                boolean include=switch(report){
                    case "Late and undertime" -> r.late()+r.shortfall()>0;
                    case "Overtime" -> r.extra()>0;
                    case "Absences" -> r.status().equals("Absent");
                    case "Missing punches" -> r.incomplete();
                    case "Shift assignments" -> data.assignments.containsKey(id+"/"+d);
                    default -> true;
                };
                if(include)rows.add(line(id,p.name(),d.toString(),shift==null?"—":shift.name(),a.get(0),a.get(1),a.get(2),a.get(3),
                    duration(r.worked()),""+r.late(),""+r.shortfall(),duration(r.extra()),data.denied(id+"/"+d)?"OT rejected":r.status()));
            }
            if(aggregate)rows.add(line(p.code(),p.name(),duration(net),duration(extra),""+late,""+early,""+absent,""+missing));
        }
        var t=table(titles);t.getItems().setAll(rows);
        var bar=row();
        for(String output:line("CSV","PDF","Print"))bar.getChildren().add(action(output,()->output(output,titles,List.copyOf(t.getItems()))));
        var lock=data.closed.get(from);
        if(report.equals("Payroll summary")&&(lock==null||!lock.end().equals(until))){
            bar.setDisable(true);add(label("Preview only • select a closed period to export.","subtle"));
        }
        add(bar,t,label(rows.size()+" records   ·   "+from+" – "+until,"muted"));
    }
    private List<Employee> employeesForReport(){
        return shell.data().people().stream().filter(p->department.equals(Workspace.ALL)||department.equals(p.department())).toList();
    }
    private void output(String format,List<String> headers,List<List<String>> rows){
        String title=page.equals("Analytics")?"Workforce analytics":report;
        var file=format.equals("Print")?null:destination(title+"-"+from+"."+format.toLowerCase());
        if(file==null&&!format.equals("Print"))return;
        var s=shell.session();var rev=data.revision;
        var doc=new TimeReport(title+"   "+from+" to "+until+"   rev "+rev,headers,rows);
        shell.work(()->{
            s.post(rev,List.of(event(Type.EXPORT,"",from,doc.title(),format,"Authorized")));
            if(file!=null)doc.write(file.toPath(),format);
            return s.load();
        },w->{
            shell.replace(w);show(page);
            if(file==null)doc.print(getScene().getWindow(),shell);
            else shell.success("Exported "+file.getName());
        },shell::failure);
    }
    private java.io.File destination(String title){
        var picker=new FileChooser();picker.setInitialFileName(title);return picker.showSaveDialog(getScene().getWindow());
    }
    private void importFile(boolean holidays){
        var file=new FileChooser().showOpenDialog(getScene().getWindow());if(file==null)return;
        shell.work(()->{
            try{
                require(file.length()<5000000,"Choose a CSV smaller than 5 MB.");
                var lines=java.nio.file.Files.readAllLines(file.toPath());
                require(lines.size()>1,"Include a header and data rows.");
                return lines;
            }catch(java.io.IOException ex){throw new IllegalArgumentException("Use a readable UTF-8 CSV.");}
        },lines->{
            List<String> header;
            try{header=PunchImport.parse(lines.getFirst().replace("\uFEFF",""));}catch(Exception ex){shell.failure("Invalid header.");return;}
            var labels=holidays?line("Date","Holiday"):line("ID","Timestamp","Punch");
            if(header.size()<labels.size()){shell.failure("Expected "+labels);return;}
            body.getChildren().clear();add(label("Import • "+file.getName(),"title"));
            var bar=row();add(bar);
            var mappings=new ArrayList<ComboBox<String>>();
            for(var title:labels){
                var c=choice(header,header.get(mappings.size()));mappings.add(c);bar.getChildren().addAll(new Label(title),c);
            }
            var result=new VBox(10);
            var preview=table(line("Row","Preview"));
            for(int i=1;i<Math.min(13,lines.size());i++)preview.getItems().add(line(""+(i+1),lines.get(i)));
            preview.setPrefHeight(150);add(preview);
            var ids=new HashSet<String>();shell.data().people().stream().filter(Employee::active).forEach(p->ids.add(p.code()));
            mappings.forEach(c->c.setOnAction(e->result.getChildren().clear()));
            add(row(primary("Validate",()->{
                int[] map=mappings.stream().mapToInt(c->c.getSelectionModel().getSelectedIndex()).toArray();
                var check=PunchImport.check(lines,map,data,ids,holidays);
                var issues=table(line("Row / day","Issue","Input"));issues.getItems().setAll(check.issues());
                var save=primary("Import "+check.valid().size()+" valid records",()->post(check.valid(),null,null));
                save.setDisable(check.valid().isEmpty());
                result.getChildren().setAll(label(check.issues().size()+" issues • grouped by employee and work date","section"),row(save,action("Download errors",()->{
                    var target=destination("attendance-errors.csv");
                    if(target!=null)shell.work(()->{new TimeReport("Errors",line("Row","Issue","Input"),check.issues()).write(target.toPath(),"CSV");return "Error list saved.";},shell::success,shell::failure);
                })),issues);
            }),action("Cancel",()->show(page))),result);
        },shell::failure);
    }
    private void admin(){
        add(label("Attendance administration","title"),
            label("Administrator   •   Policies, PINs, scheduling, approvals, close and recovery\nHR officer   •   Time entry, imports, requests and reports\nReviewer   •   Employee directory only. No attendance or exports.","body"),
            label("Attendance backup","h2"),label("Encrypted event snapshot. Verify against this database in an isolated replay. Keep full MariaDB and Windows key backups separately.","subtle"),
            row(primary("Create snapshot",()->backup(false)),action("Verify snapshot",()->backup(true))));
        audit();
    }
    private void backup(boolean verify){
        var target=verify?new FileChooser().showOpenDialog(getScene().getWindow()):destination("attendance-"+today()+".narra");
        if(target==null)return;
        var s=shell.session();
        shell.work(()->{s.snapshot(target.toPath(),verify);return s.load();},w->{shell.replace(w);show(page);shell.success(verify?"Snapshot replay verified.":"Snapshot created.");},shell::failure);
    }
}
