package com.maniaccity.util;

import com.maniaccity.api.EvidenceType;
import com.maniaccity.data.CityData;
import com.maniaccity.data.Evidence;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.UUID;

public final class Evidences {
    private Evidences() {}

    public static Evidence create(ServerLevel level, EvidenceType type, Vec3 pos,
                                  @Nullable UUID victim, @Nullable UUID culprit) {
        Evidence e = new Evidence(UUID.randomUUID(), type.id(), level.dimension(), pos, level.getGameTime());
        e.victim = victim;
        e.culprit = culprit;
        CityData.get(level.getServer()).addEvidence(e);
        return e;
    }
}
