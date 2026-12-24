package io.github.ycerdari.narra.domain;

import java.math.*;
import java.time.LocalDate;
import java.util.*;
import static io.github.ycerdari.narra.domain.Attendance.*;

/** Pilot calculation. Monthly hours and deductions are employer inputs, not statutory defaults. */
public final class Payroll {
    private Payroll(){}
    public enum Action { PREPARE, VIEW, APPROVE, REJECT, EXPORT }
    public record Slip(long id,String status,String maker,String reviewer,String note,List<String> values){
        public Slip { values=List.copyOf(values); }
    }
    public static final List<String> INPUTS=List.of("Monthly hours","OT multiplier","Allowances","SSS","PhilHealth","Pag-IBIG","Withholding tax","Other deductions");
    public static final List<String> LABELS=List.of("Employee","ID","Period","Monthly salary","Monthly hours","OT multiplier","Regular minutes","Paid leave minutes","Approved OT minutes","Regular pay","Leave pay","Overtime pay","Allowances","Gross pay","SSS","PhilHealth","Pag-IBIG","Withholding tax","Other deductions","Total deductions","Net pay (PHP)");
    private static BigDecimal amount(String value){
        require(value.matches("[0-9]{1,10}([.][0-9]{1,2})?"),"Enter non-negative numbers with at most two decimal places.");
        return new BigDecimal(value);
    }
    private static BigDecimal pay(BigDecimal salary,BigDecimal hours,long minutes,BigDecimal factor){
        return salary.multiply(BigDecimal.valueOf(minutes)).multiply(factor)
            .divide(hours.multiply(BigDecimal.valueOf(60)),2,RoundingMode.HALF_UP);
    }
    public static List<String> calculate(Attendance book,Event period,String code,String name,String monthly,List<String> inputs){
        require(inputs.size()==INPUTS.size(),"Complete all payroll fields.");
        var salary=amount(monthly);
        var values=inputs.stream().map(Payroll::amount).toList();
        var hours=values.get(0);
        var factor=values.get(1);
        require(salary.signum()>0&&hours.signum()>0&&hours.doubleValue()<=744&&factor.compareTo(BigDecimal.ONE)>=0&&factor.doubleValue()<=10,
            "Check salary, monthly hours and overtime multiplier (1–10).");
        long regular=0,paid=0,ot=0;
        boolean assigned=false;
        for(LocalDate day=period.day();!day.isAfter(period.end());day=day.plusDays(1)){
            var shift=book.shift(code,day);
            if(shift==null)continue;
            assigned=true;
            var result=book.day(code,day);
            require(!result.incomplete(),"Resolve incomplete time records.");
            regular+=result.worked()-result.extra();
            ot+=result.approved();
            var leave=book.leave.get(code+"/"+day);
            if(leave!=null&&!leave.f(0).equals("Unpaid"))paid+=shift.span()-shift.meal();
        }
        require(assigned,"No scheduled work for this employee.");
        var base=pay(salary,hours,regular,BigDecimal.ONE);
        var vacation=pay(salary,hours,paid,BigDecimal.ONE);
        var extra=pay(salary,hours,ot,factor);
        var gross=base.add(vacation).add(extra).add(values.get(2));
        var deductions=values.subList(3,8).stream().reduce(BigDecimal.ZERO,BigDecimal::add).setScale(2);
        var net=gross.subtract(deductions);
        require(net.signum()>=0,"Deductions exceed gross pay.");
        return List.of(name,code,period.day()+" – "+period.end(),monthly,hours.toPlainString(),factor.toPlainString(),
            ""+regular,""+paid,""+ot,base.toPlainString(),vacation.toPlainString(),extra.toPlainString(),inputs.get(2),
            gross.toPlainString(),inputs.get(3),inputs.get(4),inputs.get(5),inputs.get(6),inputs.get(7),deductions.toPlainString(),net.toPlainString());
    }
}
