package com.maniaccity.mechanic;

import com.maniaccity.api.BaseMechanic;
import com.maniaccity.block.BloodBlock;
import com.maniaccity.data.CityData;
import com.maniaccity.data.CityInfo;
import com.maniaccity.data.PlayerData;
import com.maniaccity.entity.CorpseEntity;
import com.maniaccity.entity.WallArtEntity;
import com.maniaccity.furniture.FurnitureBlock;
import com.maniaccity.util.Levels;
import com.maniaccity.world.CityLayout;
import com.maniaccity.world.Skyscrapers;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.AABB;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Every in-game morning each owned house/apartment earns daily rent scaled by furnishing and cleanliness. */
public class PropertyMechanic extends BaseMechanic {
    public record Inspection(int rent, int comfort, int mess, String statusKey) {}

    public PropertyMechanic() {
        super("property");
    }

    @Override
    public void onServerTick(MinecraftServer server, long now) {
        if (now % 200 != 0) return;
        PlayerData pd = PlayerData.get(server);
        int day = (int) (server.overworld().getDayTime() / 24000L);
        if (day == pd.lastIncomeDay) return;
        pd.lastIncomeDay = day;
        Map<UUID, Integer> total = new HashMap<>();
        for (Map.Entry<String, PlayerData.Property> e : pd.properties.entrySet()) {
            PlayerData.Property p = e.getValue();
            int rent = evaluateOrCached(server, e.getKey(), p);
            if (rent != p.cachedRent()) {
                e.setValue(new PlayerData.Property(p.owner(), p.ownerName(), rent));
            }
            if (rent > 0) total.merge(p.owner(), rent, Integer::sum);
        }
        total.forEach((owner, sum) -> {
            pd.profile(owner).money += sum;
            pd.profile(owner).taxable += sum;
            ServerPlayer online = server.getPlayerList().getPlayer(owner);
            if (online != null) online.sendSystemMessage(Component.translatable("msg.maniaccity.property_income", sum));
        });
        pd.setDirty();
    }

    private static int evaluateOrCached(MinecraftServer server, String key, PlayerData.Property prop) {
        int bar = key.indexOf('|');
        if (bar < 0) return prop.cachedRent();
        ServerLevel level = Levels.find(server, key.substring(0, bar));
        if (level == null) return prop.cachedRent();
        String[] xyz = key.substring(bar + 1).split(",");
        if (xyz.length != 3) return prop.cachedRent();
        try {
            BlockPos pos = new BlockPos(Integer.parseInt(xyz[0]), Integer.parseInt(xyz[1]), Integer.parseInt(xyz[2]));
            Inspection ins = inspect(level, pos);
            return ins == null ? prop.cachedRent() : ins.rent();
        } catch (NumberFormatException ex) {
            return prop.cachedRent();
        }
    }

    @Nullable
    public static Inspection inspect(ServerLevel level, BlockPos signPos) {
        if (!level.hasChunkAt(signPos)) return null;
        CityInfo info = cityAt(level, signPos);
        BlockPos min = null, max = null;
        int floorBonus = 0;
        if (info != null) {
            CityLayout layout = CityLayout.of(info);
            int[] tower = layout.skyscraperTowerAt(signPos, Skyscrapers.FLAT_SIGN_Y);
            if (tower != null) {
                int floor = (signPos.getY() - info.gy() - Skyscrapers.FLAT_SIGN_Y) / 4;
                floorBonus = Math.min(12, floor);
                min = layout.abs(tower[0] + Skyscrapers.FLAT_DOOR_X + 1, 4 * floor, tower[1] + 1);
                max = Skyscrapers.flatInteriorMax(layout, tower, floor);
            } else {
                for (CityLayout.House h : layout.houses()) {
                    if (layout.propertySign(h).equals(signPos)) {
                        min = layout.abs(h.x() + 1, 0, h.z() + 1);
                        max = layout.abs(h.x() + h.w() - 2, 4, h.z() + h.d() - 2);
                        break;
                    }
                }
            }
        }
        if (min == null) {
            min = signPos.offset(-4, -1, -4);
            max = signPos.offset(4, 4, 4);
        }
        int x1 = Math.min(min.getX(), max.getX()), x2 = Math.max(min.getX(), max.getX());
        int y1 = Math.min(min.getY(), max.getY()), y2 = Math.max(min.getY(), max.getY());
        int z1 = Math.min(min.getZ(), max.getZ()), z2 = Math.max(min.getZ(), max.getZ());
        BlockPos pMin = new BlockPos(x1, y1, z1), pMax = new BlockPos(x2, y2, z2);
        if (!level.hasChunksAt(pMin, pMax)) {
            return null;
        }

        int beds = 0, furn = 0, lights = 0, blood = 0, webs = 0;
        BlockPos.MutableBlockPos cur = new BlockPos.MutableBlockPos();
        for (int y = y1; y <= y2; y++) {
            for (int z = z1; z <= z2; z++) {
                for (int x = x1; x <= x2; x++) {
                    BlockState s = level.getBlockState(cur.set(x, y, z));
                    if (s.isAir()) continue;
                    Block b = s.getBlock();
                    if (b instanceof BloodBlock) { blood++; continue; }
                    if (b instanceof WebBlock || b instanceof BaseFireBlock) { webs++; continue; }
                    if (s.getLightEmission() >= 10) lights++;
                    if (b instanceof BedBlock) {
                        if (s.getValue(BedBlock.PART) == BedPart.HEAD) beds++;
                    } else if (isDecor(b)) {
                        furn++;
                    }
                }
            }
        }
        AABB box = new AABB(x1, y1, z1, x2 + 1, y2 + 1, z2 + 1);
        int corpses = level.getEntitiesOfClass(CorpseEntity.class, box, e -> box.contains(e.position())).size();
        int art = level.getEntitiesOfClass(WallArtEntity.class, box.inflate(0.25D)).size();
        if (corpses > 0) return new Inspection(0, 0, 100, "corpse");

        int comfort = (beds > 0 ? 30 : 0) + (beds > 1 ? 8 : 0)
            + Math.min(44, furn * 2 + art * 5)
            + (lights >= 2 ? 14 : lights == 1 ? 7 : 0)
            + floorBonus;
        int mess = blood * 25 + webs * 15;
        int base = beds == 0 ? 8 : 16;
        int rawRent = base + (comfort * 42) / 100 - (blood * 10 + webs * 6);
        int rent = Mth.clamp(rawRent, 0, 65);
        String status;
        if (blood > 0 || webs > 0) status = "dirty";
        else if (beds == 0 || furn < 4) status = "bare";
        else if (rent >= 45) status = "luxury";
        else status = "cozy";
        return new Inspection(rent, Mth.clamp(comfort, 0, 100), Mth.clamp(mess, 0, 100), status);
    }

    private static boolean isDecor(Block b) {
        return b instanceof FurnitureBlock
            || b instanceof ChestBlock || b instanceof BarrelBlock
            || b instanceof AbstractFurnaceBlock || b instanceof CraftingTableBlock
            || b == Blocks.BOOKSHELF || b instanceof ChiseledBookShelfBlock
            || b instanceof JukeboxBlock || b instanceof FlowerPotBlock || b instanceof WoolCarpetBlock;
    }

    @Nullable
    public static CityInfo cityAt(ServerLevel level, BlockPos pos) {
        CityData data = CityData.get(level.getServer());
        String dim = Levels.dimOf(level);
        for (CityInfo c : data.cities) {
            if (c.dim().equals(dim) && CityLayout.of(c).containsBlock(pos.getX() - c.ox(), pos.getZ() - c.oz())) return c;
        }
        return null;
    }
}
