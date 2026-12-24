package io.github.ycerdari.narra.domain;

import java.time.*;
import java.util.*;
import static java.time.temporal.ChronoUnit.MINUTES;

/** Local civil times. A work day always starts on the scheduled start date. */
public final class Attendance {
    public static final ZoneId MANILA=ZoneId.of("Asia/Manila");
    public static LocalDate today(){return LocalDate.now(MANILA);}
    public enum Type { CREDIT, LEAVE, CANCEL_LEAVE, SHIFT, ASSIGN, POLICY, HOLIDAY, ENTRY, IMPORT, PUNCH, CORRECTION, OVERTIME,
        APPROVE, REJECT, CLOSE, REOPEN, EXPORT, PIN, BACKUP, VERIFY }
    public record Event(long id,Type type,String code,LocalDate day,List<String> fields,String actor,String at){
        public Event {fields=List.copyOf(fields);}
        public String f(int i){return fields.get(i);}
        public LocalDate end(){return LocalDate.parse(f(0));}
        public boolean covers(LocalDate date){return !day.isAfter(date)&&!end().isBefore(date);}
        public String key(){return code+"/"+day;}
    }
    public static Event event(Type type,String code,LocalDate date,String... fields){
        return new Event(0,type,code,date,List.of(fields),"","");
    }
    public record Shift(String name,LocalTime start,LocalTime end,int meal,boolean flexible){
        public Shift{
            require(!name.isBlank()&&name.length()<=48&&!name.equalsIgnoreCase("Rest"),"Choose a shift name.");
            require(!start.equals(end)&&meal>=0&&meal<Math.floorMod(MINUTES.between(start,end),1440),"Check shift length and break.");
        }
        public long span(){return Math.floorMod(MINUTES.between(start,end),1440);}
        public boolean night(){return end.isBefore(start);}
        public LocalDateTime finish(LocalDate d){return d.atTime(start).plusMinutes(span());}
        public String toString(){return name+"   "+start+" – "+end+(night()?" +1 day":"");}
    }
    public record Policy(int grace,int standard,boolean planned,boolean approval,int rounding){
        public Policy{
            require(grace>=0&&grace<=120&&standard>0&&standard<=1440&&List.of(1,5,10,15).contains(rounding),"Check policy minutes.");
        }
    }
    public record Result(String status,long gross,long meal,long worked,long late,long shortfall,long extra,long approved){
        public boolean incomplete(){return worked<0;}
    }
    public static void require(boolean ok,String message){if(!ok) throw new IllegalArgumentException(message);}
    public static String duration(long m){return m<0?"—":m/60+"h "+String.format(Locale.ROOT,"%02d",m%60)+"m";}
    public static LocalTime time(String s){
        try{return LocalTime.parse(s).withSecond(0).withNano(0);}
        catch(DateTimeException ex){throw new IllegalArgumentException("Use valid 24-hour times such as 08:30.");}
    }
    public static int number(String s){
        try{return Integer.parseInt(s);}
        catch(NumberFormatException e){throw new IllegalArgumentException("Enter whole minutes.");}
    }
    public static final List<String> EMPTY=List.of("","","","");
    public static Result calculate(Shift shift,Policy policy,List<String> times,boolean approved){
        String first=times.get(0),out=times.get(3);
        require(!first.isBlank(),"Clock-in is required.");
        LocalTime in=time(first);
        boolean night=shift!=null&&shift.night();
        long offset=shift==null?0:MINUTES.between(shift.start,in);
        if(night&&offset< -720) offset+=1440;
        long[] points=new long[4];
        long prior=0;
        for(int i=1;i<4;i++){
            if(times.get(i).isEmpty()) continue;
            long diff=MINUTES.between(in,time(times.get(i)));
            if(night&&diff<0)diff+=1440;
            require(diff>prior&&diff<1440,"Duplicate or out-of-order punch. Check the assigned overnight shift.");
            points[i]=prior=diff;
        }
        require(times.get(2).isEmpty()||!times.get(1).isEmpty(),"Enter break start first.");
        long late=shift==null||shift.flexible||offset<=policy.grace?0:offset;
        if(out.isBlank()||times.get(1).isEmpty()!=times.get(2).isEmpty())
            return new Result("Incomplete",0,0,-1,late,0,0,0);
        long meal=policy.planned&&shift!=null?shift.meal:points[2]-points[1];
        require(meal<points[3],"Break must be shorter than the work interval.");
        long worked=Math.round((points[3]-meal)/(double)policy.rounding)*policy.rounding;
        long target=shift==null||shift.flexible?policy.standard:shift.span()-shift.meal;
        long shortfall=shift==null?0:Math.max(0,shift.flexible?target-worked:shift.span()-offset-points[3]);
        long extra=Math.max(0,worked-target);
        String status=shift==null?"Unassigned":late>0?"Late":shortfall>0?"Undertime":extra>0?"Overtime":"Present";
        return new Result(status,points[3],meal,worked,late,shortfall,extra,approved||!policy.approval?extra:0);
    }

