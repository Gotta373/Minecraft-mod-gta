package com.maniaccity.mechanic;

import com.maniaccity.api.BaseMechanic;
import com.maniaccity.api.EvidenceType;
import com.maniaccity.data.CityData;
import com.maniaccity.data.Evidence;
import com.maniaccity.entity.CitizenEntity;
import com.maniaccity.library.EvidenceTypes;
import com.maniaccity.Tuning;
import com.maniaccity.util.Levels;
import com.maniaccity.util.LosHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Citizens that see exposed evidence tell the police; police officers add it to a case immediately. */
public class DiscoveryMechanic extends BaseMechanic {
    public DiscoveryMechanic() {
        super("discovery");
    }

    @Override
    public void onServerTick(MinecraftServer server, long now) {
        if (now % 20 != 0) return;
        CityData data = CityData.get(server);
        double r = Tuning.DISCOVERY_RADIUS;
        for (Evidence e : data.evidence.values()) {
            if (e.destroyed || e.discovered || e.reported) continue;
            EvidenceType t = EvidenceTypes.REGISTRY.get(e.type);
            if (t == null || !e.isVisibleNow(t, now)) continue;
            ServerLevel level = Levels.find(server, e.dim);
            if (level == null || !level.isLoaded(BlockPos.containing(e.pos()))) continue;

            Vec3 eye = e.pos().add(0.0D, 0.3D, 0.0D);
            AABB box = new AABB(e.pos(), e.pos()).inflate(r);
            List<CitizenEntity> near = level.getEntitiesOfClass(CitizenEntity.class, box, CitizenEntity::isAlive);
            for (CitizenEntity c : near) {
                if (!LosHelper.canSee(c, eye, r)) continue;
                e.reported = true;
                if (c.getProfession().isLaw()) {
                    e.discovered = true;
                    data.openOrAttach(e, now);
                } else {
                    InvestigationMechanic.schedule(level, c, e, null, 0f);
                    level.sendParticles(ParticleTypes.ANGRY_VILLAGER, c.getX(), c.getEyeY() + 0.3D, c.getZ(), 3, 0.2, 0.1, 0.2, 0.0);
                    level.playSound(null, c.blockPosition(), SoundEvents.VILLAGER_NO, SoundSource.NEUTRAL, 1.0F, 0.8F);
                }
                data.setDirty();
                break;
            }
        }
    }
}
