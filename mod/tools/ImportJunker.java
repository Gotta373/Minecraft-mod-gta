import com.google.gson.*;
import org.joml.Matrix4d;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.geom.AffineTransform;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.List;

/** Run from the project root: java -cp <gson + joml> tools/ImportJunker.java tools/models/realistic_junker_car.bbmodel */
public class ImportJunker {
    static final List<String> WHEELS=List.of("wheel_fl","wheel_fr","wheel_rl","wheel_rr");
    static final String[] SIDES={"north","south","east","west","up","down"};
    static final int[][] CORNERS={{3,2,0,1},{6,7,5,4},{7,3,1,5},{2,6,4,0},{2,3,7,6},{4,5,1,0}};
    static final Path ASSETS=Path.of("src/main/resources/assets/maniaccity");
    final Map<String,JsonObject> elements=new HashMap<>();
    final JsonArray cubes=new JsonArray();
    final Vector3d[] wheels=new Vector3d[4];
    final List<Face> faces=new ArrayList<>();
    int w,h;
    record Face(Vector3d[] p, double[] uv, double depth, double shade, boolean glass) {}
    static final Vector3d VIEW=new Vector3d(-.88,.46,-.61).normalize();
    static final Vector3d RIGHT=new Vector3d(VIEW.z,0,-VIEW.x).normalize(), UP=VIEW.cross(RIGHT,new Vector3d());

    static Vector3d v(JsonObject j,String key) {
        var a=j.getAsJsonArray(key);
        return a==null ? new Vector3d() : new Vector3d(a.get(0).getAsDouble(),a.get(1).getAsDouble(),a.get(2).getAsDouble());
    }
    static JsonArray arr(double... xs) {
        var a=new JsonArray();
        for (double x:xs) a.add(Math.rint(x*1e6)/1e6);
        return a;
    }
    static JsonArray arr(Vector3d v) { return arr(v.x,v.y,v.z); }
    static Quaterniond q(JsonObject j) {
        var r=v(j,"rotation").mul(Math.PI/180);
        return new Quaterniond().rotationZYX(r.z,r.y,r.x);
    }
    void visit(JsonElement node, Matrix4d parent, String group) {
        if (!node.isJsonPrimitive()) {
            var g=node.getAsJsonObject(); var o=v(g,"origin"); String name=g.get("name").getAsString();
            var m=new Matrix4d(parent).translate(o).rotate(q(g)).translate(-o.x,-o.y,-o.z);
            for (int i=0;i<4;i++) if (name.equals(WHEELS.get(i)+"_spin")) {
                group=WHEELS.get(i); wheels[i]=m.transformPosition(new Vector3d(o));
            }
            for (var child:g.getAsJsonArray("children")) visit(child,m,group);
            return;
        }
        var e=Objects.requireNonNull(elements.remove(node.getAsString()));
        String name=e.get("name").getAsString();
        boolean glass=name.endsWith("_glass") || name.equals("windshield") || name.equals("rear_window");
        var origin=v(e,"origin"); var o=parent.transformPosition(new Vector3d(origin));
        var offset=o.sub(origin,new Vector3d());
        var f=v(e,"from").add(offset); var to=v(e,"to").add(offset);
        var rot=parent.getNormalizedRotation(new Quaterniond()).mul(q(e));
        var cube=new JsonObject(); cube.addProperty("p",glass?"glass":group);
        cube.addProperty("e",name.equals("headlight_l_bezel")||name.startsWith("taillight_")?1:0);
        cube.add("f",arr(f)); cube.add("to",arr(to)); cube.add("o",arr(o));
        cube.add("r",arr(rot.getEulerAnglesZYX(new Vector3d()).mul(180/Math.PI)));
        var corners=new Vector3d[8];
        for (int i=0;i<8;i++) corners[i]=rot.transform(new Vector3d((i&1)==0?f.x:to.x,(i&2)==0?f.y:to.y,(i&4)==0?f.z:to.z).sub(o)).add(o);
        var uvs=new JsonObject();
        for (int s=0;s<6;s++) {
            var face=e.getAsJsonObject("faces").getAsJsonObject(SIDES[s]);
            if (face==null || face.get("texture").isJsonNull()) continue;
            if (face.has("rotation") && face.get("rotation").getAsInt()!=0) throw new IllegalArgumentException("rotated UV: "+name);
            var raw=face.getAsJsonArray("uv");
            double[] uv=new double[4];
            for(int i=0;i<4;i++) uv[i]=raw.get(i).getAsDouble();
            uvs.add(SIDES[s],arr(uv[0]/w,uv[1]/h,uv[2]/w,uv[3]/h));
            Vector3d[] p=new Vector3d[4];
            double depth=0;
            for (int i=0;i<4;i++) { p[i]=corners[CORNERS[s][i]]; depth+=p[i].dot(VIEW)/4; }
            var normal=rot.transform(switch(s) {
                case 0->new Vector3d(0,0,-1); case 1->new Vector3d(0,0,1); case 2->new Vector3d(1,0,0);
                case 3->new Vector3d(-1,0,0); case 4->new Vector3d(0,1,0); default->new Vector3d(0,-1,0);
            });
            if(normal.dot(VIEW)>0) faces.add(new Face(p,uv,depth,.67+.3*Math.max(0,normal.dot(new Vector3d(-.42,.8,-.43))),glass));
        }
        cube.add("uv",uvs); cubes.add(cube);
    }

