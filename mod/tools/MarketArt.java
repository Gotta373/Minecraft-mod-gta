import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;

/** Run `java tools/MarketArt.java` from the project. All MCB designs are fictional pixel art. */
class MarketArt {
    static final Path ROOT=Path.of("src/main/resources/assets/maniaccity");
    static BufferedImage img;static Graphics2D g;
    static void canvas(){if(g!=null)g.dispose();img=new BufferedImage(32,32,BufferedImage.TYPE_INT_ARGB);g=img.createGraphics();}
    static void ink(int c){g.setColor(new Color(c));}
    static void rect(int x,int y,int w,int h,int c){ink(c);g.fillRect(x,y,w,h);}
    static void line(int x,int y,int u,int v,int c){ink(c);g.drawLine(x,y,u,v);}
    static void save(String name)throws Exception{ImageIO.write(img,"PNG",ROOT.resolve("textures/"+name+".png").toFile());}
    static void json(String path,String text)throws Exception{Files.writeString(ROOT.resolve(path+".json"),text+"\n");}
    static final String[] DIGITS={"111101101101111","010110010010111","111001111100111","","","111100111001111"};
    static void digit(int x,int y,char c,int col){String glyph=DIGITS[c-'0'];for(int j=0;j<15;j++)if(glyph.charAt(j)=='1')rect(x+j%3,y+j/3,1,1,col);}
    static void notes(String id,String number,boolean cents,int dark,int light,int mid)throws Exception{
        canvas();rect(1,8,30,16,0x393936);rect(2,9,28,14,light);rect(3,10,26,12,mid);rect(4,11,24,10,light);
        for(int x=4;x<28;x+=3){rect(x,10,1,2,dark);rect(31-x,20,1,2,dark);}
        // Small seal with an arched bridge and skyline; the value is hand-lettered.
        ink(mid);g.fillOval(4,11,10,10);line(5,18,12,18,dark);rect(6,14,2,4,dark);rect(9,13,2,5,dark);rect(11,15,1,3,dark);
        int x=16;for(char c:number.toCharArray()){digit(x,13,c,dark);x+=4;}
        if(cents){line(x,15,x+2,15,dark);line(x,16,x,17,dark);line(x,17,x+2,17,dark);rect(x+1,14,1,5,mid);}
        line(16,19,25,19,mid);rect(26,19,1,1,dark);
        save("item/"+id);
        // One missed stitch, no new colour, legend or tooltip. Same alpha and silhouette in the inventory and in hand.
        rect(26,19,1,1,light);save("item/"+id+"_b");
        String stem="maniaccity:item/"+id;
        json("models/item/"+id,"{\"parent\":\"minecraft:item/generated\",\"textures\":{\"layer0\":\""+stem+"\"},\"overrides\":[{\"predicate\":{\"maniaccity:print\":1},\"model\":\""+stem+"_b\"}]}");
        json("models/item/"+id+"_b","{\"parent\":\"minecraft:item/generated\",\"textures\":{\"layer0\":\""+stem+"_b\"}}");
    }
    public static void main(String[] args)throws Exception{
        notes("note_10c","10",true,0x674233,0xf3d9ba,0xba9573);notes("note_50c","50",true,0x394b69,0xd8e4f5,0x8da4c5);
        notes("note_1","1",false,0x355948,0xd9ecd3,0x88b89b);notes("banknote","5",false,0x4d3d62,0xe9dcee,0xaf97b8);
        notes("note_10","10",false,0x654334,0xf1dfb8,0xcca365);notes("note_20","20",false,0x28575c,0xd1eae4,0x85b7bc);
        canvas();int edge=0x422d27,red=0xab4d38,accent=0xd98155;
        rect(5,10,23,18,edge);rect(7,7,18,22,edge);rect(12,4,12,4,edge);rect(11,6,3,4,edge);rect(22,6,3,4,edge);
        rect(13,5,10,1,0xba7050);rect(15,7,6,2,0xd09169);rect(6,11,20,16,red);rect(8,9,16,18,red);
        rect(8,7,5,3,0x6c7573);rect(7,6,5,2,0xbcc2ad);line(8,12,23,12,accent);line(9,14,22,25,edge);
        line(22,14,9,25,edge);line(9,13,22,24,accent);line(22,13,9,24,accent);rect(14,17,5,4,red);save("item/fuel_can");
        json("models/item/fuel_can","{\"parent\":\"minecraft:item/generated\",\"textures\":{\"layer0\":\"maniaccity:item/fuel_can\"}}");
        canvas();rect(0,0,32,32,0x283b41);rect(1,1,30,30,0x55666a);rect(2,2,28,28,0x425457);rect(3,2,4,28,0x4c6062);
        for(int y=23;y<29;y+=2)rect(20,y,8,1,0x293b41);save("block/atm_side");
        rect(2,2,28,28,0x253b40);rect(3,3,26,2,0x65d5b4);rect(5,7,20,11,0x142329);rect(6,8,18,9,0x367480);
        rect(7,9,11,1,0xbaf9d7);rect(7,11,6,1,0x83d6c4);rect(7,14,13,1,0x82bec0);
        for(int y=8;y<17;y+=3)rect(26,y,2,2,0xa0b3ad);rect(4,19,24,2,0x152b32);
        rect(5,22,12,5,0x8a9895);for(int x=6;x<16;x+=3)for(int y=22;y<27;y+=2)rect(x,y,2,1,0x394a4e);
        rect(20,23,7,1,0x9ae5ad);rect(6,29,20,1,0x12252b);save("block/atm_front");
        json("models/block/atm","{\"parent\":\"minecraft:block/orientable\",\"textures\":{\"front\":\"maniaccity:block/atm_front\",\"side\":\"maniaccity:block/atm_side\",\"top\":\"maniaccity:block/atm_side\"}}");
        json("models/item/atm","{\"parent\":\"maniaccity:block/atm\"}");
        json("blockstates/atm","{\"variants\":{\"facing=north\":{\"model\":\"maniaccity:block/atm\"},\"facing=east\":{\"model\":\"maniaccity:block/atm\",\"y\":90},\"facing=south\":{\"model\":\"maniaccity:block/atm\",\"y\":180},\"facing=west\":{\"model\":\"maniaccity:block/atm\",\"y\":270}}}");
        g.dispose();
    }
}