    public final List<Event> events;
    public final long revision;
    public final Map<String,Shift> shifts=new LinkedHashMap<>();
    public final Map<String,Event> assignments=new HashMap<>(), records=new HashMap<>();
    public final Map<LocalDate,String> holidays=new TreeMap<>();
    public final Map<LocalDate,Event> closed=new TreeMap<>();
    public final Map<Long,Event> pending=new LinkedHashMap<>();
    public final Set<String> pins=new HashSet<>();
    private final Map<String,Shift> roster=new HashMap<>();
    private final Set<String> denied=new HashSet<>();
    private final Map<LocalDate,Long> reopened=new HashMap<>();
    public boolean superseded(Event e){
        return e.type==Type.EXPORT && e.f(0).startsWith("Payroll summary") && reopened.getOrDefault(e.day,0L)>e.id;
    }
    public boolean denied(String key){return denied.contains(key);}
    private final Set<String> approved=new HashSet<>();
    private final TreeMap<LocalDate,Policy> policies=new TreeMap<>();
    public Attendance(long revision,List<Event> events){
        this.revision=revision;
        this.events=List.copyOf(events);
        for(String[] row:new String[][]{{"Regular","08:00","17:00"},{"Morning","06:00","15:00"},{"Midshift","13:00","22:00"},{"Night","22:00","07:00"},{"Flexible","08:00","17:00"}})
            shifts.put(row[0],new Shift(row[0],time(row[1]),time(row[2]),60,row[0].equals("Flexible")));
        policies.put(LocalDate.MIN,new Policy(0,480,false,true,1));
        events.forEach(this::apply);
    }
    public static final List<String> LEAVE_TYPES=List.of("Vacation","Sick","Personal","Unpaid");
    public final Map<String,Event> leave=new HashMap<>();
    private final Map<String,Integer> credits=new HashMap<>();
    public int balance(String code,int year,String kind){
        return credits.getOrDefault(code+"/"+year+"/"+kind,0);
    }
    private void adjust(Event e,int days){
        if(!e.f(0).equals("Unpaid"))credits.merge(e.code+"/"+e.day.getYear()+"/"+e.f(0),days,Integer::sum);
    }
    public boolean leavePending(String key){
        return pending.values().stream().anyMatch(q->q.type==Type.LEAVE&&q.key().equals(key));
    }
    public void apply(Event e){
        switch(e.type){
            case SHIFT -> shifts.put(e.f(0),new Shift(e.f(0),time(e.f(1)),time(e.f(2)),number(e.f(3)),Boolean.parseBoolean(e.f(4))));
            case POLICY -> policies.put(e.day,new Policy(number(e.f(0)),number(e.f(1)),Boolean.parseBoolean(e.f(2)),Boolean.parseBoolean(e.f(3)),number(e.f(4))));
            case ASSIGN -> {assignments.put(e.key(),e);roster.put(e.key(),shifts.get(e.f(0)));}
            case HOLIDAY -> holidays.put(e.day,e.f(0));
            case ENTRY,IMPORT,PUNCH -> {records.put(e.key(),e);approved.remove(e.key());denied.remove(e.key());}
            case CREDIT -> adjust(e,number(e.f(1)));
            case LEAVE,CANCEL_LEAVE,CORRECTION,OVERTIME,REOPEN -> pending.put(e.id,e);
            case REJECT -> {
                var request=pending.remove(Long.valueOf(e.f(0)));
                if(request.type==Type.OVERTIME)denied.add(request.key());
            }
            case APPROVE -> {
                Event request=pending.remove(Long.valueOf(e.f(0)));
                switch(request.type){
                    case LEAVE -> {leave.put(request.key(),request);adjust(request,-1);}
                    case CANCEL_LEAVE -> adjust(leave.remove(request.key()),1);
                    case CORRECTION -> {records.put(request.key(),request);approved.remove(request.key());denied.remove(request.key());}
                    case OVERTIME -> {approved.add(request.key());denied.remove(request.key());}
                    case REOPEN -> {closed.remove(request.day);reopened.put(request.day,e.id);}
                    default -> throw new IllegalStateException();
                }
            }
            case CLOSE -> closed.put(e.day,e);
            case PIN -> pins.add(e.code);
            default -> {}
        }
    }
    public Policy policy(LocalDate date){return policies.floorEntry(date).getValue();}
    public boolean locked(LocalDate d){return closed.values().stream().anyMatch(e->e.covers(d));}
    public Shift shift(String code,LocalDate d){return roster.get(code+"/"+d);}
    public List<String> punches(String code,LocalDate d){
        var e=records.get(code+"/"+d);
        return e==null?EMPTY:e.fields.subList(0,4);
    }
    public Result day(String code,LocalDate d){
        var key=code+"/"+d;
        Shift shift=roster.get(key);
        if(!records.containsKey(key)){
            String status=leave.containsKey(key)?leave.get(key).f(0)+" leave":holidays.containsKey(d)?"Holiday":shift==null?(assignments.containsKey(key)?"Rest":"Unassigned"):
                shift.finish(d).isBefore(LocalDateTime.now(MANILA))?"Absent":"Scheduled";
            return new Result(status,0,0,0,0,0,0,0);
        }
        var p=punches(code,d);
        var r=calculate(shift,policy(d),p,approved.contains(key));
        if(r.incomplete()&&shift!=null&&shift.finish(d).isAfter(LocalDateTime.now(MANILA))&&p.get(3).isBlank())
            return new Result(!p.get(1).isEmpty()&&p.get(2).isEmpty()?"On break":"Working",0,0,-1,r.late,0,0,0);
        return r;
    }
}
