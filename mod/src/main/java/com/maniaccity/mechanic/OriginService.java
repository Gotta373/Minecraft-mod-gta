package com.maniaccity.mechanic;

import com.maniaccity.data.CityData;
import com.maniaccity.data.CityInfo;
import com.maniaccity.world.VillagePiece;
import com.maniaccity.data.PlayerData;
import com.maniaccity.net.Net;
import com.maniaccity.registry.ModItems;
import com.maniaccity.util.ItemHelper;
import com.maniaccity.util.Levels;
import com.maniaccity.world.CityPiece;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Applies the player's chosen first-join Origin and drives the live pixelated City/Village Loading Screen
 * while preloading surrounding chunks so the player lands on solid ground in a fully generated settlement!
 */
public final class OriginService {
    private OriginService() {}

    private static final class LoadingSession {
        final ServerLevel level;
        final int tx, ty, tz;
        final boolean village;
        final List<int[]> chunks;
        int idx;

        LoadingSession(ServerLevel level, BlockPos dest, boolean village, int radius) {
            this.level = level;
            this.tx = dest.getX();
            this.ty = dest.getY();
            this.tz = dest.getZ();
            this.village = village;
            this.chunks = new ArrayList<>();
            int cx0 = tx >> 4, cz0 = tz >> 4;
            for (int r = 0; r <= radius; r++) {
                for (int dx = -r; dx <= r; dx++) {
                    for (int dz = -r; dz <= r; dz++) {
                        if (Math.max(Math.abs(dx), Math.abs(dz)) == r) {
                            chunks.add(new int[]{cx0 + dx, cz0 + dz});
                        }
                    }
                }
            }
        }
    }

    private static final Map<UUID, LoadingSession> SESSIONS = new ConcurrentHashMap<>();

    public static void clearState() { SESSIONS.clear(); }

    public static void apply(ServerPlayer p, int choice) {
        if (choice < 0 || choice > 2) return;
        PlayerData pd = PlayerData.get(p.server);
        PlayerData.Profile pr = pd.profile(p.getUUID());
        if (pr.originChosen || SESSIONS.containsKey(p.getUUID())) return;
        ServerLevel sl = p.serverLevel();
        if (choice < 2) {
            BlockPos dest = choice == 1 ? findVillageCenter(sl, p.blockPosition()) : findCityCenter(sl, p.blockPosition());
            if (dest == null) retry(p);
            else startLoading(p, sl, dest, choice == 1);
        } else complete(p, choice);
    }

    private static void retry(ServerPlayer p) {
        p.sendSystemMessage(Component.translatable("msg.maniaccity.origin.retry"));
        Net.send(p, "origin", new CompoundTag());
    }

    private static void complete(ServerPlayer p, int choice) {
        PlayerData pd = PlayerData.get(p.server);
        PlayerData.Profile pr = pd.profile(p.getUUID());
        if (pr.originChosen) return;
        pr.originChosen = true;
        pr.origin = choice;
        switch (choice) {
            case 0 -> {
                pr.money = 250L;
                ItemHelper.give(p, new ItemStack(ModItems.PHONE_CRACKED.get()));
                p.sendSystemMessage(Component.translatable("msg.maniaccity.origin.city"));
            }
            case 1 -> {
                pr.money = 50L;
                ItemHelper.give(p, new ItemStack(ModItems.PHONE_BUTTON.get()));
                p.sendSystemMessage(Component.translatable("msg.maniaccity.origin.village"));
            }
            default -> {
                pr.money = 0L;
                p.sendSystemMessage(Component.translatable("msg.maniaccity.origin.forest"));
            }
        }
        pd.setDirty();
        CompoundTag hud = new CompoundTag();
        hud.putLong("money", pr.money);
        hud.putInt("cents",pr.cents);
        hud.putInt("stars", 0);
        hud.putLong("dirty", pr.dirty);
        Net.send(p, "hud", hud);
    }

    private static void startLoading(ServerPlayer p, ServerLevel sl, BlockPos dest, boolean village) {
        LoadingSession s = new LoadingSession(sl, dest, village, village ? 2 : 3);
        SESSIONS.put(p.getUUID(), s);
        sendProgress(p, 0, 0, s.chunks.size(), village, false);
    }

