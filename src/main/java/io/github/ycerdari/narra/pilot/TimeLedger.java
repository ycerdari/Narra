package io.github.ycerdari.narra.pilot;

import io.github.ycerdari.narra.domain.Attendance;
import io.github.ycerdari.narra.domain.Attendance.*;
import java.sql.*;
import java.time.*;
import java.util.*;
import static io.github.ycerdari.narra.domain.Attendance.*;
import static io.github.ycerdari.narra.pilot.Database.*;

/** Caller holds the authenticated session row. Serialize the short local pilot transactions. */
final class TimeLedger {
    private final Connection db;
    private final long actor;
    private final String user;
    private final boolean admin;
    final Attendance state;
    final Set<String> employees;
    TimeLedger(Connection db,long actor,String user,boolean admin,long expected) throws SQLException {
        this.db=db;this.actor=actor;this.user=user;this.admin=admin;
        long revision=one(db,"SELECT revision FROM attendance_revision WHERE id=1 FOR UPDATE",r->r.getLong(1));
        require(expected<0||expected==revision,"Attendance changed. Refresh before saving.");
        employees=new HashSet<>(query(db,"SELECT code FROM employees WHERE active=1",r->r.getString(1)));
        state=read(db,revision);
    }
    static Attendance read(Connection db,long revision) throws SQLException {
        return new Attendance(revision,query(db,"""
            SELECT a.id,a.event_kind,COALESCE(a.employee_code,''),a.work_day,a.details,u.username,a.recorded
            FROM attendance_events a JOIN users u ON u.id=a.actor_id ORDER BY a.id
            """,r->new Event(r.getLong(1),Type.valueOf(r.getString(2)),r.getString(3),r.getObject(4,LocalDate.class),
                List.of(r.getString(5).split("\t",-1)),r.getString(6),r.getString(7))));
    }
    void append(Event e) throws SQLException {
        require(e.fields().stream().allMatch(s->s.length()<=500&&s.chars().noneMatch(Character::isISOControl)),"Use short single-line values.");
        update(db,"INSERT INTO attendance_events(event_kind,employee_code,work_day,details,actor_id) VALUES(?,?,?,?,?)",
            e.type().name(),e.code().isEmpty()?null:e.code(),e.day(),String.join("\t",e.fields()),actor);
        long id=one(db,"SELECT LAST_INSERT_ID()",r->r.getLong(1));
        state.apply(new Event(id,e.type(),e.code(),e.day(),e.fields(),user,""));
        update(db,"UPDATE attendance_revision SET revision=revision+1 WHERE id=1");
    }
    void change(Event e) throws SQLException {
        String code=e.code();
        LocalDate day=e.day();
        var type=e.type();
        var shift=state.shift(code,day);
        if(!admin&&!Set.of(Type.LEAVE,Type.CANCEL_LEAVE,Type.ENTRY,Type.IMPORT,Type.CORRECTION,Type.OVERTIME,Type.EXPORT).contains(type))
            throw new SecurityException("Administrator access required.");
        if(Set.of(Type.LEAVE,Type.CANCEL_LEAVE,Type.ASSIGN,Type.ENTRY,Type.IMPORT,Type.CORRECTION,Type.OVERTIME).contains(type)){
            require(employees.contains(code),"Choose an active employee.");
            require(!state.locked(day),"Period locked. Request reopening first.");
        }
        switch(type){
            case CREDIT -> {
                require(employees.contains(code)&&LEAVE_TYPES.contains(e.f(0))&&!e.f(0).equals("Unpaid")
                    &&number(e.f(1))>0&&number(e.f(1))<=366&&!e.f(2).isBlank(),"Choose an employee, paid category, 1–366 days and a reason.");
                require(state.balance(code,day.getYear(),e.f(0))+number(e.f(1))<=366,"Annual balance exceeds 366 days.");
            }
            case LEAVE,CANCEL_LEAVE -> {
                checkPending(e);
                require(!e.f(1).isBlank(),"Give a short reason without medical details.");
                if(type==Type.LEAVE) {
                    require(shift!=null&&!state.holidays.containsKey(day)&&!state.records.containsKey(e.key())&&!state.leave.containsKey(e.key())
                        &&LEAVE_TYPES.contains(e.f(0)),"Choose an assigned workday without punches, holiday or leave.");
                    long reserved=state.pending.values().stream().filter(q->q.type()==Type.LEAVE&&q.code().equals(code)
                        &&q.day().getYear()==day.getYear()&&q.f(0).equals(e.f(0))).count();
                    require(e.f(0).equals("Unpaid")||state.balance(code,day.getYear(),e.f(0))>reserved,"Insufficient available leave credits.");
                } else require(state.leave.containsKey(e.key()),"No approved leave to cancel.");
            }
            case PIN,PUNCH -> throw new SecurityException("Use the kiosk controls.");
            case SHIFT -> require(!e.f(0).isBlank(),"Enter a name.");
            case POLICY -> {
                require(state.closed.values().stream().noneMatch(p->!p.end().isBefore(day)),"Policy would affect a locked period.");
                require(state.records.values().stream().noneMatch(p->!p.day().isBefore(day)),"Set a policy date after recorded work.");
            }
            case HOLIDAY -> require(state.leave.values().stream().noneMatch(l->l.day().equals(day))
                &&state.pending.values().stream().noneMatch(l->l.type()==Type.LEAVE&&l.day().equals(day))&&!state.locked(day)&&!e.f(0).isBlank(),"Check holiday name and period.");
            case ASSIGN -> {
                require(!state.leave.containsKey(e.key())&&!state.leavePending(e.key()),"Resolve leave before changing shifts.");
                var next=state.shifts.get(e.f(0));
                require(next!=null||e.f(0).equals("Rest"),"Unknown shift.");
                var old=state.assignments.get(e.key());
                require(old==null||old.f(0).equals("Rest")&&next!=null||day.isAfter(today())&&e.fields().size()>1&&e.f(1).equals("Replace"),
                    "Existing assignment on "+day+". Review the rotation.");
                require(!state.records.containsKey(e.key())||old==null&&next!=null,"Recorded work already exists.");
                if(state.records.containsKey(e.key()))calculate(next,state.policy(day),state.punches(code,day),false);
                if(next!=null){
                    var before=state.shift(code,day.minusDays(1));
                    var after=state.shift(code,day.plusDays(1));
                    require((before==null||!before.finish(day.minusDays(1)).isAfter(day.atTime(next.start())))&&
                        (after==null||!next.finish(day).isAfter(day.plusDays(1).atTime(after.start()))),"Overlapping shifts on "+day);
                }
            }
            case ENTRY,IMPORT,CORRECTION -> {
                require(!state.leave.containsKey(e.key())&&!state.leavePending(e.key()),"Resolve leave before recording work.");
                require(!day.isAfter(today()),"Future punches are not allowed.");
                require(!state.assignments.containsKey(e.key())||shift!=null,"Assign a working shift before entering rest-day work.");
                require(!e.f(4).isBlank(),"Enter a reason or source.");
                boolean correction=type==Type.CORRECTION;
                require(state.records.containsKey(e.key())==correction,"Duplicate entry or missing original. Review punches.");
                var result=calculate(shift,state.policy(day),e.fields(),false);
                var now=LocalDateTime.now(MANILA);
                var first=time(e.f(0));
                for(String value:e.fields().subList(0,4)){
                    if(value.isBlank())continue;
                    var at=time(value);
                    var stamp=day.atTime(at);
                    if(shift!=null&&shift.night()&&(at.isBefore(first)||first.isBefore(shift.start().minusHours(12))&&shift.start().getHour()>=12))stamp=stamp.plusDays(1);
                    require(!stamp.isAfter(now),"Future punches are not allowed.");
                }
                if(correction) {
                    require(!result.incomplete(),"Complete the corrected times.");
                    checkPending(e);
                }
            }
            case OVERTIME -> {
                checkPending(e);
                var r=state.day(code,day);
                require(r.extra()>r.approved()&&!e.f(0).isBlank(),"No pending overtime or missing reason.");
            }
            case CLOSE -> {
                require(!e.end().isBefore(day)&&!e.end().isAfter(today())&&e.end().isBefore(day.plusDays(366)),"Check closing dates.");
                require(state.pending.values().stream().noneMatch(q->e.covers(q.day())),"Resolve pending requests first.");
                boolean found=state.leave.values().stream().anyMatch(l->e.covers(l.day()));
                for(var d=day;!d.isAfter(e.end());d=d.plusDays(1)){
                    require(!state.locked(d),"Periods overlap.");
                    for(var a:state.assignments.values()) if(a.day().equals(d)&&!a.f(0).equals("Rest"))
                        require(!state.day(a.code(),d).status().equals("Scheduled"),"A shift is still scheduled.");
                    for(var p:state.records.values()) if(p.day().equals(d)){
                        found=true;
                        var r=state.day(p.code(),d);
                        require(!r.incomplete()&&state.shift(p.code(),d)!=null&&(r.approved()==r.extra()||state.denied(p.key())),
                            "Review missing shifts, punches or overtime for "+p.code()+" on "+d);
                    }
                }
                require(found,"No punches in this period.");
            }
            case REOPEN -> {
                checkPending(e);
                require(state.closed.containsKey(day)&&!e.f(0).isBlank(),"Choose a closed period and enter a reason.");
            }
            case APPROVE,REJECT -> {
                var q=state.pending.get(Long.valueOf(e.f(0)));
                require(q!=null&&!q.actor().equals(user),"A different administrator must review this request.");
                require(q.key().equals(e.key()),"Review the original request and date.");
                require(type==Type.APPROVE||!e.f(1).isBlank(),"Enter a rejection reason.");
                if(q.type()!=Type.REOPEN)require(!state.locked(q.day()),"Period is locked.");
            }
            case BACKUP,VERIFY,EXPORT -> {}
        }
        append(e);
    }
    private void checkPending(Event e){
        require(state.pending.values().stream().noneMatch(q->q.key().equals(e.key())),"Resolve the existing request first.");
    }
    void pin(String code,String pin)throws SQLException{
        require(admin&&employees.contains(code)&&pin.matches("[0-9]{6,12}"),"Use 6–12 digits and an active employee.");
        byte[] salt=Passwords.salt();
        update(db,"""
            INSERT INTO clock_credentials(employee_code,salt,verifier) VALUES(?,?,?)
            ON DUPLICATE KEY UPDATE salt=VALUES(salt),verifier=VALUES(verifier),failures=0,blocked_until=NULL
            """,code,salt,Passwords.derive(pin,salt,Passwords.ROUNDS));
        append(event(Type.PIN,code,today(),"PIN changed"));
    }
    String punch(String code,String pin,int index,LocalDateTime now)throws SQLException{
        var matches=query(db,"SELECT salt,verifier FROM clock_credentials WHERE employee_code=? AND (blocked_until IS NULL OR blocked_until<=CURRENT_TIMESTAMP) FOR UPDATE",
            r->Passwords.matches(pin,r.getBytes(1),Passwords.ROUNDS,r.getBytes(2)),code);
        if(!employees.contains(code)||!matches.contains(true)){
            update(db,"UPDATE clock_credentials SET blocked_until=IF(failures>=4,CURRENT_TIMESTAMP+INTERVAL 5 MINUTE,NULL),failures=IF(failures>=4,0,failures+1) WHERE employee_code=? AND (blocked_until IS NULL OR blocked_until<=CURRENT_TIMESTAMP)",code);
            audit(db,actor,"Clock verification",null,false);
            db.commit();
            throw new SecurityException("Check employee ID and PIN or try again later.");
        }
        update(db,"UPDATE clock_credentials SET failures=0,blocked_until=NULL WHERE employee_code=?",code);
        var date=now.toLocalDate();
        var prior=state.shift(code,date.minusDays(1));
        if(prior!=null&&prior.night()){
            var previous=state.punches(code,date.minusDays(1));
            boolean open=!previous.get(0).isBlank()&&previous.get(3).isBlank();
            var next=state.shift(code,date);
            boolean beforeNext=next==null||now.toLocalTime().isBefore(next.start());
            if(open&&index!=0&&state.punches(code,date).get(0).isBlank()
                ||index==0&&beforeNext&&now.toLocalTime().isBefore(prior.end()))date=date.minusDays(1);
        }
        require(!state.leave.containsKey(code+"/"+date)&&!state.locked(date)&&state.shift(code,date)!=null,"No open shift assigned. Contact HR.");
        var times=new ArrayList<>(state.punches(code,date));
        require(index>=0&&index<4&&times.get(index).isEmpty()&&times.get(3).isEmpty()
            &&(index==0||!times.get(0).isEmpty())&&(index!=2||!times.get(1).isEmpty())
            &&(index!=3||times.get(1).isEmpty()==times.get(2).isEmpty()),"Duplicate or out-of-order punch.");
        String stamp=now.toLocalTime().withNano(0).withSecond(0).toString();
        times.set(index,stamp);
        calculate(state.shift(code,date),state.policy(date),times,false);
        String key=code+"/"+date;
        require(state.pending.values().stream().noneMatch(q->q.key().equals(key)),"Correction pending. Contact HR.");
        times.add("Kiosk");
        append(new Event(0,Type.PUNCH,code,date,times,"",""));
        return List.of("Clocked in","Break started","Break ended","Clocked out").get(index)+" at "+stamp;
    }
}
