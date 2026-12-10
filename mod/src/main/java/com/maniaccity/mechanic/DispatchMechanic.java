package com.maniaccity.mechanic;

import com.maniaccity.Tuning;
import com.maniaccity.api.BaseMechanic;
import com.maniaccity.data.CityData;
import com.maniaccity.data.CityInfo;
import com.maniaccity.dispatch.DispatchCall;
import com.maniaccity.dispatch.DispatchType;
import com.maniaccity.dispatch.Dispatcher;
import com.maniaccity.entity.CitizenEntity;
import com.maniaccity.library.Professions;
import com.maniaccity.util.Levels;
import com.maniaccity.util.NearbyFire;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.UUID;

/** Prefer the city workforce; urgent calls can request a bounded, temporary local crew. */
public class DispatchMechanic extends BaseMechanic {
    public static final String BACKUP_UNTIL = "ManiacCityPursuitBackupUntil";
    private static final int PURSUIT_STARS = Tuning.STARS_TO_CHASE;
    private static final net.minecraft.server.level.TicketType<net.minecraft.world.level.ChunkPos> PATROL =
        net.minecraft.server.level.TicketType.create("maniaccity_patrol", java.util.Comparator.comparingLong(net.minecraft.world.level.ChunkPos::toLong), 100);
    public DispatchMechanic() { super("dispatch"); }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onLoss(LivingDeathEvent event) {
        if (event.getEntity() instanceof CitizenEntity c && c.level() instanceof ServerLevel sl) CityForces.loss(sl, c);
    }

    @Override public void onServerTick(MinecraftServer server, long now) {
        if (now % 20 != 0) return;
        CityData data = CityData.get(server);
        for (ServerLevel sl : server.getAllLevels()) for (var p : sl.players())
            if (canPursue(data, p))
                Dispatcher.pursuit(p.serverLevel(), p.getUUID(), p.position());
        if (now % 400 == 0) {
            for (CityInfo city : data.cities) {
                ServerLevel sl = Levels.find(server, city.dim());
                if (sl != null && sl.players().stream().anyMatch(p -> p.position().distanceToSqr(city.center()) < 450.0 * 450.0))
                    CityForces.muster(sl, city);
            }
        }
        for (DispatchCall call : data.calls) {
            if (call.resolved) continue;
            ServerLevel level = Levels.find(server, call.dim);
            if (level == null) { call.resolved = true; continue; }
            long time = level.getGameTime();
            if (call.suspect != null) {
                var p = server.getPlayerList().getPlayer(call.suspect);
                if (p == null || p.serverLevel() != level || !canPursue(data, p)) { finish(level, call); continue; }
                call.pos = p.position();
            } else if (time - call.created > Tuning.CALL_EXPIRE_TICKS) { finish(level, call); continue; }
            call.responders.removeIf(id -> {
                if (!(level.getEntity(id) instanceof CitizenEntity c) || !c.isAlive() || !call.id.equals(c.getRespondCall())) return true;
                if (call.suspect != null) c.setRespond(call.pos, call.id);
                keepPatrolActive(level,c.chunkPosition());
                if (!CityForces.regrouping(c) && !c.isBound() && !c.isNoAi()
                    && (call.suspect == null && call.type != DispatchType.MEDIC
                        || c.distanceToSqr(call.pos) < 100 || !stalled(call, c, time))) return false;
                if (call.suspect != null) call.retryOfficerAfter.put(id, time + 400L);
                freeResponder(c);
                return true;
            });
            int stars = call.suspect == null ? 0 : data.stars(call.suspect);
            int needed = call.suspect != null ? Math.min(3, (stars + 1) / 2)
                : call.type == DispatchType.POLICE ? Tuning.POLICE_UNITS : 1;
            call.retryOfficerAfter.values().removeIf(until -> until <= time);
            call.progress.keySet().retainAll(call.responders);
            boolean medicalWork = call.type == DispatchType.MEDIC && needsMedicalResponse(level, call);
            if (call.type == DispatchType.MEDIC && !medicalWork && time - call.created >= 120) {
                finish(level, call);
                continue;
            }
            if (call.responders.size() < needed && (call.lastSpawnTry == 0 || time - call.lastSpawnTry >= (call.suspect!=null?20:100))) {
                call.lastSpawnTry = time;
                assign(level, data, call, needed);
            }
            // A distant assignment must not block help forever. Replace it, rather than growing the crew.
            if ((call.suspect != null || medicalWork)
                && time - Math.max(call.created, call.lastBackup) >= (stars >= 4 ? 120L : 200L)
                && (call.responders.size() < needed || call.responders.stream().noneMatch(id ->
                    level.getEntity(id) instanceof CitizenEntity c && c.distanceToSqr(call.pos) <= 48 * 48))) {
                call.lastBackup = time;
                sendBackup(level, data, call, needed);
            }
            for (UUID id : call.responders) {
                if (level.getEntity(id) instanceof CitizenEntity c && c.distanceToSqr(call.pos) < 100) {
                    call.arrivedTicks += 20;
                    break;
                }
            }
            boolean done = switch (call.type) {
                case FIRE -> call.arrivedTicks >= 100 && level.isLoaded(BlockPos.containing(call.pos))
                    && NearbyFire.find(level, BlockPos.containing(call.pos), 10) == null;
                case MEDIC -> call.arrivedTicks >= 120 && !needsMedicalResponse(level, call);
                default -> call.arrivedTicks >= 400;
            };
            if (done && call.suspect == null) finish(level, call);
        }
        data.calls.removeIf(c -> c.resolved);
    }