    /** Orthographic inventory sprite from the same geometry and atlas. */
    BufferedImage sprite(BufferedImage atlas,int size) {
        double x0=1e5,y0=1e5,x1=-1e5,y1=-1e5;
        for(var face:faces) for(var p:face.p) {
            double x=p.dot(RIGHT),y=-p.dot(UP);
            x0=Math.min(x0,x); x1=Math.max(x1,x); y0=Math.min(y0,y); y1=Math.max(y1,y);
        }
        int hi=size*3; double scale=hi*.94/Math.max(x1-x0,y1-y0);
        var img=new BufferedImage(hi,hi,BufferedImage.TYPE_INT_ARGB); var g=img.createGraphics();
        faces.sort(Comparator.comparingDouble(Face::depth));
        for(var face:faces) {
            double[] x=new double[4],y=new double[4],uv=face.uv;
            var path=new Path2D.Double();
            for(int i=0;i<4;i++) {
                x[i]=hi*.5+(face.p[i].dot(RIGHT)-(x0+x1)*.5)*scale;
                y[i]=hi*.5+(-face.p[i].dot(UP)-(y0+y1)*.5)*scale;
                if (i==0) path.moveTo(x[i],y[i]); else path.lineTo(x[i],y[i]);
            }
            path.closePath(); g.setClip(path);
            var tx=new AffineTransform((x[1]-x[0])/(uv[2]-uv[0]),(y[1]-y[0])/(uv[2]-uv[0]),
                (x[3]-x[0])/(uv[3]-uv[1]),(y[3]-y[0])/(uv[3]-uv[1]),x[0],y[0]); tx.translate(-uv[0],-uv[1]);
            g.setComposite(AlphaComposite.SrcOver.derive(face.glass?.64f:1f)); g.drawImage(atlas,tx,null);
            g.setColor(new Color(0,0,0,(int)((1-face.shade)*255))); g.fill(path);
        }
        g.dispose(); var out=new BufferedImage(size,size,BufferedImage.TYPE_INT_ARGB); g=out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.drawImage(img,0,0,size,size,null); g.dispose(); return out;
    }
    void run(Path src) throws Exception {
        var root=JsonParser.parseString(Files.readString(src)).getAsJsonObject();
        w=root.getAsJsonObject("resolution").get("width").getAsInt(); h=root.getAsJsonObject("resolution").get("height").getAsInt();
        for(var item:root.getAsJsonArray("elements")) { var e=item.getAsJsonObject(); elements.put(e.get("uuid").getAsString(),e); }
        for(var group:root.getAsJsonArray("outliner")) visit(group,new Matrix4d(),"body");
        if(!elements.isEmpty()) throw new IllegalArgumentException("unassigned cubes");
        var json=new JsonObject(); var axes=new JsonArray(); for(var p:wheels) axes.add(arr(Objects.requireNonNull(p)));
        json.add("wheels",axes); json.addProperty("authoredWheelPivots",true); json.add("cubes",cubes);
        var tex=root.getAsJsonArray("textures").get(0).getAsJsonObject().get("source").getAsString();
        var png=Base64.getDecoder().decode(tex.substring(tex.indexOf(',')+1)); var atlas=ImageIO.read(new ByteArrayInputStream(png));
        if (atlas.getWidth()!=w || atlas.getHeight()!=h) throw new IllegalArgumentException("atlas dimensions");
        Files.writeString(ASSETS.resolve("models/bbcar/realistic_junker.json"),json.toString());
        Files.write(ASSETS.resolve("textures/entity/car/bb_realistic_junker.png"),png);
        ImageIO.write(sprite(atlas,64),"PNG",ASSETS.resolve("textures/item/car_scrap_buggy.png").toFile());
        System.out.println(cubes.size()+" cubes; wheel pivots "+axes+"; "+w+"x"+h+" atlas");
    }
    public static void main(String[] args) throws Exception { new ImportJunker().run(Path.of(args[0])); }
}
