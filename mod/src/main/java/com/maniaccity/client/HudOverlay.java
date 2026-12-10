package com.maniaccity.client;

import com.maniaccity.ManiacCity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** GTA-style corner HUD: money and wanted stars. */
@Mod.EventBusSubscriber(modid = ManiacCity.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class HudOverlay {
    private HudOverlay() {}

    @SubscribeEvent
    public static void onOverlays(RegisterGuiOverlaysEvent event) {
        event.registerAboveAll("hud", (gui, g, partial, w, h) -> draw(g, w));
    }

    private static boolean failed;

    private static void draw(GuiGraphics g, int width) {
        if (failed) return;
        try {
            drawInner(g, width);
        } catch (RuntimeException e) {
            failed = true;
            com.maniaccity.ManiacCity.LOGGER.error("[ManiacCity] money HUD disabled after an error", e);
        }
    }

    private static void drawInner(GuiGraphics g, int width) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.player == null) return;
        String money = ClientState.balance();
        g.drawString(mc.font, money, width - 6 - mc.font.width(money), 6, 0x7CFC00, true);
        int y = 18;
        if (ClientState.dirty > 0) {
            String d = "$" + ClientState.dirty;
            g.drawString(mc.font, d, width - 6 - mc.font.width(d), y, 0xC0392B, true);
            y += 12;
        }
        if (ClientState.stars > 0) {
            String bar = "★".repeat(ClientState.stars) + "☆".repeat(5 - ClientState.stars);
            boolean flash = (mc.level != null && (mc.level.getGameTime() / 8) % 2 == 0) && ClientState.stars >= 3;
            g.drawString(mc.font, bar, width - 6 - mc.font.width(bar), y, flash ? 0xFF5555 : 0xFFD700, true);
            y += 12;
        }
        var held = mc.player.getMainHandItem();
        if (held.getItem() instanceof com.maniaccity.item.GunItem gun) {
            int cur = gun.getAmmo(held);
            int res = com.maniaccity.item.GunItem.countReserve(mc.player);
            String ammo = cur + " / " + res + (cur == 0 ? " [R]" : "");
            g.drawString(mc.font, ammo, width - 6 - mc.font.width(ammo), y, cur == 0 ? 0xFF5555 : 0xFFF0A8, true);
            y += 12;
        }
        if (ClientState.jobOn) drawJob(g, mc, width, y + 4);
    }

    /** Arrows by angle from the view direction, clockwise: ahead, ahead-right, right ... */
    private static final String[] ARROWS = {"↑", "↗", "→", "↘", "↓", "↙", "←", "↖"};

    /** Shift guide: what to do, the distance and an arrow to the target, the floor hint and the time left. */
    private static void drawJob(GuiGraphics g, Minecraft mc, int width, int y) {
        var pl = mc.player;
        double dx = ClientState.jobX + 0.5 - pl.getX(), dz = ClientState.jobZ + 0.5 - pl.getZ();
        int dist = (int) Math.round(Math.sqrt(dx * dx + dz * dz));
        int dy = ClientState.jobY - pl.getBlockY();
        float targetYaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float rel = net.minecraft.util.Mth.wrapDegrees(targetYaw - pl.getYRot());
        String arrow = dist < 2 ? "●" : ARROWS[Math.floorMod(Math.round(rel / 45f), 8)];
        String kind = ClientState.jobKind.isEmpty() ? "drop" : ClientState.jobKind;
        String what = net.minecraft.network.chat.Component.translatable("hud.maniaccity.job." + kind,
            Math.min(ClientState.jobDone + 1, Math.max(1, ClientState.jobTotal)), ClientState.jobTotal).getString();
        String line = net.minecraft.network.chat.Component.translatable("hud.maniaccity.job.line", what, dist, arrow).getString();
        g.drawString(mc.font, line, width - 6 - mc.font.width(line), y, 0x55FFFF, true);
        y += 12;
        String hint = null;
        if (dist <= 3 && Math.abs(dy) <= 2) hint = "hud.maniaccity.job.here";
        else if (dy >= 3) hint = "hud.maniaccity.job.up";
        else if (dy <= -3) hint = "hud.maniaccity.job.down";
        if (hint != null) {
            String h = net.minecraft.network.chat.Component.translatable(hint).getString();
            g.drawString(mc.font, h, width - 6 - mc.font.width(h), y, 0xFFFF55, true);
            y += 12;
        }
        long left = ClientState.jobLeft;
        String time = net.minecraft.network.chat.Component.translatable("hud.maniaccity.job.time",
            left / 60, String.format("%02d", left % 60)).getString();
        g.drawString(mc.font, time, width - 6 - mc.font.width(time), y, left <= 60 ? 0xFF5555 : 0xAAAAAA, true);
    }
}
