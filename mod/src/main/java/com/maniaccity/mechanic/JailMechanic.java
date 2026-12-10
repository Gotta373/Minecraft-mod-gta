package com.maniaccity.mechanic;

import com.maniaccity.Tuning;
import com.maniaccity.api.BaseMechanic;
import com.maniaccity.data.CityData;
import com.maniaccity.data.CityInfo;
import com.maniaccity.data.JailTerm;
import com.maniaccity.dispatch.Dispatcher;
import com.maniaccity.util.Levels;
import com.maniaccity.util.Locker;
import com.maniaccity.world.CityLayout;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.ArrayList;

/**
 * Serving a sentence. The cell block is the only place a prisoner may be: leaving the prison compound (through a
 * lockpicked door, a dug tunnel, over the wall, into another dimension) is an escape and means five stars.
 */
public class JailMechanic extends BaseMechanic {
    private static final String NEXT_MEAL = "ManiacCityPrisonNextMeal";

    public JailMechanic() {
        super("jail");
    }

    @Override
    public void onServerTick(MinecraftServer server, long now) {
        if (now % 20 != 0) return;
        CityData data = CityData.get(server);
        for (JailTerm term : new ArrayList<>(data.jail.values())) {
            ServerPlayer p = server.getPlayerList().getPlayer(term.player());
            if (p == null || !p.isAlive()) continue;

            if (now >= term.releaseAt()) {
                release(server, data, p, term);
            } else if (outsidePrison(data, p, term.city())) {
                escape(data, p);
            } else {
                long seconds = (term.releaseAt() - now + 19L) / 20L;
                p.displayClientMessage(Component.translatable("jail.maniaccity.remaining", seconds), true);
                if (now >= p.getPersistentData().getLong(NEXT_MEAL) && p.getFoodData().getFoodLevel() <= 16) {
                    p.getFoodData().eat(5, 0.6f);
                    p.getPersistentData().putLong(NEXT_MEAL, now + 1200L);
                    p.sendSystemMessage(Component.translatable("jail.maniaccity.meal"));
                }
            }
        }
    }

    static boolean outsidePrison(CityData data, ServerPlayer p, int city) {
        if (city < 0 || city >= data.cities.size()) return false;
        CityInfo info = data.cities.get(city);
        if (!Levels.dimOf(p.level()).equals(info.dim())) return true;
        return !CityLayout.of(info).prisonRegion().contains(p.position());
    }

    static void escape(CityData data, ServerPlayer p) {
        data.jail.remove(p.getUUID());
        p.getPersistentData().remove(NEXT_MEAL);
        data.setSuspicion(p.getUUID(), Tuning.STAR_THRESHOLDS[Tuning.STAR_THRESHOLDS.length - 1] + 10f);
        Dispatcher.pursuit(p.serverLevel(), p.getUUID(), p.position());
        p.displayClientMessage(Component.translatable("msg.maniaccity.escaped"), false);
        data.setDirty();
    }

    private static void release(MinecraftServer server, CityData data, ServerPlayer p, JailTerm term) {
        data.jail.remove(p.getUUID());
        p.getPersistentData().remove(NEXT_MEAL);
        if (term.city() >= 0 && term.city() < data.cities.size()) {
            CityInfo info = data.cities.get(term.city());
            ServerLevel lv = Levels.find(server, info.dim());
            if (lv != null) {
                BlockPos exit = CityLayout.of(info).prisonExit();
                p.teleportTo(lv, exit.getX() + 0.5D, exit.getY(), exit.getZ() + 0.5D, p.getYRot(), 0.0F);
            }
        }
        Locker.restore(data, p);
        p.displayClientMessage(Component.empty(), true);
        p.displayClientMessage(Component.translatable("msg.maniaccity.released"), false);
        data.setDirty();
    }

    /** Dying in a cell must not be a free escape: respawn right back in the prison. */
    @SubscribeEvent
    public void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        CityData data = CityData.get(p.server);
        JailTerm term = data.jail.get(p.getUUID());
        if (term != null) {
            TrialMechanic.toCell(p.server, data, p, term.city());
            return;
        }
        com.maniaccity.data.Trial trial = data.trials.get(p.getUUID());
        if (trial != null && trial.city >= 0) {
            TrialMechanic.toCell(p.server, data, p, trial.city);
        }
    }
}
