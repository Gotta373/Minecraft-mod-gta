package com.maniaccity.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.maniaccity.ManiacCity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Client-side 3D textured Blockbench mesh loader & renderer for the 15 custom city car models.
 * Converts Blockbench pixel units (1/16 block) and flips X/Z (-Z forward -> +Z forward) with exact Z->Y->X rotation,
 * separating body, translucent glass, and 4 independently spinning/steering wheels.
 */
public final class BbCarMesh {
    public record Quad(float[] xyz, float[] nrm, float[] uv, int emit) {}

    public static final class Part {
        public final List<Quad> quads = new ArrayList<>();
    }

    public final ResourceLocation texture;
    public final Part body = new Part();
    public final Part glass = new Part();
    public final Part[] doors = {new Part(),new Part(),new Part(),new Part()};
    public final Part[] doorGlass = {new Part(),new Part(),new Part(),new Part()};
    public final float[][] hinges=new float[4][3], slide=new float[4][3];
    public final float[] hingeAngle=new float[4];
    public record RoutePanel(float[] at,float width,float yaw){}
    public final List<RoutePanel> routePanels=new ArrayList<>();
    public final Part[] wheels = {new Part(), new Part(), new Part(), new Part(), new Part(), new Part()}; // FL, FR, RL, RR, RL2, RR2
    public final float[][] wheelCenter = new float[6][3];

    private static final Map<String, BbCarMesh> CACHE = new ConcurrentHashMap<>();

    public static BbCarMesh get(String bbId) {
        return CACHE.computeIfAbsent(bbId, BbCarMesh::load);
    }

    private BbCarMesh(ResourceLocation texture) {
        this.texture = texture;
    }

