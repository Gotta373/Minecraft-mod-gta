import java.awt.*;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import javax.imageio.ImageIO;

/** Pixel signs and ticket used by the platform and ticket counter. Run from the project root. */
public class TransitIcons {
    static BufferedImage im;
    static Graphics2D g;
    static void rect(int x,int y,int w,int h,int rgb){g.setColor(new Color(rgb));g.fillRect(x,y,w,h);}
    static void start(){im=new BufferedImage(16,16,BufferedImage.TYPE_INT_ARGB);g=im.createGraphics();}
    static void save(String id)throws Exception{g.dispose();ImageIO.write(im,"PNG",Path.of("src/main/resources/assets/maniaccity/textures/"+id+".png").toFile());}
    static void bus(int x,int y){rect(x,y,9,6,0xfff3c6);rect(x+1,y+1,3,2,0x174a61);rect(x+5,y+1,3,2,0x174a61);rect(x+1,y+5,2,2,0x23333e);rect(x+6,y+5,2,2,0x23333e);}
    public static void main(String[] args)throws Exception{
        start();rect(0,0,16,16,0x74828a);rect(1,1,14,12,0x193e68);rect(2,2,12,10,0x24779b);bus(4,4);rect(1,14,14,1,0xf2c252);save("block/bus_stop");
        start();rect(0,0,16,16,0x694e3b);for(int x=1;x<16;x+=4)rect(x,0,1,16,0x57432f);rect(1,2,14,10,0x20495b);rect(2,3,12,8,0xe9c478);rect(4,5,8,1,0x395859);rect(4,7,5,1,0x395859);rect(10,7,2,2,0xb76941);save("block/ticket_desk");
        start();rect(1,3,14,10,0x63563b);rect(1,4,14,8,0xffdfa0);rect(3,5,6,2,0x23657b);rect(3,8,5,1,0x52615a);
        for(int y=4;y<12;y+=2)rect(10,y,1,1,0x9b774d);rect(12,5,1,5,0xa45542);save("item/coach_ticket");
    }
}
