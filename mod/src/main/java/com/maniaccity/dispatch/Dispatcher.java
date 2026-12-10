package com.maniaccity.dispatch;

import com.maniaccity.data.CityData;
import com.maniaccity.util.Levels;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.UUID;

/** Entry point for raising an emergency call: players (phone), citizens (witnessing) and mechanics all use it. */
public final class Dispatcher {
    private Dispatcher() {}

    /** Result of {@link #call}: the call and whether it was newly created. */
    public record Result(DispatchCall call, boolean created) {}

    /** Calls of the same type within 16 blocks of an unresolved one are merged into it. */
    public static Result call(ServerLevel level, DispatchType type, Vec3 pos, @Nullable UUID caller) {
        CityData data = CityData.get(level.getServer());
        String dim = Levels.dimOf(level);
        long now = level.getGameTime();
        for (DispatchCall c : data.calls) {
            if (!c.resolved && c.suspect == null && c.type == type && c.dim.equals(dim) && c.pos.distanceToSqr(pos) < 16.0D * 16.0D) {
                return new Result(c, false);
            }
        }
        DispatchCall call = new DispatchCall(type, dim, pos, now, caller);
        data.calls.add(call);
        return new Result(call, true);
    }

    /** A moving pursuit is keyed by identity, not by the coordinates of a phone call. */
    public static DispatchCall pursuit(ServerLevel level, UUID suspect, Vec3 pos) {
        CityData data = CityData.get(level.getServer());
        String dim = Levels.dimOf(level);
        for (var c : data.calls) if (!c.resolved && suspect.equals(c.suspect) && dim.equals(c.dim)) {
            c.pos = pos;
            return c;
        }
        var call = new DispatchCall(DispatchType.POLICE, dim, pos, level.getGameTime(), null);
        call.suspect = suspect;
        data.calls.add(0, call);
        return call;
    }
}