    /** Called every server tick from CityRegistryMechanic to smoothly preload chunks and update the loading screen. */
    public static void tickLoading(MinecraftServer server) {
        if (SESSIONS.isEmpty()) return;
        Iterator<Map.Entry<UUID, LoadingSession>> it = SESSIONS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, LoadingSession> entry = it.next();
            LoadingSession s = entry.getValue();
            if (!(s.level.getPlayerByUUID(entry.getKey()) instanceof ServerPlayer p)) { it.remove(); continue; }
            int perTick = 2;
            while (perTick-- > 0 && s.idx < s.chunks.size()) {
                int[] cc = s.chunks.get(s.idx++);
                s.level.getChunk(cc[0], cc[1]);
                // Drain announced city & build outer chunk immediately if needed
                CityData cd = CityData.get(server);
                CityInfo ci;
                while ((ci = com.maniaccity.world.CityRegistry.poll()) != null) cd.addCity(ci);
                if (!s.village) {
                    String dim = Levels.dimOf(s.level);
                    String ck = dim + "|" + cc[0] + "|" + cc[1];
                    if (!cd.isChunkBuilt(ck)) {
                        for (CityInfo c : cd.cities) {
                            if (!c.dim().equals(dim)) continue;
                            int bx = cc[0] << 4, bz = cc[1] << 4;
                            if (bx + 15 >= c.ox() && bx < c.ox() + CityInfo.SIZE && bz + 15 >= c.oz() && bz < c.oz() + CityInfo.SIZE) {
                                cd.markChunkBuilt(ck);
                                BoundingBox box = new BoundingBox(bx, c.gy() - 12, bz, bx + 15, c.gy() + 132, bz + 15);
                                CityPiece.buildChunkSlice(s.level, box, c);
                                break;
                            }
                        }
                    }
                }
            }
            int pct = (s.idx * 100) / Math.max(1, s.chunks.size());
            if (s.idx >= s.chunks.size()) {
                sendProgress(p, 100, s.chunks.size(), s.chunks.size(), s.village, true);
                it.remove();
                if (s.village) {
                    BlockPos feet = villageLanding(s.level, new BlockPos(s.tx,s.ty,s.tz));
                    if (feet == null) { retry(p); continue; }
                    landAt(p, s.level, feet.getX(), feet.getY(), feet.getZ());
                } else landSafely(p, s.level, s.tx, s.tz, true);
                complete(p, s.village ? 1 : 0);
            } else {
                sendProgress(p, pct, s.idx, s.chunks.size(), s.village, false);
            }
        }
    }

    private static void sendProgress(ServerPlayer p, int percent, int done, int total, boolean village, boolean finished) {
        CompoundTag t = new CompoundTag();
        t.putInt("percent", percent);
        t.putInt("done", done);
        t.putInt("total", total);
        t.putBoolean("village", village);
        t.putBoolean("finished", finished);
        Net.send(p, "city_loading", t);
    }

    private static BlockPos findStructureCenter(ServerLevel sl, BlockPos from, String id, int radiusChunks) {
        try {
            var reg = sl.registryAccess().registryOrThrow(Registries.STRUCTURE);
            var key = ResourceKey.create(Registries.STRUCTURE, new ResourceLocation("maniaccity", id));
            var holder = reg.getHolder(key).orElse(null);
            if (holder != null) {
                var pair = sl.getChunkSource().getGenerator().findNearestMapStructure(sl, HolderSet.direct(holder), from, radiusChunks, false);
                if (pair != null) {
                    BlockPos bp = pair.getFirst();
                    return new BlockPos(bp.getX(), 0, bp.getZ());
                }
            }
        } catch (Throwable ignored) {}
        return null;
    }

    private static BlockPos findCityCenter(ServerLevel sl, BlockPos from) {
        CityData cd = CityData.get(sl.getServer());
        String dim = Levels.dimOf(sl);
        int idx = cd.nearestCity(dim, net.minecraft.world.phys.Vec3.atCenterOf(from), 8000.0D);
        if (idx >= 0) {
            CityInfo c = cd.cities.get(idx);
            return new BlockPos(c.ox() + CityInfo.SIZE / 2, c.gy() + 1, c.oz() + CityInfo.SIZE / 2);
        }
        return findStructureCenter(sl, from, "city", 240);
    }

    private static BlockPos findVillageCenter(ServerLevel sl, BlockPos from) {
        // A visited structure still exists when new structure generation has since been disabled.
        // Converted vanilla villagers can also register a settlement; only trust a real village piece.
        var known = com.maniaccity.data.HighwayData.get(sl.getServer()).villages.stream()
            .filter(v -> v.dim.equals(Levels.dimOf(sl)) && Math.hypot(v.x-from.getX(),v.z-from.getZ()) < 1600)
            .min(java.util.Comparator.comparingDouble(v -> Math.hypot(v.x-from.getX(),v.z-from.getZ()))).orElse(null);
        if (known != null) {
            BlockPos square = villageSquareAt(sl, new BlockPos(known.x,known.y,known.z));
            if (square != null) return square;
        }
        if (!sl.getServer().getWorldData().worldGenOptions().generateStructures()) return null;
        BlockPos located = findStructureCenter(sl, from, "village", 160);
        return located == null ? null : villageSquareAt(sl,located);
    }

    private static BlockPos villageSquareAt(ServerLevel sl, BlockPos located) {
        var chunk = sl.getChunkAt(located);
        for (var start : chunk.getAllStarts().values()) {
            if (!start.isValid()) continue;
            for (var piece : start.getPieces()) if (piece instanceof VillagePiece v) return v.square();
        }
        return null;
    }

    public static BlockPos villageLanding(ServerLevel sl, BlockPos square) {
        for (int r = 6; r <= 32; r++) for (int lane : new int[]{0,-1,1})
            for (int[] d : new int[][]{{lane,r},{-r,lane},{r,lane},{lane,-r}}) {
                BlockPos p = square.offset(d[0],0,d[1]);
                var floor = sl.getBlockState(p.below());
                if (!(floor.is(Blocks.COBBLESTONE) || floor.is(Blocks.STONE_BRICKS) || floor.is(Blocks.GRAVEL)
                    || floor.is(Blocks.DIRT_PATH) || floor.is(Blocks.COARSE_DIRT))) continue;
                if (sl.getBlockState(p).isAir() && sl.getBlockState(p.above()).isAir()) return p;
            }
        return null;
    }

    private static void landSafely(ServerPlayer p, ServerLevel sl, int tx, int tz, boolean isCity) {
        CityData cd = CityData.get(sl.getServer());
        int minY = sl.getSeaLevel() - 4;
        if (isCity) {
            int idx = cd.nearestCity(Levels.dimOf(sl), new net.minecraft.world.phys.Vec3(tx, 64, tz), 360.0D);
            if (idx >= 0) {
                CityInfo c = cd.cities.get(idx);
                tx = c.ox() + CityInfo.SIZE / 2;
                tz = c.oz() + CityInfo.SIZE / 2;
                minY = c.gy();
                sl.getChunk(tx >> 4, tz >> 4);
            }
        }
        int ty = -999;
        for (int y = Math.min(sl.getMaxBuildHeight() - 3, 220); y >= Math.max(sl.getMinBuildHeight() + 4, minY - 4); y--) {
            BlockPos below = new BlockPos(tx, y - 1, tz);
            BlockPos feet = new BlockPos(tx, y, tz);
            BlockPos head = new BlockPos(tx, y + 1, tz);
            BlockState sb = sl.getBlockState(below);
            if (sb.blocksMotion() && sb.getFluidState().isEmpty()
                && !sl.getBlockState(feet).blocksMotion() && !sl.getBlockState(head).blocksMotion()) {
                ty = y;
                break;
            }
        }
        if (ty < sl.getMinBuildHeight() + 4) {
            ty = Math.max(sl.getSeaLevel() + 2, minY + 1);
            for (int ox = -1; ox <= 1; ox++) {
                for (int oz = -1; oz <= 1; oz++) {
                    sl.setBlock(new BlockPos(tx + ox, ty - 1, tz + oz), Blocks.POLISHED_ANDESITE.defaultBlockState(), 2);
                    sl.setBlock(new BlockPos(tx + ox, ty, tz + oz), Blocks.AIR.defaultBlockState(), 2);
                    sl.setBlock(new BlockPos(tx + ox, ty + 1, tz + oz), Blocks.AIR.defaultBlockState(), 2);
                }
            }
        }
        landAt(p,sl,tx,ty,tz);
    }

    private static void landAt(ServerPlayer p, ServerLevel sl, int tx, int ty, int tz) {
        p.fallDistance = 0.0F;
        p.setDeltaMovement(0.0D, 0.0D, 0.0D);
        p.teleportTo(sl, tx + 0.5D, ty + 0.1D, tz + 0.5D, p.getYRot(), p.getXRot());
        p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 40, 0, false, false));
        p.setRespawnPosition(sl.dimension(), new BlockPos(tx, ty, tz), 0.0F, true, false);
    }
}
