package io.github.ycerdari.narra.people;

import java.io.*;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import javafx.scene.image.Image;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.rendering.PDFRenderer;

final class Media {
    static byte[] read(File file){
        try(var in=new BufferedInputStream(new FileInputStream(file))){
            var data=in.readNBytes(5000001);
            if(data.length>5000000) throw new IllegalArgumentException("Choose a file up to 5 MB.");
            return data;
        } catch(IOException ex){throw new IllegalArgumentException("Cannot read this file.");}
    }

    static BufferedImage image(byte[] data){
        try(var input=new javax.imageio.stream.MemoryCacheImageInputStream(new ByteArrayInputStream(data))){
            var reader=ImageIO.getImageReaders(input).next();
            try {
                reader.setInput(input);
                if(!reader.getFormatName().toLowerCase().matches("jpeg|png")||
                   (long)reader.getWidth(0)*reader.getHeight(0)>16000000) throw new IOException();
                return reader.read(0);
            } finally {reader.dispose();}
        } catch(Exception e){throw new IllegalArgumentException("Choose a valid PNG or JPEG up to 16 megapixels.");}
    }

    static byte[] png(BufferedImage image){
        try(var out=new ByteArrayOutputStream()){
            ImageIO.write(image,"png",out);
            return out.toByteArray();
        } catch(IOException e){throw new IllegalStateException("Could not prepare image.");}
    }

    static byte[] crop(BufferedImage source,double x,double y,double zoom){
        int side=Math.max(1,(int)(Math.min(source.getWidth(),source.getHeight())/zoom));
        int left=(int)((source.getWidth()-side)*x),top=(int)((source.getHeight()-side)*y);
        var target=new BufferedImage(256,256,BufferedImage.TYPE_INT_RGB);
        var g=target.createGraphics();
        try {
            g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION,java.awt.RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.drawImage(source,0,0,256,256,left,top,left+side,top+side,null);
        } finally {g.dispose();}
        return png(target);
    }

    record Page(Image image,int pages){}
    static Page preview(byte[] data,int page){
        if(data.length>5&&new String(data,0,5,java.nio.charset.StandardCharsets.US_ASCII).equals("%PDF-")){
            try(var pdf=Loader.loadPDF(data)){
                var box=pdf.getPage(page).getCropBox();
                float scale=1300f/Math.max(box.getWidth(),box.getHeight());
                if(!Float.isFinite(scale)||scale<=0) throw new IOException();
                var result=new PDFRenderer(pdf).renderImage(page,scale);
                return new Page(new Image(new ByteArrayInputStream(png(result))),pdf.getNumberOfPages());
            } catch(Exception ex){throw new IllegalArgumentException("Choose a readable, unencrypted PDF.");}
        }
        image(data);
        return new Page(new Image(new ByteArrayInputStream(data),1200,1200,true,true),1);
    }
}
