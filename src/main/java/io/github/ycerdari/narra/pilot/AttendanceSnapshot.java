package io.github.ycerdari.narra.pilot;

import java.io.*;
import java.nio.file.*;
import java.time.LocalDate;
import java.util.*;
import io.github.ycerdari.narra.domain.Attendance;
import io.github.ycerdari.narra.domain.Attendance.*;

final class AttendanceSnapshot {
    static void process(Path path,boolean verify,Attendance state){
        String context="Narra attendance snapshot 1";
        try{
            if(verify){
                var bytes=Vault.transform(false,context,Files.readAllBytes(path));
                try(var in=new DataInputStream(new ByteArrayInputStream(bytes))){
                    int size=in.readInt();
                    Attendance.require(size>=0&&size<=state.events.size(),"Snapshot does not match this database.");
                    var restored=new ArrayList<Event>();
                    for(int i=0;i<size;i++){
                        restored.add(new Event(in.readLong(),Type.valueOf(in.readUTF()),in.readUTF(),LocalDate.parse(in.readUTF()),
                            List.of(in.readUTF().split("\t",-1)),in.readUTF(),in.readUTF()));
                    }
                    var replay=new Attendance(size,restored);
                    Attendance.require(in.available()==0&&replay.events.equals(state.events.subList(0,size)),"Snapshot history differs.");
                }
            }else{
                var buffer=new ByteArrayOutputStream();
                try(var out=new DataOutputStream(buffer)){
                    out.writeInt(state.events.size());
                    for(var e:state.events){
                        out.writeLong(e.id());out.writeUTF(e.type().name());out.writeUTF(e.code());out.writeUTF(e.day().toString());
                        out.writeUTF(String.join("\t",e.fields()));out.writeUTF(e.actor());out.writeUTF(e.at());
                    }
                }
                Files.write(path,Vault.transform(true,context,buffer.toByteArray()),StandardOpenOption.CREATE_NEW);
            }
        }catch(IOException ex){throw new IllegalStateException("Check snapshot path. Choose a new filename when creating a backup.");}
    }
}
