package io.github.ycerdari.narra.pilot;

import java.io.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.sql.*;
import java.util.*;
import static io.github.ycerdari.narra.domain.Attendance.require;

/** Fixed Narra V7 schema, in dependency order. No DROP, USE, or writes to a live DB. */
public final class Recovery {
    private static final String CONTEXT="Narra V7 SQL backup";
    private static final int LIMIT=64*1024*1024;
    private static final List<String> TABLES=List.of("flyway_schema_history","roles","users","user_roles",
        "audit_events","departments","positions","id_counters","employees","emergency_contacts",
        "employment_history","file_entries","file_key_check","attendance_revision","attendance_events",
        "clock_credentials","payroll_slips");
    private Recovery(){}
    static void create(Connection db,Path target)throws SQLException{
        byte[] marker=Database.one(db,"SELECT marker FROM file_key_check WHERE id=1",r->r.getBytes(1));
        if(marker!=null)Vault.transform(false,"Narra file key",marker);
        var text=new StringBuilder("-- Narra V7 • empty recovery schema only\nSET NAMES utf8mb4;\n");
        try(var s=db.createStatement()){
            for(String table:TABLES){
                try(var ddl=s.executeQuery("SHOW CREATE TABLE `"+table+"`")){
                    ddl.next();text.append(ddl.getString(2)).append(";\n");
                }
                try(var rows=s.executeQuery("SELECT * FROM `"+table+"`")){
                    var meta=rows.getMetaData();
                    while(rows.next()){
                        text.append("INSERT INTO `").append(table).append("` VALUES (");
                        for(int i=1;i<=meta.getColumnCount();i++){
                            if(i>1)text.append(',');
                            Object value=rows.getObject(i);
                            if(value==null){text.append("NULL");continue;}
                            switch(meta.getColumnType(i)){
                                case Types.TIMESTAMP -> text.append("'").append(rows.getObject(i,java.time.LocalDateTime.class)
                                    .format(java.time.format.DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm:ss.SSSSSS",Locale.ROOT))).append("'");
                                case Types.BIT,Types.BOOLEAN -> text.append(rows.getBoolean(i)?1:0);
                                case Types.TINYINT,Types.INTEGER,Types.SMALLINT,Types.BIGINT -> text.append(rows.getLong(i));
                                case Types.BINARY,Types.VARBINARY,Types.LONGVARBINARY,Types.BLOB ->
                                    text.append("X'").append(HexFormat.of().formatHex(rows.getBytes(i))).append("'");
                                default -> text.append("CONVERT(X'").append(HexFormat.of().formatHex(rows.getString(i).getBytes(StandardCharsets.UTF_8))).append("' USING utf8mb4)");
                            }
                        }
                        text.append(");\n");
                        require(text.length()<LIMIT-1024,"Pilot backup exceeds 64 MiB. Use a full MariaDB dump.");
                    }
                }
            }
        }
        var sealed=Vault.transform(true,CONTEXT,text.toString().getBytes(StandardCharsets.UTF_8));
        write(target,sealed);
    }
    private static void write(Path path,byte[] bytes){
        try{Files.write(path,bytes,StandardOpenOption.CREATE_NEW);}
        catch(IOException ex){throw new IllegalStateException("Select a new writable file. Existing files are never replaced.");}
    }
    public static void recover(Path archive,Path output){
        try{
            require(Files.size(archive)>=28&&Files.size(archive)<=LIMIT,"Invalid archive size.");
            byte[] sql=Vault.transform(false,CONTEXT,Files.readAllBytes(archive));
            if(output!=null)write(output,sql);
        }catch(IOException ex){throw new IllegalStateException("Unable to read the archive.");}
    }
}