    private static BbCarMesh load(String bbId) {
        ResourceLocation tex = new ResourceLocation(ManiacCity.MODID, "textures/entity/car/bb_" + bbId + ".png");
        BbCarMesh mesh = new BbCarMesh(tex);
        ResourceLocation jsonLoc = new ResourceLocation(ManiacCity.MODID, "models/bbcar/" + bbId + ".json");
        try {
            var resOpt = Minecraft.getInstance().getResourceManager().getResource(jsonLoc);
            if (resOpt.isEmpty()) return mesh;
            JsonObject root;
            try (var r = new InputStreamReader(resOpt.get().open(), StandardCharsets.UTF_8)) {
                root = JsonParser.parseReader(r).getAsJsonObject();
            }
            JsonArray wArr = root.getAsJsonArray("wheels");
            if(root.has("routePanels"))for(var p:root.getAsJsonArray("routePanels")){
                var board=p.getAsJsonObject();mesh.routePanels.add(new RoutePanel(vec3(board.getAsJsonArray("at")),board.get("width").getAsFloat(),board.get("yaw").getAsFloat()));
            }
            if(root.has("doors"))for(int i=0;i<4;i++){
                var d=root.getAsJsonArray("doors").get(i).getAsJsonObject();
                mesh.hinges[i]=flipped(d.getAsJsonArray("pivot"));
                if(d.has("position"))mesh.slide[i]=flipped(d.getAsJsonArray("position"));
                if(d.has("rotation"))mesh.hingeAngle[i]=d.getAsJsonArray("rotation").get(1).getAsFloat();
            }
            for (int i = 0; i < mesh.wheels.length && i < wArr.size(); i++) {
                JsonArray p = wArr.get(i).getAsJsonArray();
                // Flip X/Z to match entity +Z forward coordinate system and scale by 1/16
                mesh.wheelCenter[i][0] = -p.get(0).getAsFloat() / 16.0F;
                mesh.wheelCenter[i][1] =  p.get(1).getAsFloat() / 16.0F;
                mesh.wheelCenter[i][2] = -p.get(2).getAsFloat() / 16.0F;
            }
            for (JsonElement ce : root.getAsJsonArray("cubes")) {
                JsonObject c = ce.getAsJsonObject();
                String partName = c.get("p").getAsString();
                int emit = c.get("e").getAsInt();
                float[] f = vec3(c.getAsJsonArray("f"));
                float[] t = vec3(c.getAsJsonArray("to"));
                float[] o = vec3(c.getAsJsonArray("o"));
                float[] rot = vec3(c.getAsJsonArray("r"));
                JsonObject uvs = c.getAsJsonObject("uv");

                Part target;
                float cx = 0, cy = 0, cz = 0;
                switch (partName) {
                    case "door_front_l","door_front_r","door_mid_l","door_mid_r",
                         "door_front_l_glass","door_front_r_glass","door_mid_l_glass","door_mid_r_glass" -> {
                        int d=(partName.startsWith("door_mid")?2:0)+(partName.contains("_r")?1:0);
                        target=(partName.endsWith("_glass")?mesh.doorGlass:mesh.doors)[d];
                    }
                    case "glass" -> target = mesh.glass;
                    case "wheel_fl" -> { target = mesh.wheels[0]; cx = mesh.wheelCenter[0][0]; cy = mesh.wheelCenter[0][1]; cz = mesh.wheelCenter[0][2]; }
                    case "wheel_fr" -> { target = mesh.wheels[1]; cx = mesh.wheelCenter[1][0]; cy = mesh.wheelCenter[1][1]; cz = mesh.wheelCenter[1][2]; }
                    case "wheel_rl" -> { target = mesh.wheels[2]; cx = mesh.wheelCenter[2][0]; cy = mesh.wheelCenter[2][1]; cz = mesh.wheelCenter[2][2]; }
                    case "wheel_rr" -> { target = mesh.wheels[3]; cx = mesh.wheelCenter[3][0]; cy = mesh.wheelCenter[3][1]; cz = mesh.wheelCenter[3][2]; }
                    case "wheel_rl2" -> { target = mesh.wheels[4]; cx = mesh.wheelCenter[4][0]; cy = mesh.wheelCenter[4][1]; cz = mesh.wheelCenter[4][2]; }
                    case "wheel_rr2" -> { target = mesh.wheels[5]; cx = mesh.wheelCenter[5][0]; cy = mesh.wheelCenter[5][1]; cz = mesh.wheelCenter[5][2]; }
                    default -> target = mesh.body;
                }
                addCubeQuads(target, f, t, o, rot, uvs, emit, cx, cy, cz);
            }
            // An explicitly authored axle must not move sideways to follow an asymmetric hubcap.
            if (root.has("authoredWheelPivots") && root.get("authoredWheelPivots").getAsBoolean()) return mesh;
            for (int wi = 0; wi < mesh.wheels.length; wi++) {
                Part wp = mesh.wheels[wi];
                if (wp.quads.isEmpty()) continue;
                float minX = Float.MAX_VALUE, maxX = -Float.MAX_VALUE;
                float minY = Float.MAX_VALUE, maxY = -Float.MAX_VALUE;
                float minZ = Float.MAX_VALUE, maxZ = -Float.MAX_VALUE;
                for (Quad q : wp.quads) {
                    float[] xyz = q.xyz();
                    for (int k = 0; k < 4; k++) {
                        float vx = xyz[k * 3], vy = xyz[k * 3 + 1], vz = xyz[k * 3 + 2];
                        if (vx < minX) minX = vx; if (vx > maxX) maxX = vx;
                        if (vy < minY) minY = vy; if (vy > maxY) maxY = vy;
                        if (vz < minZ) minZ = vz; if (vz > maxZ) maxZ = vz;
                    }
                }
                float dx = (minX + maxX) * 0.5F;
                float dy = (minY + maxY) * 0.5F;
                float dz = (minZ + maxZ) * 0.5F;
                for (Quad q : wp.quads) {
                    float[] xyz = q.xyz();
                    for (int k = 0; k < 4; k++) {
                        xyz[k * 3]     -= dx;
                        xyz[k * 3 + 1] -= dy;
                        xyz[k * 3 + 2] -= dz;
                    }
                }
                mesh.wheelCenter[wi][0] += dx;
                mesh.wheelCenter[wi][1] += dy;
                mesh.wheelCenter[wi][2] += dz;
            }
        } catch (Exception e) {
            ManiacCity.LOGGER.error("[ManiacCity] Failed to load bbcar mesh {}", bbId, e);
        }
        return mesh;
    }

    private static float[] vec3(JsonArray a) {
        return new float[]{a.get(0).getAsFloat(), a.get(1).getAsFloat(), a.get(2).getAsFloat()};
    }
    private static float[] flipped(JsonArray a){return new float[]{-a.get(0).getAsFloat()/16,a.get(1).getAsFloat()/16,-a.get(2).getAsFloat()/16};}