    private static boolean needsCare(LivingEntity e) {
        return (e instanceof CitizenEntity || e instanceof Player) && e.isAlive() && e.getHealth() < e.getMaxHealth() - 0.5F;
    }

    private static boolean needsMedicalResponse(ServerLevel level, DispatchCall call) {
        var area = new AABB(BlockPos.containing(call.pos)).inflate(20);
        return !level.getEntitiesOfClass(LivingEntity.class, area, DispatchMechanic::needsCare).isEmpty()
            || !level.getEntitiesOfClass(com.maniaccity.entity.CorpseEntity.class, area,
                body -> body.isAlive() && (!body.isPassenger()
                    || body.getVehicle() instanceof CitizenEntity c && c.getProfession() == Professions.MEDIC)).isEmpty();
    }

    /** Called on staggered citizen ticks, rather than scanning every loaded entity together. */
    public static void witness(ServerLevel level, CitizenEntity c) {
        if (c.isPassenger() || c.isSleeping() || c.isResponding()) return;
        BlockPos fire = NearbyFire.find(level, c.blockPosition(), 8);
        if (fire != null) {
            Dispatcher.call(level, DispatchType.FIRE, net.minecraft.world.phys.Vec3.atCenterOf(fire), null);
            return;
        }
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, c.getBoundingBox().inflate(10),
            e -> e != c && needsCare(e) && e.getHealth() < e.getMaxHealth() * 0.5F)) {
            if (c.hasLineOfSight(e)) { Dispatcher.call(level, DispatchType.MEDIC, e.position(), null); break; }
        }
    }

    public static boolean canPursue(CityData data, net.minecraft.server.level.ServerPlayer p) {
        UUID id = p.getUUID();
        return p.isAlive() && !p.isCreative() && !p.isSpectator() && data.stars(id) >= PURSUIT_STARS
            && !data.trials.containsKey(id) && !data.jail.containsKey(id);
    }

    private static boolean stalled(DispatchCall call, CitizenEntity c, long now) {
        var progress = call.progress.get(c.getUUID());
        if (progress == null || progress.pos().distanceToSqr(c.position()) >= 4 || (c.distanceToSqr(call.pos) <= 10 && c.getNavigation().isInProgress())) {
            call.progress.put(c.getUUID(), new DispatchCall.Progress(c.position(), now));
            return false;
        }
        if (now - progress.since() < 240L) return false;
        call.progress.remove(c.getUUID());
        return true;
    }

    private static void freeResponder(CitizenEntity c) {
        c.clearRespond();
        if (c.getVehicle() instanceof com.maniaccity.entity.CarEntity car && car.getFirstPassenger() == c) car.parkNow();
        if (c.getPersistentData().contains(BACKUP_UNTIL)) c.discard();
    }

    private static void finish(ServerLevel level, DispatchCall call) {
        for (UUID id : call.responders) if (level.getEntity(id) instanceof CitizenEntity c && call.id.equals(c.getRespondCall())) freeResponder(c);
        call.responders.clear();
        call.resolved = true;
    }

    static void assign(ServerLevel level, CityData data, DispatchCall call, int needed) {
        var search = new AABB(BlockPos.containing(call.pos)).inflate(Tuning.RESPONDER_SEARCH);
        int idx = data.nearestCity(call.dim, call.pos, 400);
        CityInfo city = idx >= 0 ? data.cities.get(idx) : null;
        if(call.suspect!=null && city!=null && !com.maniaccity.world.CityProfile.of(city).lawless()){
            var station=com.maniaccity.world.CityLayout.of(city).serviceSpot(DispatchType.POLICE);
            keepPatrolActive(level,new net.minecraft.world.level.ChunkPos(station));
        }
        if (city != null) search = CityForces.bounds(level, city);
        if (call.suspect != null) search = search.inflate(180);
        var candidates = new ArrayList<>(level.getEntitiesOfClass(CitizenEntity.class, search,
            c -> (CityForces.available(c) || call.suspect != null && c.isResponding() && c.isAlive()
                    && !c.isBound() && c.getBoss()==null && !CityForces.regrouping(c) && data.calls.stream()
                    .anyMatch(old -> old.id.equals(c.getRespondCall()) && old.suspect == null))
                && c.getProfession().responds() == call.type && !c.isNoAi()
                && (call.suspect == null || c.getProfession() != Professions.DETECTIVE
                    && !call.retryOfficerAfter.containsKey(c.getUUID()))
                && (city == null || CityForces.belongs(city, c) || call.suspect != null && c.distanceToSqr(call.pos) <= 48 * 48)));
        candidates.sort(Comparator.comparingDouble(c -> c.distanceToSqr(call.pos)));
        for (CitizenEntity c : candidates) {
            if (call.responders.size() >= needed) break;
            if (call.suspect != null && data.stars(call.suspect) >= 4 && c.getProfession() == Professions.POLICE) c.equipForHighAlert();
            else if (call.suspect != null && data.stars(call.suspect) == 1 && c.getProfession() == Professions.POLICE
                && !c.isResponding() && level.random.nextFloat() < Tuning.BATON_CHANCE_ONE_STAR) c.equipBaton();
            if (c.isResponding()) for (var old : data.calls) if (old.id.equals(c.getRespondCall())) old.responders.remove(c.getUUID());
            c.setRespond(call.pos, call.id);
            call.responders.add(c.getUUID());
        }
    }

    private static void sendBackup(ServerLevel level, CityData data, DispatchCall call, int needed) {
        int idx = data.nearestCity(call.dim, call.pos, 400);
        CityInfo city = idx < 0 ? null : data.cities.get(idx);
        if (call.type == DispatchType.POLICE && city != null && com.maniaccity.world.CityProfile.of(city).lawless()) return;
        BlockPos target = BlockPos.containing(call.pos);
        BlockPos home = city == null ? target : com.maniaccity.world.CityLayout.of(city).serviceSpot(call.type);
        var unit = com.maniaccity.registry.ModEntities.CITIZEN.get().create(level);
        if (unit == null) return;
        for (int radius : new int[]{20, 12, 28}) for (int i = 0; i < 24; i++) {
            double angle = 2 * Math.PI * i / 24;
            int x = target.getX() + (int) Math.round(Math.cos(angle) * radius);
            int z = target.getZ() + (int) Math.round(Math.sin(angle) * radius);
            BlockPos column = new BlockPos(x, target.getY(), z);
            if (!level.isLoaded(column) || !level.areEntitiesLoaded(net.minecraft.world.level.ChunkPos.asLong(column))) continue;
            for (int dy : new int[]{0, 1, -1, 2, -2, 3, -3}) {
                BlockPos pos = column.offset(0, dy, 0);
                if (!level.getWorldBorder().isWithinBounds(pos) || !level.getFluidState(pos).isEmpty()
                    || !level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), net.minecraft.core.Direction.UP)) continue;
                unit.moveTo(x + 0.5, pos.getY(), z + 0.5, 0, 0);
                if (!level.noCollision(unit)) continue;
                unit.setOnGround(true);
                var path = unit.getNavigation().createPath(target, 1);
                if (path == null || !path.canReach()) continue;
                unit.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), net.minecraft.world.entity.MobSpawnType.EVENT, null, null);
                unit.setProfession(call.type == DispatchType.MEDIC ? Professions.MEDIC : Professions.POLICE);
                if (call.suspect != null && data.stars(call.suspect) >= 4) unit.equipForHighAlert();
                else if (call.suspect != null && data.stars(call.suspect) == 1
                    && level.random.nextFloat() < Tuning.BATON_CHANCE_ONE_STAR) unit.equipBaton();
                unit.setHome(home);
                if (CityForces.regrouping(unit)) return;
                unit.getPersistentData().putLong(BACKUP_UNTIL, level.getGameTime() + 2400L);
                unit.setRespond(call.pos, call.id);
                if (level.addFreshEntity(unit)) {
                    if (call.responders.size() >= needed) {
                        UUID farthest = call.responders.stream().max(Comparator.comparingDouble(id ->
                            level.getEntity(id) instanceof CitizenEntity c ? c.distanceToSqr(call.pos) : Double.MAX_VALUE)).orElseThrow();
                        if (level.getEntity(farthest) instanceof CitizenEntity c) freeResponder(c);
                        call.responders.remove(farthest);
                        call.progress.remove(farthest);
                        call.retryOfficerAfter.put(farthest, level.getGameTime() + 400L);
                    }
                    call.responders.add(unit.getUUID());
                    keepPatrolActive(level, unit.chunkPosition());
                    // On foot is safer than placing a vehicle through a wall, on water, or on an unsupported edge.
                    BlockPos carPos = pos.east(4);
                    if (level.hasChunksAt(carPos.offset(-3, -1, -3), carPos.offset(3, 3, 3))) {
                        var car = com.maniaccity.registry.ModEntities.CAR.get().create(level);
                        if (car != null) {
                            car.setModel(com.maniaccity.car.Cars.service(call.type == DispatchType.MEDIC ? "ambulance" : "police"));
                            car.moveTo(carPos.getX() + .5, carPos.getY(), carPos.getZ() + .5, 0, 0);
                            boolean supported = true;
                            for (int dx = -1; dx <= 1; dx++) for (int dz = -2; dz <= 2; dz++) {
                                var floor = carPos.offset(dx, -1, dz);
                                supported &= level.getBlockState(floor).isFaceSturdy(level, floor, net.minecraft.core.Direction.UP)
                                    && level.getFluidState(floor.above()).isEmpty();
                            }
                            if (supported && level.getWorldBorder().isWithinBounds(car.getBoundingBox())
                                && level.noCollision(car)) {
                                car.setHomePos(home);
                                level.addFreshEntity(car);
                            }
                        }
                    }
                }
                return;
            }
        }
    }

    private static void keepPatrolActive(ServerLevel sl,net.minecraft.world.level.ChunkPos cp){
        sl.getChunkSource().addRegionTicket(PATROL,cp,2,cp);
    }
}
