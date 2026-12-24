package io.github.ycerdari.narra.shell;

import org.junit.jupiter.api.Test;
import java.util.*;
import java.nio.file.Files;
import io.github.ycerdari.narra.domain.Attendance;
import static io.github.ycerdari.narra.domain.Attendance.*;
import static org.junit.jupiter.api.Assertions.*;

class PunchImportTest {
    @Test void checksNightRowsAndRejectsDuplicateDays(){
        var d=today().minusDays(5);
        var state=new Attendance(1,List.of(event(Type.ASSIGN,"0023",d,"Night")));
        var rows=List.of("id,stamp,type","0023,"+d+" 22:00,IN","0023,"+d.plusDays(1)+" 07:00,OUT",
            "0024,"+d+" 08:00,IN","0024,"+d+" 08:00,IN","invalid,date,OUT");
        var result=PunchImport.check(rows,new int[]{0,1,2},state,Set.of("0023","0024"),false);
        assertEquals(1,result.valid().size());assertEquals(d,result.valid().getFirst().day());
        assertFalse(result.issues().isEmpty());
    }
    @Test void reportOutput(@org.junit.jupiter.api.io.TempDir java.nio.file.Path dir)throws Exception{
        var report=new TimeReport("DTR",List.of("ID","Employee"),List.of(List.of("0023","=example")));
        assertTrue(report.csv().contains("'=example"));
        var target=dir.resolve("report.pdf");report.write(target,"PDF");
        assertTrue(Files.size(target)>100);
    }
}
