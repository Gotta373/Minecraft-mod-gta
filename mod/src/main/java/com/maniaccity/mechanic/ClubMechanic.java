package com.maniaccity.mechanic;

import com.maniaccity.api.BaseMechanic;
import com.maniaccity.data.CityData;
import com.maniaccity.util.Levels;
import com.maniaccity.world.CityLayout;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/** The night club has a light and sound show from dusk until 18:00-ish, for players who are close enough to see it. */
public class ClubMechanic extends BaseMechanic {
    public ClubMechanic() {
        super("club");
    }

    @Override
    public void onServerTick(MinecraftServer server, long now) {
        if (now % 10 != 3) return;
        CityData data = CityData.get(server);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            ServerLevel sl = p.serverLevel();
            long t = sl.getDayTime() % 24000L;
            if (t < 13000L || t >= 19000L) continue;
            int idx = data.nearestCity(Levels.dimOf(sl), p.position(), 120.0D);
            if (idx < 0) continue;
            BlockPos c = CityLayout.of(data.cities.get(idx)).clubCenter();
            if (p.blockPosition().distSqr(c) > 70 * 70) continue;
            double x = c.getX() + 0.5D, y = c.getY() + 3.0D, z = c.getZ() + 0.5D;
            sl.sendParticles(ParticleTypes.NOTE, x, y, z, 3, 3.0D, 0.5D, 3.0D, 1.0D);
            sl.sendParticles(ParticleTypes.END_ROD, x, y + 0.5D, z, 2, 3.5D, 0.3D, 3.0D, 0.02D);
            if ((now / 10) % 2 == 0) {
                sl.playSound(null, c, SoundEvents.NOTE_BLOCK_BASEDRUM.value(), SoundSource.RECORDS, 1.5F, 0.9F);
            } else {
                sl.playSound(null, c, SoundEvents.NOTE_BLOCK_HAT.value(), SoundSource.RECORDS, 1.2F, 1.2F);
                if ((now / 20) % 4 == 1) sl.playSound(null, c, SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.RECORDS, 1.0F, 0.8F + ((now / 40) % 5) * 0.15F);
            }
        }
    }
}
