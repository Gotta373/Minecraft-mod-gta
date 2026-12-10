package com.maniaccity.mechanic;

import com.maniaccity.TestVisitor;
import com.maniaccity.data.CityData;
import com.maniaccity.data.CityInfo;
import com.maniaccity.data.GrowthData;
import com.maniaccity.dispatch.DispatchCall;
import com.maniaccity.dispatch.DispatchType;
import com.maniaccity.entity.CarEntity;
import com.maniaccity.entity.CitizenEntity;
import com.maniaccity.entity.goal.HealInjuredGoal;
import com.maniaccity.library.Professions;
import com.maniaccity.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@GameTestHolder("maniaccity")
@PrefixGameTestTemplate(false)
public class EmergencyArrivalTests {
    /** FakePlayer is not in PlayerList's UUID index merely because it is in ServerLevel.players(). */
    @SuppressWarnings("unchecked")
    private static Map<UUID, ServerPlayer> playerIndex(ServerLevel sl) {
        for (var f : PlayerList.class.getDeclaredFields()) {
            String type = f.getGenericType().getTypeName();
            if (!Map.class.isAssignableFrom(f.getType()) || !type.contains("java.util.UUID")
                || !type.contains("net.minecraft.server.level.ServerPlayer")) continue;
            try {
                f.setAccessible(true);
                return (Map<UUID, ServerPlayer>) f.get(sl.getServer().getPlayerList());
            } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
        }
        throw new AssertionError("PlayerList UUID index not found");
    }

    static void registerVisitor(ServerLevel sl, ServerPlayer p) {
        sl.addNewPlayer(p);
        playerIndex(sl).put(p.getUUID(), p);
    }

    static void unregisterVisitor(ServerLevel sl, ServerPlayer p) {
        playerIndex(sl).remove(p.getUUID());
        sl.removePlayerImmediately(p, Entity.RemovalReason.DISCARDED);
    }

    private static void fixture(GameTestHelper t, java.util.function.BiConsumer<BlockPos, CityInfo> run) {
        var sl = t.getLevel();
        // Keep the city's 535-block workforce search away from residents left by other batches.
        var at = t.absolutePos(new BlockPos(16, 14, 16)).offset(500000, 80, 500000);
        // A raised, flat surface: spawning at city.gy +/-3 cannot work here.
        var city = new CityInfo(sl.dimension().location().toString(),
            at.getX() - 195, at.getZ() - 197, at.getY() - 12, 20);
        t.assertTrue(!com.maniaccity.world.CityProfile.of(city).lawless(), "police fixture must not be anarchic");
        var cd = CityData.get(sl.getServer());
        List<ChunkPos> forced = new ArrayList<>();
        List<ChunkPos> chunks = ChunkPos.rangeClosed(new ChunkPos(at.offset(-36, 0, -36)),
            new ChunkPos(at.offset(68, 0, 36))).toList();
        for (var cp : chunks) if (sl.setChunkForced(cp.x, cp.z, true)) forced.add(cp);
        for (int x = -32; x <= 64; x++) for (int z = -32; z <= 32; z++) {
            sl.setBlock(at.offset(x, -1, z), Blocks.STONE.defaultBlockState(), 2);
            for (int y = 0; y <= 3; y++) sl.setBlock(at.offset(x, y, z), Blocks.AIR.defaultBlockState(), 2);
        }
        cd.cities.add(0, city);
        t.startSequence().thenWaitUntil(() -> t.assertTrue(chunks.stream().allMatch(cp ->
            sl.areEntitiesLoaded(cp.toLong()) && sl.isPositionEntityTicking(cp.getMiddleBlockPosition(at.getY()))),
            "fixture chunks are not entity-ticking")).thenExecute(() -> {
                try { run.accept(at, city); }
                finally {
                    cd.calls.removeIf(c -> c.pos.distanceToSqr(Vec3.atBottomCenterOf(at)) < 100 * 100);
                    for (var c : sl.getEntitiesOfClass(CitizenEntity.class, new AABB(at).inflate(100))) c.discard();
                    for (var c : sl.getEntitiesOfClass(CarEntity.class, new AABB(at).inflate(100))) c.discard();
                    cd.cities.remove(city);
                    GrowthData.get(sl.getServer()).cities.remove(GrowthData.key(city));
                    for (var cp : forced) sl.setChunkForced(cp.x, cp.z, false);
                }
            }).thenSucceed();
    }

