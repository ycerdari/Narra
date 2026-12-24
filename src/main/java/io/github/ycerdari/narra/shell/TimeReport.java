package io.github.ycerdari.narra.shell;

import javafx.stage.Window;
import java.nio.file.*;
import java.util.*;
import java.io.*;
import org.apache.pdfbox.pdmodel.*;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.printing.PDFPageable;
import java.awt.print.PrinterJob;
import static io.github.ycerdari.narra.shell.DirectoryReport.*;

record TimeReport(String title,List<String> headings,List<List<String>> rows){
    String csv(){
        var result=new StringBuilder();
        for(var row:java.util.stream.Stream.concat(java.util.stream.Stream.of(headings),rows.stream()).toList())
            result.append(String.join(",",row.stream().map(DirectoryReport::quote).toList())).append("\r\n");
        return result.toString();
    }
    void write(Path file,String format){
        try{
            if(format.equals("CSV"))Files.writeString(file,csv(),StandardOpenOption.CREATE_NEW);
            else try(var doc=pdf();var out=Files.newOutputStream(file,StandardOpenOption.CREATE_NEW)){doc.save(out);}
        }catch(IOException ex){throw new IllegalStateException("Choose a new writable filename.");}
    }
    private PDDocument pdf()throws IOException{
        var doc=new PDDocument();
        try{
            var font=font(doc);int n=0;
            float step=786f/headings.size();
            do{
                var p=new PDPage(new PDRectangle(842,595));doc.addPage(p);
                try(var out=new PDPageContentStream(doc,p)){
                    out.setNonStrokingColor(0f,.31f,.22f);
                    text(out,font,15,24,560,"Narra    /    "+title);
                    for(int i=0;i<headings.size();i++)text(out,font,8,24+step*i,530,headings.get(i));
                    out.setNonStrokingColor(.08f,.16f,.13f);
                    float y=509;
                    while(n<rows.size()){
                        var cells=new ArrayList<List<String>>();int height=1;
                        for(var cell:rows.get(n)){
                            var lines=wrap(cell,font,step-5);
                            cells.add(lines);height=Math.max(height,lines.size());
                        }
                        if(y-height*11<42&&y<509)break;
                        for(int i=0;i<cells.size();i++)for(int j=0;j<cells.get(i).size();j++)
                            text(out,font,8,24+i*step,y-j*11,cells.get(i).get(j));
                        y-=height*11+6;n++;
                    }
                    text(out,font,8,24,22,"Luntian Studio    /    Page "+doc.getNumberOfPages()+"    •    Prepared by ____________     Reviewed by ____________");
                }
            }while(n<rows.size());
            return doc;
        }catch(IOException|RuntimeException ex){doc.close();throw ex;}
    }
    void print(Window window,ShellController shell){
        shell.work(()->{
            try(var doc=pdf()){
                var printer=PrinterJob.getPrinterJob();
                printer.setPageable(new PDFPageable(doc));
                if(!printer.printDialog())return "Print cancelled.";
                printer.print();return "Sent to printer.";
            }catch(Exception ex){throw new IllegalStateException("Printing unavailable. Export PDF instead.");}
        },shell::message,shell::failure);
    }
}
