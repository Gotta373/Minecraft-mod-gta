package com.maniaccity.mechanic;

import com.maniaccity.Tuning;
import com.maniaccity.api.BaseMechanic;
import com.maniaccity.data.CityData;
import com.maniaccity.data.Evidence;
import com.maniaccity.entity.CitizenEntity;
import com.maniaccity.block.BloodBlock;
import com.maniaccity.library.EvidenceTypes;
import com.maniaccity.registry.ModBlocks;
import com.maniaccity.util.Evidences;
import com.maniaccity.util.LosHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.joml.Vector3f;

import javax.annotation.Nullable;
import java.util.UUID;

/** Blood spills on the ground, stains the killer, and leaves a trail until washed off. */
public class BloodMechanic extends BaseMechanic {
    private static final String BLOODY_KEY = "maniaccity_bloody_until";
    private static final DustParticleOptions RED = new DustParticleOptions(new Vector3f(0.6F, 0.04F, 0.04F), 1.0F);

    public BloodMechanic() {
        super("blood");
    }

    public static void markBloody(ServerPlayer p, long ticks) {
        long until = p.level().getGameTime() + ticks;
        if (until > p.getPersistentData().getLong(BLOODY_KEY)) {
            p.getPersistentData().putLong(BLOODY_KEY, until);
        }
    }

    public static boolean isBloody(ServerPlayer p) {
        return p.getPersistentData().getLong(BLOODY_KEY) > p.level().getGameTime();
    }

    /** Places up to {@code drops} blood decals around the position and records the evidence. */
    public static void spill(ServerLevel level, BlockPos at, @Nullable UUID victim, @Nullable UUID culprit, int drops) {
        BlockPos[] offsets = {BlockPos.ZERO, new BlockPos(1, 0, 0), new BlockPos(-1, 0, 0), new BlockPos(0, 0, 1), new BlockPos(0, 0, -1)};
        int placed = 0;
        for (BlockPos off : offsets) {
            if (placed >= drops) break;
            BlockPos p = at.offset(off);
            BlockState here = level.getBlockState(p);
            BlockState bloodState = ModBlocks.BLOOD.get().defaultBlockState();
            if (here.is(ModBlocks.BLOOD.get())) {
                int lvl = Math.min(3, here.getValue(BloodBlock.LEVEL) + 1);
                level.setBlock(p, here.setValue(BloodBlock.LEVEL, lvl), 3);
                placed++;
            } else if (here.canBeReplaced() && bloodState.canSurvive(level, p)) {
                level.setBlock(p, bloodState, 3);
                Evidence e = Evidences.create(level, EvidenceTypes.BLOOD, Vec3.atBottomCenterOf(p), victim, culprit);
                e.label = "blood";
                placed++;
            }
        }
    }

    @SubscribeEvent
    public void onHurt(LivingHurtEvent event) {
        if (!(event.getEntity() instanceof CitizenEntity victim) || victim.level().isClientSide) return;
        if (!(event.getSource().getEntity() instanceof ServerPlayer p)) return;
        ServerLevel level = (ServerLevel) victim.level();
        if (victim.getRandom().nextFloat() < 0.5f) {
            spill(level, victim.blockPosition(), victim.getUUID(), p.getUUID(), 1);
        }
        markBloody(p, 1200L);
    }

    @Override
    public void onServerTick(MinecraftServer server, long now) {
        if (now % 10 != 0) return;
        CityData data = null;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (!isBloody(p)) continue;
            if (p.isUnderWater() || p.isInWaterRainOrBubble()) {
                p.getPersistentData().putLong(BLOODY_KEY, 0L);
                continue;
            }
            ServerLevel level = p.serverLevel();
            level.sendParticles(RED, p.getX(), p.getY() + 1.0D, p.getZ(), 3, 0.25D, 0.4D, 0.25D, 0.0D);
            if (data == null) data = CityData.get(server);

            if (now % 60 == 0 && p.getRandom().nextFloat() < 0.4f && p.onGround()) {
                spill(level, p.blockPosition(), null, p.getUUID(), 1);
            }
            if (now % 40 == 0) {
                for (CitizenEntity c : level.getEntitiesOfClass(CitizenEntity.class, p.getBoundingBox().inflate(10.0D), x -> x.isAlive())) {
                    if (c.bloodReportCooldown > now) continue;
                    if (LosHelper.canSee(c, p.getEyePosition(), 10.0D)) {
                        c.bloodReportCooldown = now + 1200L;
                        InvestigationMechanic.schedule(level, c, null, p.getUUID(), 8f);
                    }
                }
            }
        }
    }
}