    private static void wanted(GameTestHelper t, float suspicion, boolean distant) {
        fixture(t, (at, city) -> {
            var sl = t.getLevel();
            var cd = CityData.get(sl.getServer());
            var p = new TestVisitor(sl, "Emergency", at);
            registerVisitor(sl, p);
            try {
                cd.setSuspicion(p.getUUID(), suspicion);
                t.assertTrue(DispatchMechanic.canPursue(cd, p), "wanted level did not enable pursuit");
                var call = new DispatchCall(DispatchType.POLICE, city.dim(), p.position(), sl.getGameTime() - 300, null);
                call.lastBackup = call.created;
                call.suspect = p.getUUID();
                cd.calls.add(0, call);
                CitizenEntity old = null;
                if (distant) {
                    old = ForceTests.member(sl, at.east(60), Professions.POLICE);
                    old.setNoAi(false);
                    old.setRespond(call.pos, call.id);
                    call.responders.add(old.getUUID());
                }
                var dispatch = new DispatchMechanic();
                dispatch.onServerTick(sl.getServer(), 20);
                t.assertTrue(call.responders.size() == 1,
                    "expected one bounded local backup, got " + call.responders + " time=" + sl.getGameTime()
                        + " created=" + call.created + " lastBackup=" + call.lastBackup);
                var unit = (CitizenEntity) sl.getEntity(call.responders.iterator().next());
                t.assertTrue(unit != null && unit.distanceToSqr(p) <= 32 * 32 && unit.blockPosition().getY() == at.getY()
                    && sl.noCollision(unit), "crew did not spawn safely near raised target: "
                        + (unit == null ? "null" : unit.position()) + " target=" + at);
                if (old != null) t.assertTrue(!old.isResponding() && unit != old, "distant crew blocked replacement");
                for (int i = 0; i < 10; i++) dispatch.onServerTick(sl.getServer(), 40 + i * 20);
                t.assertTrue(call.responders.size() <= Math.min(3, (cd.stars(p.getUUID()) + 1) / 2)
                    && sl.getEntitiesOfClass(CitizenEntity.class, new AABB(at).inflate(40),
                        c -> c.getPersistentData().contains(DispatchMechanic.BACKUP_UNTIL)).size() == 1,
                    "repeated dispatch flooded backup units");
                cd.setSuspicion(p.getUUID(), 0);
                dispatch.onServerTick(sl.getServer(), 260);
                t.assertTrue(call.resolved && !unit.isAlive(), "temporary officer survived pursuit cancellation");
            } finally {
                cd.suspicion.remove(p.getUUID());
                unregisterVisitor(sl, p);
            }
        });
    }

    @GameTest(template = "plot", batch = "emergency-one", timeoutTicks = 600)
    public static void oneStarGetsNearbyCrew(GameTestHelper t) { wanted(t, 20, false); }

    @GameTest(template = "plot", batch = "emergency-two", timeoutTicks = 600)
    public static void twoStarsGetNearbyCrew(GameTestHelper t) { wanted(t, 65, false); }

    @GameTest(template = "plot", batch = "emergency-three", timeoutTicks = 600)
    public static void threeStarsGetNearbyCrew(GameTestHelper t) { wanted(t, 125, false); }

    @GameTest(template = "plot", batch = "emergency-distant", timeoutTicks = 600)
    public static void distantAssignedCrewDoesNotBlockLocalBackup(GameTestHelper t) { wanted(t, 20, true); }

