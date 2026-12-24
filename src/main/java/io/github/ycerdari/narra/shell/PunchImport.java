package io.github.ycerdari.narra.shell;

import java.time.*;
import java.util.*;
import io.github.ycerdari.narra.domain.Attendance;
import io.github.ycerdari.narra.domain.Attendance.*;
import static io.github.ycerdari.narra.domain.Attendance.*;

record PunchImport(List<Event> valid,List<List<String>> issues){
    static List<String> parse(String line){
        var cells=new ArrayList<String>();boolean quoted=false;var field=new StringBuilder();
        for(int i=0;i<line.length();i++){
            char c=line.charAt(i);
            if(c=='"'){
                if(quoted&&i+1<line.length()&&line.charAt(i+1)=='"'){field.append(c);i++;}
                else quoted=!quoted;
            }else if(c==','&&!quoted){cells.add(field.toString().strip());field.setLength(0);}
            else field.append(c);
        }
        require(!quoted,"Unclosed quote.");cells.add(field.toString().strip());return cells;
    }
    static PunchImport check(List<String> lines,int[] map,Attendance data,Set<String> active,boolean holidays){
        var issues=new ArrayList<List<String>>();var valid=new ArrayList<Event>();
        var grouped=new LinkedHashMap<String,Event>();
        var bad=new HashSet<String>();
        for(int i=1;i<lines.size();i++){
            String key=null;
            try{
                var cells=parse(lines.get(i));
                if(holidays){
                    var d=LocalDate.parse(cells.get(map[0]));
                    require(!data.locked(d)&&!cells.get(map[1]).isBlank()&&!data.holidays.containsKey(d)&&bad.add(d.toString()),"Existing, locked or blank holiday.");
                    valid.add(event(Type.HOLIDAY,"",d,cells.get(map[1])));continue;
                }
                var code=cells.get(map[0]);require(active.contains(code),"Unknown or inactive ID.");
                var stamp=LocalDateTime.parse(cells.get(map[1]).replace(' ','T'));
                var day=stamp.toLocalDate();int index=List.of("IN","BREAK_OUT","BREAK_IN","OUT").indexOf(cells.get(map[2]).toUpperCase(Locale.ROOT));
                require(index>=0,"Unknown punch type.");
                var previous=data.shift(code,day.minusDays(1));
                if(index!=0&&previous!=null&&previous.night()&&stamp.toLocalTime().isBefore(previous.start())&&
                    (stamp.toLocalTime().compareTo(previous.end())<=0||grouped.containsKey(code+"/"+day.minusDays(1))&&!grouped.containsKey(code+"/"+day))) day=day.minusDays(1);
                key=code+"/"+day;
                require(!data.locked(day)&&!data.records.containsKey(key),"Locked or already recorded.");
                require(!data.leave.containsKey(key)&&!data.leavePending(key),"Resolve leave before importing punches.");
                require(!stamp.isAfter(LocalDateTime.now(MANILA)),"Future punch.");
                var a=new ArrayList<>(grouped.containsKey(key)?grouped.get(key).fields():EMPTY);
                require(a.get(index).isBlank(),"Duplicate punch.");
                a.set(index,stamp.toLocalTime().withNano(0).withSecond(0).toString());
                grouped.put(key,new Event(0,Type.IMPORT,code,day,a,"",""));
            }catch(Exception ex){
                if(key!=null)bad.add(key);
                issues.add(List.of(""+(i+1),ex instanceof IllegalArgumentException?ex.getMessage():"Invalid date, timestamp or column",lines.get(i)));
            }
        }
        for(var e:grouped.values()){
            try{
                require(!bad.contains(e.key()),"Related row failed validation.");
                require(!calculate(data.shift(e.code(),e.day()),data.policy(e.day()),e.fields(),false).incomplete(),"Incomplete punch set.");
                var values=new ArrayList<>(e.fields());values.add("CSV");
                valid.add(new Event(0,Type.IMPORT,e.code(),e.day(),values,"",""));
            }catch(IllegalArgumentException ex){issues.add(List.of(e.key(),ex.getMessage(),String.join(" ",e.fields())));}
        }
        return new PunchImport(valid,issues);
    }
}
