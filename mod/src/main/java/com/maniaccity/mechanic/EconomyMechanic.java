package com.maniaccity.mechanic;

import com.maniaccity.api.BaseMechanic;
import com.maniaccity.data.CityData;
import com.maniaccity.data.PlayerData;
import com.maniaccity.net.Net;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import com.maniaccity.Tuning;
import com.maniaccity.data.CityInfo;
import com.maniaccity.dispatch.DispatchType;
import com.maniaccity.util.Economy;
import com.maniaccity.util.Levels;
import com.maniaccity.world.CityLayout;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Keeps each player's HUD (money, stars) in sync. */
public class EconomyMechanic extends BaseMechanic {
    private final Map<UUID, long[]> sent = new HashMap<>();

    public EconomyMechanic() {
        super("economy");
    }

    @Override
    public void onServerTick(MinecraftServer server, long now) {
        if (now % 10 != 0) return;
        CityData city = CityData.get(server);
        PlayerData pd = PlayerData.get(server);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            long money = pd.profile(p.getUUID()).money;
            int cents = pd.profile(p.getUUID()).cents;
            int stars = city.stars(p.getUUID());
            long dirty = pd.profile(p.getUUID()).dirty;
            long[] last = sent.get(p.getUUID());
            if (last != null && last[0] == money && last[1] == stars && last[2] == dirty && last[3]==cents) continue;
            sent.put(p.getUUID(), new long[]{money, stars, dirty,cents});
            CompoundTag t = new CompoundTag();
            t.putLong("money", money);
            t.putInt("cents", cents);
            t.putInt("stars", stars);
            t.putLong("dirty", dirty);
            Net.send(p, "hud", t);
        }
    }

    private static final String DIED_NEAR_CITY = "maniaccity_died_city";

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        sent.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public void onStopped(ServerStoppedEvent event) {
        sent.clear();
    }

    /** Dying inside a city: you wake up at the hospital and get the bill. */
    @SubscribeEvent
    public void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        CityData data = CityData.get(p.server);
        CityInfo district = com.maniaccity.civic.Civic.districtAt(p);
        int city = district != null && com.maniaccity.world.CityProfile.of(district).hasHospital() ? data.cities.indexOf(district) : -1;
        CompoundTag persisted = p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        persisted.putInt(DIED_NEAR_CITY, city);
        p.getPersistentData().put(Player.PERSISTED_NBT_TAG, persisted);
    }

    @SubscribeEvent
    public void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || event.isEndConquered()) return;
        CompoundTag persisted = p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        int city = persisted.contains(DIED_NEAR_CITY) ? persisted.getInt(DIED_NEAR_CITY) : -1;
        persisted.remove(DIED_NEAR_CITY);
        CityData data = CityData.get(p.server);
        if (city < 0 || city >= data.cities.size() || data.jail.containsKey(p.getUUID())) return;
        CityInfo info = data.cities.get(city);
        ServerLevel lv = Levels.find(p.server, info.dim());
        if (lv == null) return;
        BlockPos spot = CityLayout.of(info).serviceSpot(DispatchType.MEDIC);
        p.teleportTo(lv, spot.getX() + 0.5D, spot.getY(), spot.getZ() + 0.5D, p.getYRot(), 0.0F);
        long bill = com.maniaccity.civic.Civic.city(p.server, info).law(com.maniaccity.civic.CivicData.L_FREE_MED)
            ? 0L : Economy.takeUpTo(p, Tuning.HOSPITAL_BILL);
        p.sendSystemMessage(Component.translatable("msg.maniaccity.hospital_bill", bill));
    }
}