    @GameTest(template = "plot", batch = "emergency-corpse", timeoutTicks = 600)
    public static void visibleBodyCallsOnceButBuriedBodyDoesNot(GameTestHelper t) {
        fixture(t, (at, city) -> {
            var sl = t.getLevel();
            var cd = CityData.get(sl.getServer());
            var p = new TestVisitor(sl, "Observer", at.east(4));
            registerVisitor(sl, p);
            var body = ModEntities.CORPSE.get().create(sl);
            body.moveTo(at.getX() + .5, at.getY(), at.getZ() + .5, 0, 0);
            body.setNoGravity(true);
            sl.addFreshEntity(body);
            try {
                // ServerLevel normally increments tickCount before invoking Entity.tick.
                body.tickCount = 1; body.tick();
                body.tickCount = 1; body.tick();
                t.assertTrue(cd.calls.stream().filter(c -> c.type == DispatchType.MEDIC).count() == 1,
                    "visible body did not request exactly one merged medical call");
                cd.calls.removeIf(c -> c.type == DispatchType.MEDIC);
                sl.setBlock(at, Blocks.STONE.defaultBlockState(), 2);
                body.tickCount = 1; body.tick();
                t.assertTrue(cd.calls.stream().noneMatch(c -> c.type == DispatchType.MEDIC), "buried body revealed itself");
                t.assertTrue(body.isAlive(), "dispatch destroyed the body");
            } finally {
                sl.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
                body.discard();
                unregisterVisitor(sl, p);
            }
        });
    }

    @GameTest(template = "plot", batch = "emergency-medic", timeoutTicks = 600)
    public static void medicalBackupKeepsBodyCallAndHandsOffToAmbulance(GameTestHelper t) {
        fixture(t, (at, city) -> {
            var sl = t.getLevel();
            var cd = CityData.get(sl.getServer());
            var body = ModEntities.CORPSE.get().create(sl);
            body.moveTo(at.getX() + .5, at.getY(), at.getZ() + .5, 0, 0);
            sl.addFreshEntity(body);
            try {
                var call = new DispatchCall(DispatchType.MEDIC, city.dim(), body.position(), sl.getGameTime() - 300, null);
                call.lastBackup = call.created;
                call.arrivedTicks = 120;
                cd.calls.add(call);
                var dispatch = new DispatchMechanic();
                dispatch.onServerTick(sl.getServer(), 20);
                t.assertTrue(!call.resolved && body.isAlive() && call.responders.size() == 1,
                    "corpse-only call was prematurely closed or received no medic");
                var medic = (CitizenEntity) sl.getEntity(call.responders.iterator().next());
                t.assertTrue(medic.getProfession() == Professions.MEDIC && medic.distanceToSqr(body) <= 32 * 32,
                    "medical fallback did not arrive nearby");
                var ambulance = sl.getEntitiesOfClass(CarEntity.class, new AABB(at).inflate(40),
                    car -> car.getModel().id.equals("ambulance")).stream().findFirst().orElseThrow();
                medic.moveTo(body.getX() + 1, body.getY(), body.getZ(), 0, 0);
                var goal = new HealInjuredGoal(medic);
                t.assertTrue(goal.canUse(), "medic ignored the dispatched corpse");
                goal.start(); goal.tick();
                t.assertTrue(body.getVehicle() == medic, "medic failed to lift the corpse");
                medic.moveTo(ambulance.getX() + 1, ambulance.getY(), ambulance.getZ(), 0, 0);
                goal.tick();
                t.assertTrue(body.getVehicle() == ambulance && medic.getVehicle() == ambulance
                    && medic.getRespondCall() == null && ambulance.isDriving(), "ambulance did not take over hospital transport");
                dispatch.onServerTick(sl.getServer(), 40);
                t.assertTrue(call.resolved && body.isAlive() && ambulance.isDriving(),
                    "completed scene response interrupted transport or deleted the evidence");
            } finally { body.discard(); }
        });
    }
}
