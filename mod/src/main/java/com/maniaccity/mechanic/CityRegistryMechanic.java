package com.maniaccity.mechanic;

import com.maniaccity.api.BaseMechanic;
import com.maniaccity.data.CityData;
import com.maniaccity.data.CityInfo;
import com.maniaccity.util.Levels;
import com.maniaccity.world.CityLayout;
import com.maniaccity.world.CityPiece;
import com.maniaccity.world.CityProfile;
import com.maniaccity.world.CityRegistry;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * Moves freshly generated cities from the worldgen queue into saved data, and seamlessly materializes
 * outer chunks of huge 439x439 cities (beyond MC's 8-chunk structure reference radius) so cities NEVER clip!
 */
public class CityRegistryMechanic extends BaseMechanic {
    private static final java.util.Map<java.util.UUID, String> LAST_ZONE = new java.util.concurrent.ConcurrentHashMap<>();

    public CityRegistryMechanic() {
        super("city_registry");
    }

    @Override
    public void onServerTick(MinecraftServer server, long now) {
        CityInfo info;
        CityData data = null;
        while ((info = CityRegistry.poll()) != null) {
            if (data == null) data = CityData.get(server);
            data.addCity(info);
        }
        String builtKey;
        while ((builtKey = CityPiece.pollBuiltChunk()) != null) {
            if (data == null) data = CityData.get(server);
            data.markChunkBuilt(builtKey);
        }
        OriginService.tickLoading(server);
        if (now % 20 == 11) com.maniaccity.mall.MallService.tick(server, now);
        if (now % 40 == 23) com.maniaccity.world.PedestrianService.tick(server, now);
        if (now % 2 == 0) buildOuterCityChunks(server);
        if (now % 4 == 1) populateLoadedWallArt(server);
        if (now % 5 == 3) {
            for(var p:server.getPlayerList().getPlayers())
                for(var city:CityData.get(server).cities)
                    if(city.dim().equals(Levels.dimOf(p.serverLevel())) &&
                        com.maniaccity.world.CityDrainage.visit(p.serverLevel(),city,p.chunkPosition())) return;
        }
        if (now % 40 == 0) checkDistrictBanners(server);
        if (now % 80 == 7) {
            for (ServerPlayer p : server.getPlayerList().getPlayers())
                for (CityInfo city : CityData.get(server).cities)
                    if (city.dim().equals(Levels.dimOf(p.serverLevel()))) {
                        com.maniaccity.world.Streets.repairSignals(p.serverLevel(), city, p.blockPosition());
                        com.maniaccity.world.StreetResidents.visit(p.serverLevel(), city, p.blockPosition());
                        com.maniaccity.world.Canteens.visit(p.serverLevel(), city, p.blockPosition());
                        com.maniaccity.world.MarketHall.visit(p.serverLevel(),city,p.blockPosition());
                    }
        }
    }

    /** Seamlessly builds loaded outer chunks of 439x439 cities that fell outside Minecraft's 8-chunk structure limit. */

    private static final java.util.Set<String> ART_CHUNKS = java.util.concurrent.ConcurrentHashMap.newKeySet();

    /** Ensures every loaded city chunk near a player has its transparent neon ads and street graffiti spawned. */
    private static void populateLoadedWallArt(MinecraftServer server) {
        CityData cd = CityData.get(server);
        if (cd.cities.isEmpty()) return;
        int drawn = 0;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            ServerLevel sl = p.serverLevel();
            String dim = Levels.dimOf(sl);
            int pcx = p.blockPosition().getX() >> 4, pcz = p.blockPosition().getZ() >> 4;
            for (CityInfo ci : cd.cities) {
                if (!ci.dim().equals(dim)) continue;
                int cMinX = ci.ox() >> 4, cMaxX = (ci.ox() + CityInfo.SIZE - 1) >> 4;
                int cMinZ = ci.oz() >> 4, cMaxZ = (ci.oz() + CityInfo.SIZE - 1) >> 4;
                if (pcx + 8 < cMinX || pcx - 8 > cMaxX || pcz + 8 < cMinZ || pcz - 8 > cMaxZ) continue;
                int x0 = Math.max(cMinX, pcx - 6), x1 = Math.min(cMaxX, pcx + 6);
                int z0 = Math.max(cMinZ, pcz - 6), z1 = Math.min(cMaxZ, pcz + 6);
                for (int cx = x0; cx <= x1; cx++) {
                    for (int cz = z0; cz <= z1; cz++) {
                        String key = dim + "|" + cx + "|" + cz;
                        if (sl.getChunkSource().getChunkNow(cx,cz) != null && ART_CHUNKS.add(key)) {
                            com.maniaccity.world.CityPopulator.populateWallArtForChunk(sl, ci, cx, cz);
                            if (++drawn >= 6) return;
                        }
                    }
                }
            }
        }
    }

    private static void buildOuterCityChunks(MinecraftServer server) {
        CityData cd = CityData.get(server);
        if (cd.cities.isEmpty()) return;
        long deadline = System.nanoTime() + 4_500_000L;
        int done = 0;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            ServerLevel sl = p.serverLevel();
            String dim = Levels.dimOf(sl);
            int pcx = p.blockPosition().getX() >> 4;
            int pcz = p.blockPosition().getZ() >> 4;
            for (CityInfo ci : cd.cities) {
                if (!ci.dim().equals(dim)) continue;
                int cMinX = ci.ox() >> 4, cMaxX = (ci.ox() + CityInfo.SIZE - 1) >> 4;
                int cMinZ = ci.oz() >> 4, cMaxZ = (ci.oz() + CityInfo.SIZE - 1) >> 4;
                if (pcx + 11 < cMinX || pcx - 11 > cMaxX || pcz + 11 < cMinZ || pcz - 11 > cMaxZ) continue;
                int x0 = Math.max(cMinX, pcx - 10), x1 = Math.min(cMaxX, pcx + 10);
                int z0 = Math.max(cMinZ, pcz - 10), z1 = Math.min(cMaxZ, pcz + 10);
                for (int cx = x0; cx <= x1; cx++) {
                    for (int cz = z0; cz <= z1; cz++) {
                        String key = dim + "|" + cx + "|" + cz;
                        if (cd.isChunkBuilt(key)) continue;
                        if (sl.getChunkSource().getChunkNow(cx,cz) == null) continue;
                        buildLoadedSlice(sl,cd,ci,cx,cz);
                        if (++done >= 2 || System.nanoTime() > deadline) return;
                    }
                }
            }
        }
    }

    public static void buildLoadedSlice(ServerLevel sl,CityData data,CityInfo city,int cx,int cz) {
        if(cx<city.ox()>>4 || cx>(city.ox()+CityInfo.SIZE-1)>>4 || cz<city.oz()>>4 || cz>(city.oz()+CityInfo.SIZE-1)>>4) return;
        String key=city.dim()+"|"+cx+"|"+cz;
        if(data.isChunkBuilt(key) || sl.getChunkSource().getChunkNow(cx,cz)==null) return;
        var box=new BoundingBox(cx<<4,city.gy()-12,cz<<4,(cx<<4)+15,sl.getMaxBuildHeight()-1,(cz<<4)+15);
        CityPiece.buildChunkSlice(sl,box,city);
        data.markChunkBuilt(key);
    }

    private static void checkDistrictBanners(MinecraftServer server) {
        CityData cd = CityData.get(server);
        if (cd.cities.isEmpty()) return;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            int idx = cd.nearestCity(Levels.dimOf(p.serverLevel()), p.position(), 460.0D);
            if (idx < 0) { LAST_ZONE.remove(p.getUUID()); continue; }
            CityInfo ci = cd.cities.get(idx);
            int col = Math.floorDiv((int) p.getX() - ci.ox(), CityLayout.PITCH);
            int row = Math.floorDiv((int) p.getZ() - ci.oz(), CityLayout.PITCH);
            CityLayout layout = CityLayout.of(ci);
            if (!layout.hasLot(col, row)) { LAST_ZONE.remove(p.getUUID()); continue; }
            CityProfile prof = CityProfile.of(ci);
            String key;
            if (prof.lawless()) key = "zone.banner.anarchy";
            else {
                var lk = layout.lot(col, row);
                if (lk == CityLayout.LotKind.MALL) key = "zone.banner.mall";
                else if (lk == CityLayout.LotKind.GHETTO) key = "zone.banner.ghetto";
                else if (lk == CityLayout.LotKind.DOWNTOWN || (col >= 4 && col <= 6 && row >= 4 && row <= 6)) key = "zone.banner.downtown";
                else if (prof.lotWealth(col, row) == 0 || lk == CityLayout.LotKind.INDUSTRY) key = "zone.banner.poor";
                else key = "zone.banner.calm";
            }
            String prev = LAST_ZONE.put(p.getUUID(), key);
            if (!key.equals(prev)) {
                p.displayClientMessage(Component.translatable(key), true);
            }
        }
    }

    @SubscribeEvent
    public void onMonsterJoin(net.minecraftforge.event.entity.EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide()) return;
        if (!(event.getEntity() instanceof net.minecraft.world.entity.monster.Monster)) return;
        if (event.getEntity() instanceof net.minecraft.world.entity.boss.wither.WitherBoss) return;
        if (!(event.getLevel() instanceof ServerLevel sl)) return;
        CityData data = CityData.get(sl.getServer());
        if (data.nearestCity(Levels.dimOf(sl), event.getEntity().position(), 480.0D) >= 0) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public void onLogout(net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent event) {
        java.util.UUID id = event.getEntity().getUUID();
        com.maniaccity.casino.CasinoService.clearPlayer(id);
        com.maniaccity.phone.PhoneService.clearPlayer(id);
        LAST_ZONE.remove(id);
    }

    @SubscribeEvent
    public void onStopped(ServerStoppedEvent event) {
        CityRegistry.reset();
        CityPiece.clearCache();
        CityLayout.clearCache();
        com.maniaccity.world.MallSites.reset();
        com.maniaccity.mall.MallService.clear();
        CityProfile.clearCache();
        com.maniaccity.casino.CasinoService.clearState();
        com.maniaccity.phone.PhoneService.clearState();
        OriginService.clearState();
        ART_CHUNKS.clear();
        LAST_ZONE.clear();
    }
}
