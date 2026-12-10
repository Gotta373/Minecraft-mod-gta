package com.maniaccity.mechanic;

import com.maniaccity.Tuning;
import com.maniaccity.api.BaseMechanic;
import com.maniaccity.api.Profession;
import com.maniaccity.data.HighwayData;
import com.maniaccity.entity.CitizenEntity;
import com.maniaccity.entity.PoliceDogEntity;
import com.maniaccity.library.Professions;
import com.maniaccity.registry.ModEntities;
import com.maniaccity.registry.ModItems;
import com.maniaccity.util.Levels;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.registries.ForgeRegistries;

import javax.annotation.Nullable;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * Villagers never enter the world: each one is swapped for a Citizen, and each village is classified by
 * coarse region hash into one of 3 distinct archetypes:
 * - 0: Peaceful Farming Village
 * - 1: Timber & Craft Village
 * - 2: Bandit-Ruled Outlaw Village (~32% of villages: armed bandits + bandit boss!)
 * Also registers each discovered village in {@link HighwayData} so nearby highways automatically build branch roads to it.
 */
public class VillageConversionMechanic extends BaseMechanic {
    private static final String[] NAMES_FARM = {"Берёзовка", "Лужки", "Сосновка", "Речное", "Полевое", "Ольховка", "Кленовка", "Дубровка"};
    private static final String[] NAMES_CRAFT = {"Мастерская", "Лесопилка", "Каменка", "Кузнечное", "Глиняное", "Мостовое", "Заречье"};
    private static final String[] NAMES_BANDIT = {"Гнилой Яр", "Волчья Балка", "Чёрный Лог", "Разбойное", "Вороний Хутор", "Лихолесье"};

    private record Pending(ServerLevel level, double x, double y, double z, float yaw,
                           String jobPath, @Nullable BlockPos home) {}

    private final Queue<Pending> queue = new ConcurrentLinkedQueue<>();

    public VillageConversionMechanic() {
        super("village_conversion");
    }

    /** Deterministic village archetype from world seed + 256-block region. */
    public static int villageKind(ServerLevel level, int x, int z) {
        long rx = Math.floorDiv(x, 256);
        long rz = Math.floorDiv(z, 256);
        long h = level.getSeed() ^ (rx * 341873128712L) ^ (rz * 132897987541L);
        h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
        h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
        int roll = (int) Math.floorMod(h ^ (h >>> 31), 100L);
        if (roll < 32) return 2; // Bandit-ruled village!
        return roll < 66 ? 0 : 1;
    }

    public static String villageName(ServerLevel level, int x, int z, int kind) {
        long rx = Math.floorDiv(x, 256);
        long rz = Math.floorDiv(z, 256);
        int idx = (int) Math.floorMod(rx * 31L + rz * 17L + level.getSeed(), 1000L);
        String[] pool = kind == 2 ? NAMES_BANDIT : kind == 1 ? NAMES_CRAFT : NAMES_FARM;
        return pool[idx % pool.length];
    }

    @SubscribeEvent
    public void onJoin(EntityJoinLevelEvent event) {
        if (!Tuning.CONVERT_VILLAGERS || event.getLevel().isClientSide()) return;
        if (!(event.getEntity() instanceof Villager v) || !(event.getLevel() instanceof ServerLevel level)) return;

        ResourceLocation key = ForgeRegistries.VILLAGER_PROFESSIONS.getKey(v.getVillagerData().getProfession());
        String job = key == null ? "none" : key.getPath();
        BlockPos home = v.getBrain().getMemory(MemoryModuleType.HOME).map(g -> g.pos()).orElse(v.blockPosition());
        queue.add(new Pending(level, v.getX(), v.getY(), v.getZ(), v.getYRot(), job, home));
        event.setCanceled(true);
    }

    @SubscribeEvent
    public void onStopped(ServerStoppedEvent event) {
        queue.clear();
    }

    @Override
    public void onServerTick(MinecraftServer server, long now) {
        Pending p;
        int budget = 8;
        while (budget-- > 0 && (p = queue.poll()) != null) {
            spawn(p);
        }
    }

    private static Profession roll(Profession mapped, ServerLevel level, int kind) {
        float r = level.random.nextFloat();
        if (kind == 2) {
            // Bandit-ruled village: mostly armed bandits + occasional boss, no police!
            if (r < 0.14f) return Professions.BANDIT;
            if (r < 0.68f) return Professions.BANDIT;
            return Professions.CIVILIAN;
        }
        if (mapped != Professions.CIVILIAN) return mapped;
        if (kind == 1) {
            // Craft/timber village: builders, medics, village patrol
            if (r < 0.30f) return Professions.BUILDER;
            if (r < 0.42f) return Professions.POLICE;
            if (r < 0.22f) return Professions.MEDIC;
            if (r < 0.30f) return Professions.FIREFIGHTER;
            return Professions.CIVILIAN;
        }
        // Peaceful farming village
        if (r < 0.35f) return Professions.FARMER;
        if (r < 0.43f) return Professions.POLICE;
        if (r < 0.14f) return Professions.MEDIC;
        return Professions.CIVILIAN;
    }

    private void spawn(Pending p) {
        ServerLevel level = p.level();
        BlockPos bp = BlockPos.containing(p.x(), p.y(), p.z());
        if (!level.isLoaded(bp)) return;

        int kind = villageKind(level, bp.getX(), bp.getZ());
        String vname = villageName(level, bp.getX(), bp.getZ(), kind);
        HighwayData.get(level.getServer()).registerVillage(Levels.dimOf(level), bp.getX(), bp.getY(), bp.getZ(), kind, vname);

        CitizenEntity c = ModEntities.CITIZEN.get().create(level);
        if (c == null) return;
        c.moveTo(p.x(), p.y(), p.z(), p.yaw(), 0.0F);
        c.finalizeSpawn(level, level.getCurrentDifficultyAt(c.blockPosition()), MobSpawnType.STRUCTURE, null, null);
        Profession prof = roll(Professions.fromVillager(p.jobPath()), level, kind);
        c.setProfession(prof);
        if (p.home() != null) c.setHome(p.home());

        if (prof == Professions.BANDIT) {
            c.setGang(1 + (int) Math.floorMod(bp.getX() * 7L + bp.getZ(), 3L));
            ItemStack gun = level.random.nextFloat() < 0.35F
                ? new ItemStack(ModItems.SAWED_OFF.get())
                : new ItemStack(ModItems.MAKAROV_PISTOL.get());
            c.setItemInHand(InteractionHand.MAIN_HAND, gun);
        }
        level.addFreshEntity(c);

        if (prof == Professions.POLICE && level.random.nextFloat() < Tuning.POLICE_DOG_CHANCE) {
            PoliceDogEntity dog = ModEntities.POLICE_DOG.get().create(level);
            if (dog != null) {
                dog.moveTo(p.x() + 1.0D, p.y(), p.z() + 1.0D, 0.0F, 0.0F);
                dog.setHome(c.getHome());
                level.addFreshEntity(dog);
            }
        }
    }
}
