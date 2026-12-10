package com.maniaccity.client;

import com.maniaccity.car.CarDef;
import com.maniaccity.car.Cars;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.SimpleTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;

import java.io.IOException;
import java.util.IdentityHashMap;
import java.util.Map;

/** Recolour only the paint swatches of the authored texture. The texture manager reloads them with resource packs. */
final class PaintedCarTexture extends SimpleTexture {
    private static final Map<CarDef, ResourceLocation[]> CACHE = new IdentityHashMap<>();
    private final int rgb;
    private final boolean tanker, junker;

    private PaintedCarTexture(ResourceLocation original, CarDef def, int rgb) {
        super(original);
        this.rgb = rgb;
        tanker = Cars.FUEL_TANKER.equals(def.id);
        junker = Cars.SCRAP.equals(def.id);
    }

    static ResourceLocation get(CarDef def, int index, ResourceLocation original) {
        if (def.palette.length <= 1 || (index == 0 && (Cars.FUEL_TANKER.equals(def.id) || Cars.SCRAP.equals(def.id)))) return original;
        ResourceLocation[] paints = CACHE.computeIfAbsent(def, d -> new ResourceLocation[d.palette.length]);
        index = Math.floorMod(index, paints.length);
        if (paints[index] == null) {
            var id = new ResourceLocation(original.getNamespace(), "paint/" + def.id + "/" + index);
            Minecraft.getInstance().getTextureManager().register(id, new PaintedCarTexture(original, def, def.palette[index]));
            paints[index] = id;
        }
        return paints[index];
    }

    @Override
    protected TextureImage getTextureImage(ResourceManager resources) {
        TextureImage texture = super.getTextureImage(resources);
        try {
            var image = texture.getImage();
            int w = image.getWidth(), h = image.getHeight();
            int units = tanker ? 256 : junker ? 1024 : 128;
            int sample = image.getPixelRGBA(8*w/units, 8*h/units);
            int reference = tanker ? 232 : junker ? 130 : Math.max(1, brightest(sample));
            for (int y = 0; y < h; y++) {
                int v = y*units/h;
                if (junker ? v >= 256 && v < 768 : tanker ? v >= 204 : v >= 48) continue;
                for (int x = 0; x < w; x++) {
                    int u = x*units/w;
                    if (junker) {
                        if (v < 256 && u >= 256) continue;
                    } else if (tanker) {
                        if (!(u < 96 && v < 96 || v >= 140 && v < 164 || u < 64 && v >= 196 && v < 204)) continue;
                    } else if (!(v < 16 && u < 48 || v >= 32 && u >= 96 && u < 112)) continue;
                    int abgr = image.getPixelRGBA(x,y);
                    int r = abgr & 255, g = abgr >> 8 & 255, b = abgr >> 16 & 255;
                    if (tanker && !(r > g+24 && g > b+10 && g*10 < r*7)) continue;
                    if (junker && !(g > r && b > r)) continue; // keep rust and the mismatched panels
                    float shade = Math.min(1.35F, (float)brightest(abgr)/reference);
                    int red = Math.min(255, Math.round((rgb >> 16 & 255)*shade));
                    int green = Math.min(255, Math.round((rgb >> 8 & 255)*shade));
                    int blue = Math.min(255, Math.round((rgb & 255)*shade));
                    image.setPixelRGBA(x,y, (abgr & 0xFF000000) | blue<<16 | green<<8 | red);
                }
            }
        } catch (IOException missing) {
            // Return the original failure for SimpleTexture.load to report.
        }
        return texture;
    }

    private static int brightest(int abgr) {
        return Math.max(abgr & 255, Math.max(abgr >> 8 & 255, abgr >> 16 & 255));
    }
}
