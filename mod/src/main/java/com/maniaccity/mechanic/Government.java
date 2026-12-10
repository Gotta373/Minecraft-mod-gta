package com.maniaccity.mechanic;

import com.maniaccity.Tuning;
import com.maniaccity.data.CityData;
import com.maniaccity.data.CityInfo;
import com.maniaccity.data.GrowthData;
import com.maniaccity.library.Professions;
import com.maniaccity.util.Economy;
import com.maniaccity.util.Levels;
import com.maniaccity.world.CityProfile;
import com.maniaccity.world.PlotBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.Locale;

/** Who rules a city and what a ruler may do. Used by the mayor's desk block and by the /city command. */
public final class Government {
    private Government() {}

    @Nullable
    public static CityInfo cityAt(ServerLevel level, Vec3 pos, double maxDist) {
        CityData cd = CityData.get(level.getServer());
        int i = cd.nearestCity(Levels.dimOf(level), pos, maxDist);
        return i < 0 ? null : cd.cities.get(i);
    }

    public static boolean isRuler(GrowthData.Growth g, ServerPlayer p) {
        return p.getUUID().equals(g.playerRuler);
    }

    public static boolean canGovern(GrowthData.Growth g, ServerPlayer p) {
        return isRuler(g, p) || p.isCreative();
    }

    public static void notifyNear(ServerLevel level, CityInfo info, Component msg) {
        double r = 450.0D;
        for (ServerPlayer p : level.players()) {
            if (p.position().distanceToSqr(info.center()) < r * r) p.sendSystemMessage(msg);
        }
    }

    // ---------------------------------------------------------------- the desk

    /** Right-click on the mayor's desk: the town hall window (passport, city, elections, and the cabinet of the ruler). */
    public static void useDesk(ServerPlayer p, ServerLevel level, BlockPos pos) {
        CityInfo info = cityAt(level, Vec3.atCenterOf(pos), 300.0D);
        if (info == null) {
            p.displayClientMessage(Component.translatable("msg.maniaccity.desk_nocity"), true);
            return;
        }
        com.maniaccity.civic.CivicService.open(p, "");
    }

    public static void resign(ServerPlayer p, ServerLevel level, GrowthData gd, GrowthData.Growth g) {
        g.playerRuler = null;
        g.vacant = true;
        g.vacantDay = GrowthMechanic.day(level.getServer());
        gd.setDirty();
        p.sendSystemMessage(Component.translatable("msg.maniaccity.resigned"));
    }

    // ---------------------------------------------------------------- reports

    public static Component zoneName(int zone) {
        return Component.translatable("zone.maniaccity." + PlotBuilder.ZONE_NAMES[zone]);
    }

    public static void status(ServerPlayer p, CityInfo info, GrowthData.Growth g, CityProfile prof) {
        p.sendSystemMessage(Component.translatable("msg.maniaccity.city_info", info.ox() + CityInfo.SIZE / 2, info.oz() + CityInfo.SIZE / 2,
            Component.translatable("era.maniaccity." + prof.era.name().toLowerCase(Locale.ROOT)),
            Component.translatable("tier.maniaccity." + prof.tier),
            Component.translatable("regime.maniaccity." + prof.regime.name().toLowerCase(Locale.ROOT)),
            Component.translatable("culture.maniaccity." + prof.culture.name().toLowerCase(Locale.ROOT))));
        Component who;
        if (g.playerRuler != null) {
            ServerPlayer rp = p.server.getPlayerList().getPlayer(g.playerRuler);
            who = rp != null ? rp.getName() : Component.translatable("msg.maniaccity.city_player_offline");
        } else if (g.vacant || g.ruler == null) {
            who = Component.translatable("msg.maniaccity.city_vacant");
        } else {
            who = Component.translatable(Professions.ruler(prof.regime).translationKey());
        }
        p.sendSystemMessage(Component.translatable("msg.maniaccity.city_ruler", who));
        p.sendSystemMessage(Component.translatable("msg.maniaccity.city_budget", g.treasury, g.tax, g.builders));
        p.sendSystemMessage(Component.translatable("msg.maniaccity.city_stock", g.bricks, g.planks, g.steel));
        int houses = g.count(PlotBuilder.COTTAGE) + g.count(PlotBuilder.BRICK) + g.count(PlotBuilder.FLATS)
            + g.count(PlotBuilder.VILLA) + g.count(PlotBuilder.HOTEL) + g.count(PlotBuilder.GHETTO_BARRACK);
        int shops = g.count(PlotBuilder.SHOP) + g.count(PlotBuilder.CAFE) + g.count(PlotBuilder.MALL)
            + g.count(PlotBuilder.BANK) + g.count(PlotBuilder.CINEMA) + g.count(PlotBuilder.CASINO)
            + g.count(PlotBuilder.OFFICE) + g.count(PlotBuilder.GARAGE);
        int factories = g.count(PlotBuilder.BRICKWORKS) + g.count(PlotBuilder.SAWMILL) + g.count(PlotBuilder.STEELWORKS);
        p.sendSystemMessage(Component.translatable("msg.maniaccity.city_plots", g.plots.size(), houses,
            shops, factories, g.count(PlotBuilder.BARRACKS), g.activeCount(), g.queue.size()));
        p.sendSystemMessage(Component.translatable("msg.maniaccity.city_zones",
            zoneName(GrowthMechanic.zoneOfSide(info, g, 0)), zoneName(GrowthMechanic.zoneOfSide(info, g, 1)),
            zoneName(GrowthMechanic.zoneOfSide(info, g, 2)), zoneName(GrowthMechanic.zoneOfSide(info, g, 3))));
        Component road;
        if (g.roadDone) road = Component.translatable("msg.maniaccity.road_state_done");
        else if (g.roadTarget != null && g.roadLength > 0) road = Component.translatable("msg.maniaccity.road_state_building", g.roadProgress * 100 / g.roadLength);
        else road = Component.translatable("msg.maniaccity.road_state_wait");
        p.sendSystemMessage(Component.translatable("msg.maniaccity.city_road", road));
    }
}
