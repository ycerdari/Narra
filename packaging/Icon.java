import java.awt.image.BufferedImage;
import java.nio.*;
import java.nio.file.*;
import javax.imageio.ImageIO;
import java.io.*;
class Icon {
    public static void main(String[] args) throws Exception {
        var mark=ImageIO.read(new File(args[0])).getSubimage(214,339,220,222);
        int[] sizes={16,24,32,48,64,128,256};
        var file=ByteBuffer.allocate(1024*1024).order(ByteOrder.LITTLE_ENDIAN);
        file.putShort((short)0).putShort((short)1).putShort((short)sizes.length);
        int offset=6+16*sizes.length;
        for(int size:sizes){
            var img=new BufferedImage(size,size,BufferedImage.TYPE_INT_ARGB);
            var g=img.createGraphics();
            g.drawImage(mark.getScaledInstance(size,size,java.awt.Image.SCALE_SMOOTH),0,0,null);
            g.dispose();
            var png=new ByteArrayOutputStream();
            ImageIO.write(img,"png",png);
            file.put((byte)size).put((byte)size).putShort((short)0).putShort((short)1).putShort((short)32);
            file.putInt(png.size()).putInt(offset);
            file.put(offset,png.toByteArray());
            offset+=png.size();
        }
        Files.write(Path.of(args[1]),java.util.Arrays.copyOf(file.array(),offset));
    }
}
