package io.github.ycerdari.narra.domain;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static io.github.ycerdari.narra.domain.Attendance.*;
import java.util.List;
import java.time.LocalDate;

class AttendanceTest {
    private final Attendance book=new Attendance(0,List.of());
    private final Policy actual=book.policy(today());
    @Test void showsBreakLatenessAndUndertime(){
        var r=calculate(book.shifts.get("Regular"),actual,List.of("08:23","12:00","13:00","16:45"),false);
        assertEquals(442,r.worked());assertEquals(23,r.late());assertEquals(15,r.shortfall());
    }
    @Test void midnightAndBreak(){
        var shift=book.shifts.get("Night");
        var punches=List.of("22:00","02:00","03:00","08:00");
        var r=calculate(shift,actual,punches,false);
        assertEquals(540,r.worked());assertEquals(60,r.extra());assertEquals(0,r.approved());
        assertEquals(60,calculate(shift,actual,punches,true).approved());
        assertThrows(IllegalArgumentException.class,()->calculate(book.shifts.get("Regular"),actual,punches,false));
    }
    @Test void graceRoundingAndRest(){
        var p=new Policy(5,480,true,false,15);
        var r=calculate(book.shifts.get("Regular"),p,List.of("08:04","","","17:00"),false);
        assertEquals(480,r.worked());assertEquals(0,r.late());
        var d=LocalDate.of(2025,1,1);
        book.apply(event(Type.ASSIGN,"X",d,"Rest"));
        assertEquals("Rest",book.day("X",d).status());
        book.apply(event(Type.HOLIDAY,"",d,"Company holiday"));
        assertEquals("Holiday",book.day("X",d).status());
    }
}
