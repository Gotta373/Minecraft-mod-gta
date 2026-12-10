package com.maniaccity.client;

import com.maniaccity.ManiacCity;
import com.maniaccity.registry.ModEffects;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = ManiacCity.MODID, value = Dist.CLIENT)
public final class IntoxicationCamera {
    private IntoxicationCamera() {}

    @SubscribeEvent
    public static void sway(ViewportEvent.ComputeCameraAngles event) {
        var mc = Minecraft.getInstance();
        var player = mc.player;
        if (player == null || player.isSleeping() || event.getCamera().getEntity() != player) return;
        var effect = player.getEffect(ModEffects.INTOXICATION.get());
        if (effect == null) return;
        double scale = mc.options.screenEffectScale().get();
        double t = (player.tickCount + event.getPartialTick()) / 20.0;
        double strength = Math.min(5, effect.getAmplifier() + 1) * scale;
        event.setRoll(event.getRoll() + (float) (Math.sin(t * 1.6) * strength * 0.9));
        event.setPitch(event.getPitch() + (float) (Math.sin(t * 1.17) * strength * 0.38));
    }
}
