package com.maniaccity.client;

import com.maniaccity.ManiacCity;
import com.maniaccity.item.GunItem;
import com.maniaccity.net.Net;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ComputeFovModifierEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Client-side FPS gun controls: Left Click fires without punching/breaking blocks, Right Click zooms FOV for ADS. */
@Mod.EventBusSubscriber(modid = ManiacCity.MODID, value = Dist.CLIENT)
public final class GunClientEvents {
    private GunClientEvents() {}

    @SubscribeEvent
    public static void onClick(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft mc = Minecraft.getInstance();
        Player p = mc.player;
        if (p == null || mc.screen != null) return;
        var main = p.getMainHandItem();
        if (event.isUseItem() && event.getHand() == net.minecraft.world.InteractionHand.MAIN_HAND
            && main.getItem() instanceof com.maniaccity.item.FlameProjectorItem flame && flame.hasCharge(main)
            && mc.hitResult instanceof net.minecraft.world.phys.EntityHitResult && mc.gameMode != null
            && !p.getCooldowns().isOnCooldown(flame) && !p.isSpectator()) {
            // Right-click normally opens citizen dialogue before vanilla tries to use the held item.
            event.setCanceled(true);
            event.setSwingHand(false);
            mc.gameMode.useItem(p, net.minecraft.world.InteractionHand.MAIN_HAND);
            return;
        }
        if (!(p.getMainHandItem().getItem() instanceof GunItem gun)) return;
        if (event.isAttack()) {
            event.setCanceled(true);
            event.setSwingHand(false);
            if (!p.getCooldowns().isOnCooldown(gun)) {
                Net.sendToServer("gun_fire", new CompoundTag());
                p.setXRot(p.getXRot() - (p.isUsingItem() ? 1.2F : 2.2F));
            }
        }
    }

    @SubscribeEvent
    public static void onKey(InputEvent.Key event) {
        if (event.getKey() != 82 || event.getAction() != 1) return; // 'R' key pressed
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null) return;
        if (mc.player.getMainHandItem().getItem() instanceof GunItem
            || mc.player.getMainHandItem().getItem() instanceof com.maniaccity.item.FlameProjectorItem) {
            Net.sendToServer("gun_reload", new CompoundTag());
        }
    }

    @SubscribeEvent
    public static void onFov(ComputeFovModifierEvent event) {
        Player p = event.getPlayer();
        if (p.isUsingItem() && p.getUseItem().getItem() instanceof GunItem) {
            event.setNewFovModifier(event.getNewFovModifier() * 0.72F);
        }
    }
}
