package io.github.ycerdari.narra.domain;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record Entry(String code, Kind kind, String slot, int edition, List<String> fields,
                    LocalDate expires, boolean archived, String by) {
    public enum Kind {
        Personal(false,"First name","Middle name","Last name","Suffix","Preferred name","Birth date (YYYY-MM-DD)","Citizenship","Work phone"),
        Addresses(false,"Residential address","Permanent address (blank if same)"),
        Contact(true,"Contact name","Relationship","Phone"),
        Employment(true,"Employer","Position","Start (YYYY-MM-DD)","End (blank if current)"),
        Education(true,"Qualification or certificate","Institution","Year"),
        Document(true,"Document title","Category","Status (Pending or Approved)","File type"),
        Pay(false,"Monthly basic salary (PHP)","Pay frequency","SSS","TIN","PhilHealth","Pag-IBIG");
        public final boolean many;
        public final List<String> labels;
        Kind(boolean many,String... labels){this.many=many;this.labels=List.of(labels);}
    }
    public Entry { fields=List.copyOf(fields); }
    public static Entry fresh(String code,Kind k){
        return new Entry(code,k,k.many?UUID.randomUUID().toString():"primary",0,List.of(),null,false,"");
    }
    public String field(int n){return fields.size()>n?fields.get(n):"";}
    public Entry revise(List<String> values,LocalDate expiry,boolean archive){
        return new Entry(code,kind,slot,edition,values,expiry,archive,by);
    }
    public void validate(){
        if(fields.size()!=kind.labels.size() || fields.stream().anyMatch(s->s.length()>240||s.chars().anyMatch(Character::isISOControl)))
            throw new IllegalArgumentException("Use up to 240 printable characters per field.");
        for(int i=0;i<fields.size();i++){
            if(!field(i).isBlank() || kind==Kind.Personal&&i!=0&&i!=2 || kind==Kind.Addresses&&i==1 ||
               kind==Kind.Employment&&i==3 || kind==Kind.Pay&&i>=2) continue;
            throw new IllegalArgumentException("Enter "+kind.labels.get(i)+".");
        }
        try {
            switch(kind){
                case Personal -> {
                    if(!field(5).isEmpty() && LocalDate.parse(field(5)).isAfter(LocalDate.now()))
                        throw new IllegalArgumentException("Birth date cannot be in the future.");
                    if(!field(7).isEmpty()) phone(field(7));
                }
                case Contact -> phone(field(2));
                case Employment -> {
                    var start=LocalDate.parse(field(2));
                    if(!field(3).isEmpty() && start.isAfter(LocalDate.parse(field(3))))
                        throw new IllegalArgumentException("End date precedes start date.");
                }
                case Education -> {
                    if(!field(2).matches("[1-2][0-9]{3}")) throw new IllegalArgumentException("Enter a four-digit year.");
                }
                case Document -> {
                    if(!field(2).matches("Pending|Approved")||!field(3).matches("PDF|PNG|JPEG"))
                        throw new IllegalArgumentException("Select a PDF, PNG or JPEG and use Pending or Approved.");
                }
                case Pay -> {
                    if(!field(0).matches("[0-9]{1,10}([.][0-9]{1,2})?")) throw new IllegalArgumentException("Enter salary in pesos without commas.");
                    String[] formats={"[0-9]{10}","[0-9]{9}([0-9]{3})?","[0-9]{12}","[0-9]{12}"};
                    for(int i=2;i<6;i++) if(!field(i).isEmpty()&&!field(i).replace("-","").matches(formats[i-2]))
                        throw new IllegalArgumentException("Check "+kind.labels.get(i)+" digits.");
                }
                default -> {}
            }
        } catch(java.time.DateTimeException ex){throw new IllegalArgumentException("Use a valid date in YYYY-MM-DD format.");}
    }
    private static void phone(String s){
        if(!s.matches("[+0-9 ()-]{7,32}")||s.replaceAll("[^0-9]","").length()<7)
            throw new IllegalArgumentException("Enter a valid phone number.");
    }
}
