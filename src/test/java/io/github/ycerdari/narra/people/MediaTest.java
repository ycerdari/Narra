package io.github.ycerdari.narra.people;

import java.awt.image.BufferedImage;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MediaTest {
    @Test void cropUsesSelectedEdge(){
        var image=new BufferedImage(300,100,BufferedImage.TYPE_INT_RGB);
        for(int x=200;x<300;x++) for(int y=0;y<100;y++) image.setRGB(x,y,0xff0000);
        var photo=Media.image(Media.crop(image,1,.5,1));
        assertEquals(256,photo.getWidth());
        assertEquals(0xffff0000,photo.getRGB(128,128));
        assertThrows(IllegalArgumentException.class,()->Media.image(new byte[4]));
    }
}
