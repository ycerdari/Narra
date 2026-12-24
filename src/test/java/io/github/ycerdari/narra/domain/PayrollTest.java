package io.github.ycerdari.narra.domain;

import org.junit.jupiter.api.Test;
import java.util.*;
import java.time.LocalDate;
import static io.github.ycerdari.narra.domain.Attendance.*;
import static org.junit.jupiter.api.Assertions.*;

class PayrollTest {
    final LocalDate date=LocalDate.of(2025,6,2);
    final Event close=event(Type.CLOSE,"",date,date.toString());
    final List<String> inputs=List.of("160","1.25","150","10","20","30","40","0");
    final Attendance book=new Attendance(0,List.of(event(Type.ASSIGN,"A",date,"Regular")));
    List<String> slip(){
        return Payroll.calculate(book,close,"A","Test","16000",inputs);
    }
    @Test void overtimeCountsOnlyAfterIndependentReview(){
        book.apply(event(Type.ENTRY,"A",date,"08:00","12:00","13:00","18:00","test"));
        assertEquals("850.00",slip().getLast());
        book.apply(event(Type.OVERTIME,"A",date,"Review"));
        book.apply(event(Type.APPROVE,"A",date,"0","Approved"));
        assertEquals("975.00",slip().getLast());
        assertEquals(Payroll.LABELS.size(),slip().size());
    }
    @Test void unpaidLeaveDoesNotAddHours(){
        book.apply(event(Type.LEAVE,"A",date,"Unpaid","Personal"));
        book.apply(event(Type.APPROVE,"A",date,"0","Approved"));
        assertEquals("50.00",slip().getLast());
    }
    @Test void blocksExcessDeductionsAndBadDivisors(){
        for(String hours:List.of("0","160","-5","NaN")){
            var request=List.of(hours,"1.25","0","0","0","0","50","0");
            assertThrows(IllegalArgumentException.class,()->Payroll.calculate(book,close,"A","Test","16000",request));
        }
    }
    @Test void missingShiftIsNotZeroPay(){
        assertThrows(IllegalArgumentException.class,()->Payroll.calculate(book,close,"X","Test","16000",inputs));
    }
}
