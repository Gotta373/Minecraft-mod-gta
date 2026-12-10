import com.google.gson.*;
import java.nio.file.*;
import java.util.*;

/** java -cp <gson.jar> tools/ImportBuses.java <directory containing the three .bbmodel.txt files> */
public class ImportBuses {
    static final Path ASSETS=Path.of("src/main/resources/assets/maniaccity");
    static final Gson G=new Gson();
    static final String[] W={"wheel_fl","wheel_fr","wheel_rl","wheel_rr"};
    static JsonArray arr(double... v){JsonArray a=new JsonArray();for(double n:v)a.add(n);return a;}
    static void groups(JsonObject g,Map<String,JsonObject> out){
        out.put(g.get("name").getAsString(),g);
        for(var c:g.getAsJsonArray("children")) if(c.isJsonObject())groups(c.getAsJsonObject(),out);
    }
    public static void main(String[] args)throws Exception {
        for(String id:List.of("old_90s_rusty_bus","modern_city_bus","luxury_electric_bus")){
            var m=JsonParser.parseString(Files.readString(Path.of(args[0],id+".bbmodel.txt"))).getAsJsonObject();
            var tex=m.getAsJsonArray("textures").get(0).getAsJsonObject();
            var atlas=javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(Base64.getDecoder().decode(tex.get("source").getAsString().split(",",2)[1])));
            Map<String,JsonObject> bones=new HashMap<>();groups(m.getAsJsonArray("outliner").get(0).getAsJsonObject(),bones);
            var mesh=new JsonObject();var wheels=new JsonArray();for(var w:W)wheels.add(bones.get(w+"_spin").get("origin"));
            mesh.add("wheels",wheels);mesh.addProperty("authoredWheelPivots",true);
            var doors=new JsonArray();
            for(String name:List.of("door_front_l","door_front_r","door_mid_l","door_mid_r")){
                var bone=bones.get(name);var d=new JsonObject();d.add("pivot",bone.get("origin"));
                for(var anim:m.getAsJsonArray("animations"))if(anim.getAsJsonObject().get("name").getAsString().equals("open_doors")){
                    var animator=anim.getAsJsonObject().getAsJsonObject("animators").getAsJsonObject(bone.get("uuid").getAsString());
                    var frames=animator.getAsJsonArray("keyframes");var last=frames.get(frames.size()-1).getAsJsonObject();
                    var v=last.getAsJsonArray("data_points").get(0).getAsJsonObject();
                    d.add(last.get("channel").getAsString(),arr(v.get("x").getAsDouble(),v.get("y").getAsDouble(),v.get("z").getAsDouble()));
                }
                doors.add(d);
            }
            mesh.add("doors",doors);
            var cubes=new JsonArray();var seats=new JsonArray();var panels=new JsonArray();JsonArray driver=null;
            for(var el:m.getAsJsonArray("elements")){
                var e=el.getAsJsonObject();String n=e.get("name").getAsString();var c=new JsonObject();
                var f=e.getAsJsonArray("from");var t=e.getAsJsonArray("to");
                boolean side=n.equals("side_route_sign");
                if(side||n.equals("front_led_housing")||n.equals("front_brow_90s")){
                    // Erase the printed route from the face itself, including when viewed obliquely.
                    var uv=e.getAsJsonObject("faces").getAsJsonObject(side?"east":"north").getAsJsonArray("uv");
                    var res=m.getAsJsonObject("resolution");int w=res.get("width").getAsInt(),h=res.get("height").getAsInt();
                    int x0=uv.get(0).getAsInt()*atlas.getWidth()/w,y0=uv.get(1).getAsInt()*atlas.getHeight()/h;
                    int x1=uv.get(2).getAsInt()*atlas.getWidth()/w,y1=uv.get(3).getAsInt()*atlas.getHeight()/h;
                    var pen=atlas.createGraphics();pen.setColor(new java.awt.Color(18,23,19));
                    pen.fillRect(x0-1,y0-1,x1-x0+2,y1-y0+2);pen.dispose();
                    int axis=side?2:0;var panel=new JsonObject();
                    panel.add("at",arr(side?-t.get(0).getAsDouble()/16-.006:0,
                        (t.get(1).getAsDouble()+f.get(1).getAsDouble())/32,
                        side?-(t.get(2).getAsDouble()+f.get(2).getAsDouble())/32:-f.get(2).getAsDouble()/16+.006));
                    panel.addProperty("width",(t.get(axis).getAsDouble()-f.get(axis).getAsDouble())/16);
                    panel.addProperty("yaw",side?-90:0);panels.add(panel);
                }
                String part=n.startsWith("win")||n.equals("rear_window")?"glass":"body";
                for(var w:W)if(n.startsWith(w))part=w;
                if(n.startsWith("door_"))part=n.substring(0,n.lastIndexOf('_'))+(n.endsWith("_glass")?"_glass":"");
                c.addProperty("p",part);c.addProperty("e",n.contains("light")||n.contains("display")?1:0);
                c.add("f",f);c.add("to",t);c.add("o",e.has("origin")?e.get("origin"):arr(0,0,0));
                c.add("r",e.has("rotation")?e.get("rotation"):arr(0,0,0));var uv=new JsonObject();
                for(var face:e.getAsJsonObject("faces").entrySet()){
                    var u=face.getValue().getAsJsonObject().getAsJsonArray("uv").deepCopy();
                    for(int j=0;j<4;j++)u.set(j,new JsonPrimitive(u.get(j).getAsDouble()/m.getAsJsonObject("resolution").get(j%2==0?"width":"height").getAsDouble()));
                    uv.add(face.getKey(),u);
                }
                c.add("uv",uv);cubes.add(c);
                var seat=arr(-(f.get(0).getAsDouble()+t.get(0).getAsDouble())/2,t.get(1).getAsDouble(),-(f.get(2).getAsDouble()+t.get(2).getAsDouble())/2);
                if(n.equals("driver_seat_b"))driver=seat;
                if(n.matches("seat_[lr]_b_\\d+"))seats.add(seat);
            }
            if(driver==null||seats.size()<10)throw new IllegalArgumentException(id+": seats");
            var cabin=new JsonArray();cabin.add(driver);seats.forEach(cabin::add);
            Path data=Path.of("src/main/resources/data/maniaccity/transit");Files.createDirectories(data);
            Files.writeString(data.resolve(id+".json"),G.toJson(cabin));
            mesh.add("cubes",cubes);
            if(panels.size()!=2)throw new IllegalArgumentException(id+": missing route display");
            mesh.add("routePanels",panels);
            javax.imageio.ImageIO.write(atlas,"PNG",ASSETS.resolve("textures/entity/car/bb_"+id+".png").toFile());
            Files.writeString(ASSETS.resolve("models/bbcar/"+id+".json"),G.toJson(mesh));
            System.out.println(id+": "+cubes.size()+" cubes, "+seats.size()+" window seats");
        }
    }
}
