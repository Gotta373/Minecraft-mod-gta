package com.maniaccity.mechanic;

import com.maniaccity.Tuning;
import com.maniaccity.api.BaseMechanic;
import com.maniaccity.data.CityData;
import com.maniaccity.data.CitizenRecord;
import com.maniaccity.data.Evidence;
import com.maniaccity.library.EvidenceTypes;
import com.maniaccity.util.Evidences;
import com.maniaccity.util.Levels;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

import java.util.ArrayList;

/**
 * A citizen who died out of sight and whose body never turned up is reported missing after a day.
 * Whoever they were last seen with becomes the first lead.
 */
public class MissingPersonMechanic extends BaseMechanic {
    public MissingPersonMechanic() {
        super("missing_person");
    }

    @Override
    public void onServerTick(MinecraftServer server, long now) {
        if (now % 200 != 0) return;
        CityData data = CityData.get(server);
        for (CitizenRecord r : new ArrayList<>(data.citizens.values())) {
            if (!r.dead || r.missingReported || now - r.lastSeen < Tuning.MISSING_AFTER_TICKS) continue;
            r.missingReported = true;

            boolean bodyKnown = false;
            for (Evidence e : data.evidence.values()) {
                if (r.id.equals(e.victim) && !e.destroyed && e.type.equals(EvidenceTypes.CORPSE.id())
                    && (e.reported || e.discovered)) {
                    bodyKnown = true;
                    break;
                }
            }
            if (bodyKnown) continue;

            ServerLevel level = Levels.find(server, r.dim);
            if (level == null) continue;
            java.util.UUID lead = r.lastWith != null && r.lastSeen - r.lastWithTick < 6000L ? r.lastWith : null;
            Evidence m = Evidences.create(level, EvidenceTypes.MISSING, r.pos(), r.id, lead);
            m.exposed = false;
            m.reported = true;
            m.discovered = true;
            m.label = r.name;
            data.openOrAttach(m, now);
            data.setDirty();
        }
    }
}
