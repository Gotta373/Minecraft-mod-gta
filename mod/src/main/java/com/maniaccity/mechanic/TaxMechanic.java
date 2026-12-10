package com.maniaccity.mechanic;

import com.maniaccity.Tuning;
import com.maniaccity.api.BaseMechanic;
import com.maniaccity.data.CityData;
import com.maniaccity.data.PlayerData;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.Map;
import java.util.UUID;

/**
 * Every in-game morning: income tax on declared income, an audit when the laundered sum is out of proportion
 * to it (fine plus suspicion = police interest), and the petrol stock drifts back to normal.
 */
public class TaxMechanic extends BaseMechanic {
    public TaxMechanic() {
        super("tax");
    }

    @Override
    public void onServerTick(MinecraftServer server, long now) {
        if (now % 200 != 7) return;
        PlayerData pd = PlayerData.get(server);
        int day = (int) (server.overworld().getDayTime() / 24000L);
        if (day == pd.lastTaxDay) return;
        pd.lastTaxDay = day;
        pd.fuelStock += (200.0F - pd.fuelStock) * 0.2F;
        for (Map.Entry<UUID, PlayerData.Profile> e : pd.profiles.entrySet()) {
            PlayerData.Profile pr = e.getValue();
            payCrew(server, e.getKey(), pr);
            if (pr.taxable <= 0 && pr.laundered <= 0) continue;
            ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
            long tax = Math.round(pr.taxable * Tuning.TAX_RATE);
            long paid = Math.min(pr.money, tax);
            pr.money -= paid;
            if (p != null && tax > 0) p.sendSystemMessage(Component.translatable("msg.maniaccity.tax_paid", paid));
            long limit = pr.taxable * 2 + Tuning.AUDIT_FREE_MARGIN;
            if (pr.laundered > limit && server.overworld().random.nextFloat() < Tuning.AUDIT_CHANCE) {
                long fine = Math.min(pr.money, Math.round(pr.laundered * Tuning.AUDIT_FINE));
                pr.money -= fine;
                CityData.get(server).addSuspicion(e.getKey(), Tuning.AUDIT_SUSPICION);
                if (p != null) p.sendSystemMessage(Component.translatable("msg.maniaccity.audit", pr.laundered, fine));
            }
            pr.taxable = 0;
            pr.laundered = 0;
        }
        pd.setDirty();
    }

    /** Henchmen are paid every morning; if the boss cannot pay, the whole crew walks out. */
    private static void payCrew(MinecraftServer server, UUID boss, PlayerData.Profile pr) {
        if (pr.crew.isEmpty()) return;
        pr.crew.removeIf(id -> {
            net.minecraft.world.entity.Entity ent = com.maniaccity.util.Levels.findEntity(server, id);
            return ent != null && !ent.isAlive();
        });
        long wage = (long) pr.crew.size() * Tuning.CREW_WAGE;
        ServerPlayer p = server.getPlayerList().getPlayer(boss);
        if (wage <= 0) return;
        if (pr.money >= wage) {
            pr.money -= wage;
            if (p != null) p.sendSystemMessage(Component.translatable("msg.maniaccity.crew_paid", wage));
        } else {
            pr.crew.clear();
            if (p != null) p.sendSystemMessage(Component.translatable("msg.maniaccity.crew_quit"));
        }
    }
}