    private static void addCubeQuads(Part part, float[] f, float[] t, float[] o, float[] r, JsonObject uvs, int emit,
                                     float localOx, float localOy, float localOz) {
        float x0 = f[0], y0 = f[1], z0 = f[2], x1 = t[0], y1 = t[1], z1 = t[2];
        // 6 faces in Blockbench local space: {corners[4][3], normal[3]}
        Object[][] faces = {
            {"north", new float[][]{{x1, y1, z0}, {x0, y1, z0}, {x0, y0, z0}, {x1, y0, z0}}, new float[]{0, 0, -1}},
            {"south", new float[][]{{x0, y1, z1}, {x1, y1, z1}, {x1, y0, z1}, {x0, y0, z1}}, new float[]{0, 0,  1}},
            {"east",  new float[][]{{x1, y1, z1}, {x1, y1, z0}, {x1, y0, z0}, {x1, y0, z1}}, new float[]{1, 0,  0}},
            {"west",  new float[][]{{x0, y1, z0}, {x0, y1, z1}, {x0, y0, z1}, {x0, y0, z0}}, new float[]{-1, 0, 0}},
            {"up",    new float[][]{{x0, y1, z0}, {x1, y1, z0}, {x1, y1, z1}, {x0, y1, z1}}, new float[]{0,  1, 0}},
            {"down",  new float[][]{{x0, y0, z1}, {x1, y0, z1}, {x1, y0, z0}, {x0, y0, z0}}, new float[]{0, -1, 0}}
        };
        for (Object[] fd : faces) {
            String fn = (String) fd[0];
            if (!uvs.has(fn)) continue;
            JsonArray uvArr = uvs.getAsJsonArray(fn);
            float u0 = uvArr.get(0).getAsFloat(), v0 = uvArr.get(1).getAsFloat();
            float u1 = uvArr.get(2).getAsFloat(), v1 = uvArr.get(3).getAsFloat();
            float[][] rawCorners = (float[][]) fd[1];
            float[] rawN = (float[]) fd[2];

            float[] xyz = new float[12];
            for (int i = 0; i < 4; i++) {
                float[] p = transform(rawCorners[i], o, r);
                xyz[i * 3]     = (-p[0] / 16.0F) - localOx;
                xyz[i * 3 + 1] = ( p[1] / 16.0F) - localOy;
                xyz[i * 3 + 2] = (-p[2] / 16.0F) - localOz;
            }
            float[] rn = rotateVec(rawN, r);
            float[] nrm = {-rn[0], rn[1], -rn[2]};
            float[] uv = {u0, v0, u1, v0, u1, v1, u0, v1};
            part.quads.add(new Quad(xyz, nrm, uv, emit));
        }
    }

    private static float[] transform(float[] p, float[] o, float[] r) {
        float[] d = {p[0] - o[0], p[1] - o[1], p[2] - o[2]};
        float[] rd = rotateVec(d, r);
        return new float[]{rd[0] + o[0], rd[1] + o[1], rd[2] + o[2]};
    }

    private static float[] rotateVec(float[] v, float[] deg) {
        double x = v[0], y = v[1], z = v[2];
        if (deg[0] != 0.0F) {
            double rad = Math.toRadians(deg[0]), c = Math.cos(rad), s = Math.sin(rad);
            double ny = y * c - z * s, nz = y * s + z * c;
            y = ny; z = nz;
        }
        if (deg[1] != 0.0F) {
            double rad = Math.toRadians(deg[1]), c = Math.cos(rad), s = Math.sin(rad);
            double nx = x * c + z * s, nz = -x * s + z * c;
            x = nx; z = nz;
        }
        if (deg[2] != 0.0F) {
            double rad = Math.toRadians(deg[2]), c = Math.cos(rad), s = Math.sin(rad);
            double nx = x * c - y * s, ny = x * s + y * c;
            x = nx; y = ny;
        }
        return new float[]{(float) x, (float) y, (float) z};
    }

    public static void draw(Part part, PoseStack.Pose pose, VertexConsumer vc, int light, boolean engineOn, int alpha) {
        Matrix4f m = pose.pose();
        Matrix3f n = pose.normal();
        for (Quad q : part.quads) {
            int l = (q.emit() != 0 && engineOn) ? LightTexture.FULL_BRIGHT : light;
            float[] p = q.xyz(), nr = q.nrm(), uv = q.uv();
            for (int i = 0; i < 4; i++) {
                vc.vertex(m, p[i * 3], p[i * 3 + 1], p[i * 3 + 2])
                    .color(255, 255, 255, alpha)
                    .uv(uv[i * 2], uv[i * 2 + 1])
                    .overlayCoords(OverlayTexture.NO_OVERLAY)
                    .uv2(l)
                    .normal(n, nr[0], nr[1], nr[2])
                    .endVertex();
            }
        }
    }
}
