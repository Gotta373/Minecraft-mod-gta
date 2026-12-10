package com.maniaccity.entity;

import com.maniaccity.car.CarClass;
import com.maniaccity.car.CarDef;
import com.maniaccity.car.CarInput;
import com.maniaccity.car.Cars;
import com.maniaccity.car.Gearbox;
import com.maniaccity.data.CityData;
import com.maniaccity.data.CityInfo;
import com.maniaccity.mechanic.InvestigationMechanic;
import com.maniaccity.util.Levels;
import com.maniaccity.world.RoadRouter;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Entity;
import java.util.List;
import java.util.UUID;
import com.maniaccity.registry.ModItems;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.AABB;
import com.maniaccity.transit.BusEntity;

import javax.annotation.Nullable;

/**
 * A drivable car. Horse-like client-authoritative driving (the rider's input moves it), rams pedestrians,
 * and taking one in front of a witness is a crime. The model (class, size, seats, tank, speed) comes from the catalogue in
 * {@link Cars}; VARIANT is its index and COLOR the index in the model's paint palette.
 */
public class CarEntity extends Mob {
    private static final EntityDataAccessor<Integer> VARIANT = SynchedEntityData.defineId(CarEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> COLOR = SynchedEntityData.defineId(CarEntity.class, EntityDataSerializers.INT);
    /** The catalogue entry of this car; null only while the entity is still being constructed. */
    @Nullable private CarDef typeCache;
    private boolean stolenReported;
    /** Where this car lives. Emergency cars drive back here when a call is over. */
    @Nullable private BlockPos homePos;
    @Nullable private List<Vec3> route;
    private int routeIdx, blocked, stuck;
    private boolean returningHome;
    private long idleSince;
    private int outOfControlTicks;
    private float outOfControlDir;
    private int burnFuse;
    private int overtakeTicks;

    private static final EntityDataAccessor<Boolean> ENGINE = SynchedEntityData.defineId(CarEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> GEAR = SynchedEntityData.defineId(CarEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> FUEL = SynchedEntityData.defineId(CarEntity.class, EntityDataSerializers.FLOAT);
    private double fuelReal = com.maniaccity.Tuning.START_FUEL;
    private static final EntityDataAccessor<Float> CONDITION = SynchedEntityData.defineId(CarEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> TUNE = SynchedEntityData.defineId(CarEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> RADIO = SynchedEntityData.defineId(CarEntity.class, EntityDataSerializers.INT);
    public static final float CISTERN_CAPACITY = 1000.0F;
    private static final EntityDataAccessor<Float> CISTERN = SynchedEntityData.defineId(CarEntity.class, EntityDataSerializers.FLOAT);
    private boolean shiftLoan;
    private boolean shiftCargo;
    private UUID registration;
    public UUID registration() { return registration == null ? getUUID() : registration; }
    public void setRegistration(UUID id) { registration = id; }
    public String plate() {
        return "MC-" + registration().toString().substring(0, 6).toUpperCase(java.util.Locale.ROOT);
    }
    public String vin() {
        return "MC" + registration().toString().replace("-", "").substring(6, 21).toUpperCase(java.util.Locale.ROOT);
    }
    @Nullable private java.util.UUID owner;
    private boolean ambient;
    private int alarm;
    private static final EntityDataAccessor<Boolean> AUTO = SynchedEntityData.defineId(CarEntity.class, EntityDataSerializers.BOOLEAN);

    // measured from position changes, valid on both sides (the server never simulates a player-driven car)
    private double lastX = Double.NaN, lastZ = Double.NaN;
    private double fwdSpeed, absSpeed, prevAbsSpeed, smoothFwd;
    private int stillTicks;
    private int lugTicks, lastShiftTick, crank, hornCooldown;
    // client-side driver feedback, read by the cockpit HUD
    public float dispKmh, dispRpm, steerVis, wheelRot, wheelRotO;
    private float revs;
    private int shiftCut, lastGearSeen;

    public CarEntity(EntityType<? extends CarEntity> type, Level level) {
        super(type, level);
        setMaxUpStep(1.0F);
    }

    @Override
    protected net.minecraft.world.entity.ai.control.BodyRotationControl createBodyControl() {
        return new net.minecraft.world.entity.ai.control.BodyRotationControl(this) {
            @Override public void clientTick() { yBodyRot = getYRot(); yHeadRot = getYRot(); }
        };
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
            .add(Attributes.MAX_HEALTH, 40.0D)
            .add(Attributes.MOVEMENT_SPEED, 0.42D)
            .add(Attributes.KNOCKBACK_RESISTANCE, 1.0D);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(VARIANT, 0);
        entityData.define(COLOR, 0);
        entityData.define(ENGINE, false);
        entityData.define(GEAR, 0);
        entityData.define(AUTO, true);
        entityData.define(CONDITION, 100.0F);
        entityData.define(TUNE, 0);
        entityData.define(RADIO, 0);
        entityData.define(FUEL, com.maniaccity.Tuning.START_FUEL);
        entityData.define(CISTERN, 0.0F);
    }

    /** Index of the model in the catalogue ({@link Cars#all()}). */
    public int getVariant() { return entityData.get(VARIANT); }

    public CarDef getModel() { return typeCache != null ? typeCache : Cars.byIndex(0); }

    /** Makes this car a model of the catalogue: hit box, seats, tank and a 70% full tank follow. */
    public void setModel(CarDef d) {
        typeCache = d;
        entityData.set(VARIANT, d.index());
        fuelReal = d.tank * 0.7D;
        entityData.set(FUEL, (float) fuelReal);
        refreshDimensions();
    }

    public int getColor() { return entityData.get(COLOR); }

    /** Palette index; any number is fine, it wraps around the model's palette. */
    public void setColor(int c) { entityData.set(COLOR, Math.floorMod(c, getModel().palette.length)); }

    public int bodyRgb() {
        CarDef d = getModel();
        return d.palette[Math.floorMod(getColor(), d.palette.length)];
    }

    public float getTank() { return getModel().tank; }

    public boolean isEmergency() { return getModel().cls == CarClass.SERVICE; }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        if (VARIANT.equals(key)) {
            typeCache = Cars.byIndex(entityData.get(VARIANT));
            refreshDimensions();
        }
        super.onSyncedDataUpdated(key);
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return EntityDimensions.scalable(2.2F, getModel().hitHeight);
    }

    public boolean isEngineOn() { return entityData.get(ENGINE); }
    public void setEngine(boolean on) { entityData.set(ENGINE, on); }
    public int getGear() { return entityData.get(GEAR); }
    public boolean isAuto() { return entityData.get(AUTO); }
    public void setAuto(boolean a) { entityData.set(AUTO, a); }
    public float getCondition() { return entityData.get(CONDITION); }
    public void setCondition(float c) { entityData.set(CONDITION, Math.max(0.0F, Math.min(100.0F, c))); }
    public int getEngineLevel() { return entityData.get(TUNE) & 3; }
    public int getTireLevel() { return (entityData.get(TUNE) >> 2) & 3; }
    public void setEngineLevel(int l) { entityData.set(TUNE, (entityData.get(TUNE) & ~3) | Math.max(0, Math.min(3, l))); }
    public void setTireLevel(int l) { entityData.set(TUNE, (entityData.get(TUNE) & ~12) | (Math.max(0, Math.min(3, l)) << 2)); }
    public int getRadio() { return entityData.get(RADIO); }
    public void setRadio(int r) { entityData.set(RADIO, Math.floorMod(r, 5)); }
    @Nullable public java.util.UUID getOwner() { return owner; }
    public void setOwner(@Nullable java.util.UUID id) { this.owner = id; }
    private int showroomTier = -1;
    public int showroomTier() { return showroomTier; }
    public void setShowroomTier(int tier) { showroomTier = Math.max(-1, Math.min(2, tier)); }
    public boolean isAmbient() { return ambient; }
    public void setAmbient(boolean a) { this.ambient = a; }
    @Nullable private java.util.UUID trafficDriver;
    public void setTrafficDriver(CitizenEntity driver) { trafficDriver = driver.getUUID(); }
    private boolean disposableCrew() {
        return owner == null && showroomTier < 0 && getPassengers().stream().allMatch(e -> ambient
            && e instanceof CitizenEntity c && c.getUUID().equals(trafficDriver) && c.getBoss() == null
            && !c.isBound() && !c.hasCustomName() && !c.isVehicle());
    }
    public boolean canTow() {
        return !hasCustomName() && !isPassenger() && disposableCrew()
            && (ambient || homePos == null || !isPersistenceRequired() || blockPosition().distSqr(homePos) > 12*12);
    }
    public boolean isStolenReported() { return stolenReported; }
    public void setStolenReported(boolean v) { stolenReported = v; }
    public boolean isTanker() { return Cars.FUEL_TANKER.equals(getModel().id); }
    public float getCisternMax() { return isTanker() ? CISTERN_CAPACITY : 0.0F; }
    public float getCisternFuel() { return isTanker() ? entityData.get(CISTERN) : 0.0F; }
    public float addCisternFuel(float liters) {
        if (!isTanker()) return 0.0F;
        float cur = getCisternFuel();
        float next = Math.max(0.0F, Math.min(CISTERN_CAPACITY, cur + liters));
        entityData.set(CISTERN, next);
        return next - cur;
    }
    public boolean isShiftLoan() { return shiftLoan; }
    public void setShiftLoan(boolean v) { shiftLoan = v; }
    public boolean isShiftCargo() { return shiftCargo; }
    public void setShiftCargo(boolean v) { shiftCargo = v; }

    public float getFuel() { return entityData.get(FUEL); }

    /** Adds (or removes) fuel, clamped to the tank. Returns the litres that really went in. */
    public float addFuel(float liters) {
        double before = fuelReal;
        fuelReal = Math.max(0.0D, Math.min(getTank(), fuelReal + liters));
        entityData.set(FUEL, (float) fuelReal);
        return (float) (fuelReal - before);
    }

    public boolean isCranking() { return crank > 0; }
    public double getForwardSpeed() { return fwdSpeed; }
    public double trafficSpeed(){return smoothFwd;}
    public boolean shiftAllowed() { return tickCount - lastShiftTick >= 6; }

    public void shiftTo(int g) {
        entityData.set(GEAR, Math.max(Gearbox.REVERSE, Math.min(Gearbox.TOP, g)));
        lastShiftTick = tickCount;
    }

    /** Ignition: a short cranking phase, then the engine runs. */
    public void crank() { if (!isEngineOn() && fuelReal > 0.0D && getCondition() > 0.0F) crank = 20; }

    public void stopEngine() {
        crank = 0;
        if (isEngineOn()) {
            setEngine(false);
            level().playSound(null, blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.NEUTRAL, 0.5F, 0.6F);
        }
        if (isAuto()) entityData.set(GEAR, 0);
    }

    public void honk() {
        if (hornCooldown > 0) return;
        hornCooldown = 8;
        level().playSound(null, blockPosition(), SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.NEUTRAL, 2.0F, 0.6F);
        level().playSound(null, blockPosition(), SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.NEUTRAL, 2.0F, 0.8F);
    }

    @Nullable public BlockPos getHomePos() { return homePos; }
    public void setHomePos(@Nullable BlockPos p) { this.homePos = p; }
    public boolean isDriving() { return route != null; }

    /** Free for an NPC: nobody at the wheel, not on a trip, not occupied by a player. */
    public boolean isFreeForNpc() {
        return showroomTier < 0 && owner == null && route == null && (getPassengers().isEmpty()
            || getPassengers().stream().noneMatch(e -> e instanceof Player));
    }

    @Override
    protected boolean canAddPassenger(Entity e) {
        return getPassengers().size() < getModel().seats.length;
    }

    /** Starts driving to dest along the city roads. Returns false if there is no city to route in. */
    public boolean startRoute(ServerLevel level, Vec3 dest) {
        return startRoute(level, dest, false);
    }

    public boolean startRoute(ServerLevel level, Vec3 dest, boolean homeReturn) {
        CityData data = CityData.get(level.getServer());
        int idx = data.nearestCity(Levels.dimOf(level), position(), 500.0D);
        if (idx < 0) return false;
        CityInfo info = data.cities.get(idx);
        route = RoadRouter.route(info, position(), dest);
        routeIdx = 0;
        blocked = 0;
        stuck = 0;
        cityTraffic = false;
        returningHome = homeReturn;
        routeSpeed = 0.0D;
        routePace = 0;
        setEngine(true);
        return true;
    }

    private double routeSpeed,routePace;
    private boolean cityTraffic;

    public void startCityTraffic(List<Vec3> waypoints,double speed){
        startHighwayRoute(waypoints,speed);
        cityTraffic=true;
    }
    private float steering;

    /** Starts driving along an explicit highway polyline at the given speed (blocks/tick; 0.62 ~= 45 km/h). */
    public void startHighwayRoute(List<Vec3> waypoints, double speedBlocksPerTick) {
        if (waypoints == null || waypoints.isEmpty()) return;
        this.route = new java.util.ArrayList<>(waypoints);
        this.routeIdx = 0;
        this.blocked = 0;
        this.stuck = 0;
        this.returningHome = false;
        this.cityTraffic = false;
        this.routeSpeed = speedBlocksPerTick;
        this.routePace=0;
        setEngine(true);
    }

    /** Triggers an out-of-control swerve and crash when the driver is shot/killed while moving! */
    public void loseControl(float dirSign) {
        if (outOfControlTicks > 0) return;
        outOfControlTicks = 55;
        outOfControlDir = dirSign == 0.0F ? (getRandom().nextBoolean() ? 1.0F : -1.0F) : Math.signum(dirSign);
        route = null;
        setEngine(true);
    }

    /** Bullet / weapon hit on the vehicle chassis: sparks, smoke, fire below 15%, and full explosion at 0%! */
    public void bulletDamage(ServerLevel sl, float amount, @Nullable Entity attacker) {
        if (!isAlive()) return;
        setCondition(getCondition() - amount);
        sl.playSound(null, blockPosition(), SoundEvents.ANVIL_LAND, SoundSource.NEUTRAL, 0.55F, 1.85F);
        sl.sendParticles(net.minecraft.core.particles.ParticleTypes.CRIT, getX(), getY() + 0.9D, getZ(), 6, 0.6, 0.3, 0.6, 0.15);
        float cnd = getCondition();
        if (cnd <= 0.0F) {
            explodeCar(sl);
        } else if (cnd < 15.0F && burnFuse == 0) {
            burnFuse = 45; // 2.2 seconds of roaring fire before detonation!
            sl.playSound(null, blockPosition(), SoundEvents.FIRECHARGE_USE, SoundSource.NEUTRAL, 1.2F, 0.7F);
        }
    }

    private void explodeCar(ServerLevel sl) {
        if (!isAlive()) return;
        for (Entity p : new java.util.ArrayList<>(getPassengers())) {
            p.stopRiding();
            if (p instanceof LivingEntity le) le.hurt(sl.damageSources().explosion(this, this), 18.0F);
        }
        sl.sendParticles(net.minecraft.core.particles.ParticleTypes.EXPLOSION_EMITTER, getX(), getY() + 1.0D, getZ(), 2, 0.5, 0.5, 0.5, 0.0);
        sl.sendParticles(net.minecraft.core.particles.ParticleTypes.LARGE_SMOKE, getX(), getY() + 1.0D, getZ(), 25, 1.2, 0.8, 1.2, 0.06);
        sl.explode(this, getX(), getY() + 0.8D, getZ(), 3.2F, Level.ExplosionInteraction.NONE);
        discard();
    }

    /** Brings an NPC-driven vehicle to a full stop and safely disembarks all passengers with brief dismount protection. */
    public void parkNow() {
        route = null;
        blocked = 0;
        stuck = 0;
        returningHome = false;
        setEngine(false);
        setDeltaMovement(Vec3.ZERO);
        idleSince = level().getGameTime();
        List<Entity> riders = new java.util.ArrayList<>(getPassengers());
        ejectPassengers();
        double baseAngle = Math.toRadians(getYRot());
        for (int i = 0; i < riders.size(); i++) {
            Entity e = riders.get(i);
            if (e instanceof CorpseEntity body) {
                // Delivered to hospital morgue!
                if (homePos != null && blockPosition().distSqr(homePos) < 256.0D) body.collect();
                continue;
            }
            if (!(e instanceof LivingEntity le)) continue;
            // Place safely beside the vehicle on the sidewalk/road (never inside the car or a wall)
            double side = (i % 2 == 0) ? 1.8D : -1.8D;
            double sx = getX() + Math.cos(baseAngle) * side;
            double sz = getZ() + Math.sin(baseAngle) * side;
            BlockPos probe = BlockPos.containing(sx, getY() + 0.5D, sz);
            if (!level().getBlockState(probe).isSolid()) {
                le.teleportTo(sx, getY() + 0.1D, sz);
            } else {
                le.teleportTo(getX(), getY() + 0.2D, getZ());
            }
            le.invulnerableTime = 40;
            le.fallDistance = 0.0F;
        }
    }

    private void arrive() {
        if (ambient && disposableCrew()) { // street traffic just drives off the map
            route = null;
            blocked = 0;
            returningHome = false;
            setEngine(false);
            getPassengers().forEach(Entity::discard);
            discard();
            return;
        }
        parkNow();
    }

    /** Autopilot: follows the route waypoints, brakes for people and cars ahead. */
    private void driveRoute() {
        if (route == null || routeIdx >= route.size()) {
            arrive();
            return;
        }
        // Never allow an empty ghost car to keep driving unless explicitly returning home empty
        if (!returningHome && getPassengers().isEmpty()) {
            parkNow();
            return;
        }
        double dx, dz, dist;
        while (true) {
            Vec3 t = route.get(routeIdx);
            dx = t.x - getX(); dz = t.z - getZ();
            dist = Math.hypot(dx,dz);
            if (dist >= 1.3D) break;
            if (++routeIdx == route.size()) { arrive(); return; }
        }
        float want = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float diff = Mth.wrapDegrees(want - getYRot());
        float yaw = Mth.approachDegrees(getYRot(),want,(float)Math.min(11,2.5+Math.abs(diff)*.24));
        setYRot(yaw);
        yBodyRot = yaw;
        yHeadRot = yaw;
        double rad = Math.toRadians(yaw);
        double fx = -Math.sin(rad), fz = Math.cos(rad);
        boolean emergency = isEmergency() && !returningHome && !getPassengers().isEmpty();
        double cruise = routeSpeed > 0.0D ? routeSpeed : (emergency ? 0.46D : 0.32D);
        double target=Math.min(cruise,Math.max(.14,cruise/(1+Math.abs(diff)/48.)));
        if(routeIdx==route.size()-1)target=Math.min(target,Math.sqrt(.14*Math.max(0,dist-1)));
        if(cityTraffic){
            double clear=cityLaneClearance(fx,fz);
            // Gradual braking toward a safe following gap; hard cap if something enters the lane late.
            double safe=Math.sqrt(.09*.09+2*.09*clear)-.09;
            target=Math.min(target,safe);
            routePace=Math.min(safe,routePace+Mth.clamp(target-routePace,-.075,.033));
            if(routePace<.015){stuck=0;return;}
            double bx=getX(),bz=getZ();
            move(MoverType.SELF,new Vec3(fx*routePace,-.2,fz*routePace));
            if(Math.abs(getX()-bx)+Math.abs(getZ()-bz)<.01){
                routePace=0;
                if(++stuck>100&&disposableCrew())arrive();
            }else stuck=0;
            return;
        }
        double speed=routePace+=Mth.clamp(target-routePace,-.075,.033);
        if (emergency && tickCount % 8 == 0) {
            level().playSound(null, blockPosition(), SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.NEUTRAL,
                1.6F, (tickCount / 8) % 2 == 0 ? 1.55F : 1.05F);
        }

        net.minecraft.world.phys.AABB ahead = new net.minecraft.world.phys.AABB(
            getX() + fx * 3.2D - 0.85D, getY(), getZ() + fz * 3.2D - 0.85D,
            getX() + fx * 3.2D + 0.85D, getY() + 2.0D, getZ() + fz * 3.2D + 0.85D);
        List<LivingEntity> blockers = level().getEntitiesOfClass(LivingEntity.class, ahead,
            e -> e != this && !hasPassenger(e) && !(e instanceof CitizenEntity c && c.isPassenger())
                && !(e instanceof CarEntity && e.distanceToSqr(this) < 9.0D));
        if (!blockers.isEmpty() && overtakeTicks == 0) {
            if (++blocked % 30 == 1) {
                level().playSound(null, blockPosition(), SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.NEUTRAL, 1.0F, 0.5F);
            }
            if (emergency && blocked > 20) {
                for (LivingEntity b : blockers) {
                    if (b instanceof CitizenEntity) b.push(Math.cos(rad) * 0.6D, 0.15D, Math.sin(rad) * 0.6D);
                }
            }
            // Wait politely ~1.25s, then change lanes to overtake the obstacle!
            if (blocked >= 25 && blockers.stream().allMatch(b->b instanceof CarEntity)) {
                overtakeTicks = 36;
                blocked = 0;
            } else {
                routePace=0;return;
            }
        }
        if (blockers.isEmpty()) blocked = 0;
        double bx = getX(), bz = getZ();
        if (overtakeTicks > 0) {
            overtakeTicks--;
            // Smooth S-curve: steer left into passing lane for first 12 ticks, pass straight for 14 ticks, merge back right for last 10 ticks
            double lat = overtakeTicks > 24 ? 0.19D : (overtakeTicks < 10 ? -0.19D : 0.0D);
            double lx = Math.cos(rad), lz = Math.sin(rad);
            double oSpd = Math.min(speed, 0.28D);
            move(MoverType.SELF, new Vec3(fx * oSpd + lx * lat, -0.2D, fz * oSpd + lz * lat));
        } else {
            move(MoverType.SELF, new Vec3(fx * speed, -0.2D, fz * speed));
        }
        if (Math.abs(getX() - bx) + Math.abs(getZ() - bz) < 0.02D) {
            if (++stuck > 50) { // wall or fence: skip this waypoint
                stuck = 0;
                routeIdx++;
            }
        } else {
            stuck = 0;
        }
    }

    private double cityLaneClearance(double fx,double fz){
        final double look=7;
        AABB me=getBoundingBox();
        var forward=new Vec3(fx,0,fz);
        var side=new Vec3(-fz,0,fx);
        double myFront=(me.getXsize()*Math.abs(fx)+me.getZsize()*Math.abs(fz))*.5;
        double myWidth=getBbWidth()*.5;
        double clear=look;
        var region=me.expandTowards(forward.scale(look+1)).inflate(.35,.15,.35);
        for(var e:level().getEntities(this,region,e->e.isAlive()&&!e.isSpectator()&&!e.isPassenger()
            &&(e instanceof BusEntity||e instanceof CarEntity
                ||e instanceof LivingEntity&&!(e instanceof net.minecraft.world.entity.decoration.ArmorStand)))){
            AABB box=e.getBoundingBox();
            Vec3 rel=box.getCenter().subtract(me.getCenter());
            double along=rel.dot(forward);
            if(along<=0)continue;
            double front=(box.getXsize()*Math.abs(fx)+box.getZsize()*Math.abs(fz))*.5;
            double width=(box.getXsize()*Math.abs(fz)+box.getZsize()*Math.abs(fx))*.5;
            if(Math.abs(rel.dot(side))<=width+myWidth+.15)
                clear=Math.min(clear,Math.max(0,along-front-myFront-.65));
        }
        return clear;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide || !(level() instanceof ServerLevel sl)) return;
        if (getControllingPassenger() instanceof Player) {
            route = null;
            return;
        }
        // Burning fuse countdown -> detonation!
        if (burnFuse > 0) {
            if (burnFuse % 3 == 0) {
                sl.sendParticles(net.minecraft.core.particles.ParticleTypes.FLAME, getX(), getY() + 1.0D, getZ(), 6, 0.6, 0.4, 0.6, 0.04);
                sl.sendParticles(net.minecraft.core.particles.ParticleTypes.LARGE_SMOKE, getX(), getY() + 1.3D, getZ(), 4, 0.4, 0.3, 0.4, 0.03);
            }
            if (--burnFuse <= 0) {
                explodeCar(sl);
                return;
            }
        }
        // Out-of-control swerve when driver was shot: veers sideways & crashes into the first wall/car!
        if (outOfControlTicks > 0) {
            outOfControlTicks--;
            float yaw = getYRot() + outOfControlDir * 2.6F;
            setYRot(yaw);
            yBodyRot = yaw;
            yHeadRot = yaw;
            double rad = Math.toRadians(yaw);
            double fx = -Math.sin(rad), fz = Math.cos(rad);
            double spd = 0.42D * (0.4D + 0.6D * (outOfControlTicks / 55.0D));
            double bx = getX(), bz = getZ();
            move(MoverType.SELF, new Vec3(fx * spd, -0.2D, fz * spd));
            if (tickCount % 3 == 0) {
                sl.sendParticles(net.minecraft.core.particles.ParticleTypes.LARGE_SMOKE, getX(), getY() + 0.6D, getZ(), 2, 0.3, 0.2, 0.3, 0.02);
            }
            double moved = Math.hypot(getX() - bx, getZ() - bz);
            boolean hitCar = !sl.getEntitiesOfClass(CarEntity.class, getBoundingBox().inflate(0.3D), e -> e != this && e.isAlive()).isEmpty();
            if (horizontalCollision || moved < spd * 0.35D || hitCar) {
                outOfControlTicks = 0;
                setEngine(false);
                sl.playSound(null, blockPosition(), SoundEvents.IRON_GOLEM_DAMAGE, SoundSource.NEUTRAL, 1.8F, 0.55F);
                sl.sendParticles(net.minecraft.core.particles.ParticleTypes.EXPLOSION, getX(), getY() + 0.8D, getZ(), 3, 0.5, 0.3, 0.5, 0.0);
                bulletDamage(sl, 45.0F, null);
                return;
            }
            if (outOfControlTicks == 0) setEngine(false);
            return;
        }
        if (route != null) {
            driveRoute();
            return;
        }
        if (isEngineOn() && getControllingPassenger() == null) stopEngine();
        long now = sl.getGameTime();
        // Auto-cleanup: if an old save already has >2 duplicate idle service cars piled together, discard excess ones
        if (isEmergency() && owner == null && showroomTier < 0 && getPassengers().isEmpty() && (now + getId()) % 100 == 0) {
            String myId = getModel().id;
            List<CarEntity> dupes = sl.getEntitiesOfClass(CarEntity.class, getBoundingBox().inflate(16.0D),
                e -> e != this && e.isAlive() && e.owner == null && e.showroomTier < 0 && e.isEmergency() && e.getModel().id.equals(myId) && e.getPassengers().isEmpty());
            if (dupes.size() >= 2) {
                discard();
                return;
            }
        }
        // emergency cars go home when the scene is cleared
        if (isEmergency() && homePos != null && getPassengers().isEmpty() && now - idleSince > 900L
            && now % 20 == 0 && blockPosition().distSqr(homePos) > 64.0D) {
            startRoute(sl, Vec3.atBottomCenterOf(homePos), true);
        }
    }

    // ---- ownership & interaction ----

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (level().isClientSide) return InteractionResult.SUCCESS;
        if (showroomTier >= 0 && player instanceof net.minecraft.server.level.ServerPlayer buyer) {
            com.maniaccity.phone.ShopService.openShowroom(buyer, this);
            return InteractionResult.CONSUME;
        }
        ItemStack held = player.getItemInHand(hand);
        if (held.getItem() instanceof com.maniaccity.item.FuelCanItem) {
            com.maniaccity.item.FuelCanItem.pour(player,held,this);
            return InteractionResult.CONSUME;
        }
        if (held.is(ModItems.OIL_BARREL.get()) && !player.isSecondaryUseActive()) { // pour crude into tanker cistern or car tank
            if (isEngineOn()) {
                player.displayClientMessage(Component.translatable("msg.maniaccity.pump_engine_on"), true);
            } else if (isTanker() && !shiftLoan && !shiftCargo && !com.maniaccity.phone.CityJobs.assigned(this)
                && getCisternMax() - getCisternFuel() >= com.maniaccity.Tuning.LITERS_PER_BARREL) {
                float added = addCisternFuel(com.maniaccity.Tuning.LITERS_PER_BARREL);
                if (!player.getAbilities().instabuild) held.shrink(1);
                level().playSound(null, blockPosition(), SoundEvents.BUCKET_EMPTY, SoundSource.NEUTRAL, 1.0F, 0.65F);
                player.displayClientMessage(Component.translatable("msg.maniaccity.cistern_loaded",
                    Math.round(added), Math.round(getCisternFuel()), Math.round(getCisternMax())), true);
            } else if (getTank() - getFuel() < com.maniaccity.Tuning.LITERS_PER_BARREL) {
                player.displayClientMessage(Component.translatable("msg.maniaccity.pump_full"), true);
            } else {
                addFuel(com.maniaccity.Tuning.LITERS_PER_BARREL);
                if (!player.getAbilities().instabuild) held.shrink(1);
                level().playSound(null, blockPosition(), SoundEvents.BUCKET_EMPTY, SoundSource.NEUTRAL, 1.0F, 0.7F);
            }
            return InteractionResult.CONSUME;
        }
        if (player.isSecondaryUseActive()) { // pick the car up (only your own empty non-service car)
            if (isTanker() && !shiftLoan && (getCisternFuel() > 0 || com.maniaccity.phone.CityJobs.assigned(this))) {
                player.displayClientMessage(Component.translatable("msg.maniaccity.tanker_unload_first"), true);
                return InteractionResult.CONSUME;
            }
            if (isEmergency() || ambient || shiftLoan || !getPassengers().isEmpty()) {
                if (shiftLoan) player.displayClientMessage(Component.translatable("msg.maniaccity.tanker_company_owned"), true);
                return shiftLoan ? InteractionResult.CONSUME : InteractionResult.PASS;
            }
            if (owner != null && !owner.equals(player.getUUID()) && !player.getAbilities().instabuild) return InteractionResult.PASS;
            ItemStack drop = new ItemStack(itemForVariant());
            CompoundTag tag = drop.getOrCreateTag();
            tag.putUUID("Registration", registration());
            tag.putInt("Color", getColor());
            tag.putFloat("Fuel", (float) fuelReal);
            tag.putFloat("Condition", getCondition());
            tag.putInt("EngineLevel", getEngineLevel());
            tag.putInt("TireLevel", getTireLevel());
            tag.putInt("Radio", getRadio());
            tag.putBoolean("Auto", isAuto());
            if (!player.getInventory().add(drop)) spawnAtLocation(drop);
            discard();
            return InteractionResult.CONSUME;
        }
        boolean wasEmpty = getPassengers().isEmpty();
        if (getPassengers().size() < getModel().seats.length && player.startRiding(this)) {
            if (wasEmpty && !isEmergency() && alarm == 0 && (owner != null ? !owner.equals(player.getUUID()) : getRandom().nextFloat() < 0.4F)) {
                alarm = 160; // car alarm: the neighbourhood hears it
                CityData.get(player.getServer()).addSuspicion(player.getUUID(), 0.3F);
            }
            if (wasEmpty) {
                setEngine(false);
                crank = 0;
                entityData.set(GEAR, 0);
                player.displayClientMessage(Component.translatable("msg.maniaccity.car_controls"), true);
            }
            if (wasEmpty && !player.getUUID().equals(owner) && !stolenReported && level() instanceof ServerLevel sl) {
                stolenReported = true;
                float weight = isEmergency() ? 25f : 12f;
                for (CitizenEntity w : sl.getEntitiesOfClass(CitizenEntity.class, getBoundingBox().inflate(20.0D),
                    c -> c.isAlive() && !(c.isPassenger()) && c.hasLineOfSight(player))) {
                    InvestigationMechanic.schedule(sl, w, null, player.getUUID(), weight);
                }
            }
            return InteractionResult.CONSUME;
        }
        return InteractionResult.PASS;
    }

    private net.minecraft.world.item.Item itemForVariant() {
        return ModItems.carItem(getModel());
    }

    // ---- driving ----

    @Nullable
    @Override
    public LivingEntity getControllingPassenger() {
        return getFirstPassenger() instanceof Player p ? p : null;
    }

    @Override
    public boolean isPushable() { return false; }

    @Override
    public boolean canBeLeashed(Player player) { return false; }

    @Override
    public boolean removeWhenFarAway(double dist) { return false; }

    @Override
    public boolean isInvulnerableTo(DamageSource src) {
        return !src.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY) && !src.is(net.minecraft.tags.DamageTypeTags.IS_FALL) ? true : super.isInvulnerableTo(src);
    }

    // ---- seats ----

    @Override
    public double getPassengersRidingOffset() { return 0.0D; }

    @Override
    protected void positionRider(Entity p, Entity.MoveFunction cb) {
        if (!hasPassenger(p)) return;
        int idx = Math.max(0, getPassengers().indexOf(p));
        float[][] seats = getModel().seats;
        float[] seat = seats[Math.min(idx, seats.length - 1)]; // {x (left is +), z, hip height}; seat 0 is the driver
        double r = Math.toRadians(getYRot());
        double x = getX() - Math.sin(r) * seat[1] + Math.cos(r) * seat[0];
        double z = getZ() + Math.cos(r) * seat[1] + Math.sin(r) * seat[0];
        cb.accept(p, x, getY() + seat[2] - 0.703D, z); // the model sits with its hip 0.703 above its feet
        if (!(p instanceof Player)) {
            p.setYRot(getYRot());
            p.setYHeadRot(getYRot());
        }
    }

    // ---- driving physics (runs on the driver's client, like a horse) ----

    @Override
    public void travel(Vec3 input) {
        LivingEntity driver = getControllingPassenger();
        if (!isVehicle() || driver == null) {
            super.travel(input);
            return;
        }
        if (!isControlledByLocalInstance()) {
            setDeltaMovement(Vec3.ZERO);
            return;
        }
        int gear = getGear();
        boolean on = isEngineOn();
        float zza = driver.zza, xxa = driver.xxa;
        boolean hb = CarInput.handbrake;
        boolean gas = gear == Gearbox.REVERSE ? zza < 0 : zza > 0;
        boolean brake = gear == Gearbox.REVERSE ? zza > 0 : zza < 0;
        if (gear != lastGearSeen) { shiftCut = isAuto() ? 0 : 2; lastGearSeen = gear; }
        if (shiftCut > 0) shiftCut--;

        double yr = Math.toRadians(getYRot());
        double fx = -Math.sin(yr), fz = Math.cos(yr), lx = Math.cos(yr), lz = Math.sin(yr);
        Vec3 v = getDeltaMovement();
        double vf = v.x * fx + v.z * fz, vl = v.x * lx + v.z * lz;
        int eng = getEngineLevel(), tires = getTireLevel();
        float cond = getCondition();
        CarDef def = getModel();
        double scale = (1.0D + 0.05D * eng) * def.speed;          // tuned engines reach a higher top speed
        double power = (1.0D + 0.12D * eng) * def.power * (cond < 30.0F ? 0.5D + cond / 60.0D : 1.0D);
        double max = Gearbox.max(gear) * scale;

        // engine force
        if (on && gear != Gearbox.NEUTRAL && shiftCut == 0 && gas) {
            int dir = gear < 0 ? -1 : 1;
            double ratio = Math.abs(vf) / max;
            double torque = (ratio < 0.10D && gear >= 3) ? 0.3D : 1.0D;
            if (dir * vf < max) vf += dir * Gearbox.accel(gear) * power * Gearbox.torqueFactor(gear, vf / scale) * torque;
        } else if (gear != Gearbox.NEUTRAL) {
            vf -= Math.signum(vf) * Math.min(Math.abs(vf), on ? 0.003D : 0.006D); // engine braking
        }
        if (on && gear != Gearbox.NEUTRAL && Math.abs(vf) > max * 1.05D) { // over-rev: gently hold speed near gear limit
            vf -= Math.signum(vf) * Math.min(Math.abs(vf) - max, 0.012D);
        }
        // brakes, handbrake, drag
        double brakePower = 0.045D * (1.0D + 0.1D * tires);
        if (brake) vf = Math.abs(vf) < brakePower ? 0.0D : vf - Math.signum(vf) * brakePower;
        if (hb) vf = Math.abs(vf) < 0.025D ? 0.0D : vf - Math.signum(vf) * 0.025D;
        vf *= 0.9985D;
        vf -= vf * Math.abs(vf) * 0.00045D;

        // steering and grip
        float rate = (float) (5.0D * Math.min(1.0D, Math.abs(vf) / 0.25D) / (1.0D + Math.abs(vf) * 1.6D));
        if (hb) rate *= 1.4F;
        // Ease into steering lock and unwind a little faster when released, particularly at highway speed.
        steering=Mth.approach(steering,xxa,Math.abs(xxa)<.01F?.25F:(float)(.22/(1+.48*Math.abs(vf))));
        float dyaw = Math.abs(vf) < 0.01D ? 0.0F : -steering * rate * (float) Math.signum(vf);
        float yaw = getYRot() + dyaw;
        // yRotO is NOT overwritten: Entity.baseTick has already stored last tick's heading in it, and the renderer
        // interpolates between the two. Overwriting it made the body turn in 20 Hz steps (the jerky camera).
        setYRot(yaw);
        yBodyRot = yaw;
        yHeadRot = yaw;
        setXRot(0.0F);
        // The driver's view follows the car's turn on the client, see CarCamera (it keeps the camera smooth
        // and behind the car); here only the body is kept in line with the seat.
        if (driver instanceof Player) driver.setYBodyRot(yaw);
        double grip = hb ? 0.90D : (Math.abs(vf) > 1.0D && Math.abs(xxa) > 0.5F ? 0.6D - 0.05D * tires : 0.35D - 0.04D * tires);
        vl *= grip;
        // re-project the velocity on the new heading so the car keeps its momentum
        double nr = Math.toRadians(yaw);
        double nfx = -Math.sin(nr), nfz = Math.cos(nr), nlx = Math.cos(nr), nlz = Math.sin(nr);
        double vx = nfx * vf + nlx * vl, vz = nfz * vf + nlz * vl;
        double limiter = def.driveScale(vx, vz);
        vx *= limiter;
        vz *= limiter;
        double vy = onGround() ? -0.1D : Math.max(-2.4D, (getDeltaMovement().y - 0.08D) * 0.98D);
        double x0 = getX(), z0 = getZ();
        move(MoverType.SELF, new Vec3(vx, vy, vz));
        Vec3 after = getDeltaMovement();
        // Crash detection runs HERE, on the driver's client, where the game itself says whether the car hit a block
        // (horizontalCollision) and how far it really got. The server only sees the positions the client reports, which
        // arrive unevenly and stall while chunks load: judging a crash from them hurt the car on a straight empty road,
        // the more the faster the car went. A 1-block step up is not a collision (the game steps over it).
        if (level().isClientSide && horizontalCollision) {
            double expected = Math.hypot(vx, vz), moved = Math.hypot(getX() - x0, getZ() - z0);
            double lost = expected - moved;
            if (expected > 0.5D && lost > 0.35D && tickCount - lastCrashSent > 15) {
                lastCrashSent = tickCount;
                net.minecraft.nbt.CompoundTag t = new net.minecraft.nbt.CompoundTag();
                t.putInt("car", getId());
                t.putDouble("loss", lost);
                com.maniaccity.net.Net.sendToServer("car_crash", t);
            }
        }
        double nextVy = verticalCollision ? 0.0D : vy;
        setDeltaMovement(horizontalCollision ? new Vec3(after.x, nextVy, after.z) : new Vec3(vx, nextVy, vz));

        // instrument feedback
        double target = !on ? 0.0D : (gear == Gearbox.NEUTRAL || shiftCut > 0)
            ? Gearbox.IDLE_RPM + (zza != 0 ? 4200.0D : 0.0D) : Gearbox.rpm(gear, vf / scale) + (gas ? 150.0D : 0.0D);
        revs += (float) ((target - revs) * 0.3D);
        dispRpm = revs;
        dispKmh = (float) (Math.hypot(getX()-x0,getZ()-z0) * Gearbox.KMH);
        steerVis += (-steering * 90.0F - steerVis) * 0.3F;
        calculateEntityAnimation(false);
    }

    private int lastCrashSent = -100;
    private int lastCrashTick = -100;

    @Override
    public void tick() {
        // The shift may have ended while this chunk was unloaded.
        if ((shiftLoan || shiftCargo) && !level().isClientSide && !com.maniaccity.phone.CityJobs.assigned(this)) {
            if (shiftLoan) { ejectPassengers(); discard(); return; }
            addCisternFuel(-getCisternFuel());
            setShiftCargo(false);
        }
        if (Double.isNaN(lastX)) { lastX = getX(); lastZ = getZ(); }
        super.tick();
        double dx = getX() - lastX, dz = getZ() - lastZ;
        lastX = getX();
        lastZ = getZ();
        double r = Math.toRadians(getYRot());
        prevAbsSpeed = absSpeed;
        absSpeed = Math.sqrt(dx * dx + dz * dz);
        fwdSpeed = dx * -Math.sin(r) + dz * Math.cos(r);
        if (absSpeed > 6.5D) { absSpeed = 0; fwdSpeed = 0; prevAbsSpeed = 0; smoothFwd = 0; } // teleport, not driving
        if (absSpeed > 1.0e-4D) {
            smoothFwd = fwdSpeed;
            stillTicks = 0;
        } else if (++stillTicks >= 4) {
            smoothFwd *= 0.5D;
            if (Math.abs(smoothFwd) < 0.005D) smoothFwd = 0.0D;
        }
        if (hornCooldown > 0) hornCooldown--;

        if (level().isClientSide) {
            if (getControllingPassenger() == null && absSpeed > 0.04D) {
                float travelYaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
                float aligned = Mth.approachDegrees(getYRot(), travelYaw, 18.0F);
                setYRot(aligned);
                yBodyRot = aligned;
                yHeadRot = aligned;
            }
            wheelRotO = wheelRot;
            wheelRot += (float) (fwdSpeed / getModel().wheelRadius);
            return;
        }
        if (crank > 0) {
            if (crank % 4 == 0) level().playSound(null, blockPosition(), SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.NEUTRAL, 0.8F, 0.5F);
            if (--crank == 0) {
                setEngine(true);
                level().playSound(null, blockPosition(), SoundEvents.FIRECHARGE_USE, SoundSource.NEUTRAL, 0.6F, 0.7F);
            }
        }
        if (isEngineOn() && tickCount % 4 == 0) {
            int g = Math.max(1, getGear());
            float pitch = 0.5F + (float) Math.min(1.0D, absSpeed / Gearbox.max(g)) * 1.1F;
            level().playSound(null, blockPosition(), SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.NEUTRAL, 0.5F, pitch);
        }
        if (ambient && tickCount == 5 && route == null && !disposableCrew() && !hasPassenger(e -> e instanceof Player))
            parkNow(); // old saves didn't identify their traffic driver; let passengers leave safely
        if ((tickCount + getId()) % 40 == 0 && level() instanceof ServerLevel sl && canTow()
            && StreetCleanup.outOfSight(sl,this)) {
            getPassengers().forEach(Entity::discard);
            discard();
            return;
        }
        if (alarm > 0) {
            if (alarm % 10 == 0) level().playSound(null, blockPosition(), SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.NEUTRAL, 2.0F, alarm % 20 == 0 ? 1.4F : 0.9F);
            alarm--;
        }
        float cnd = getCondition();
        if (cnd < 35.0F && isEngineOn() && tickCount % 5 == 0 && level() instanceof ServerLevel smoke) {
            smoke.sendParticles(cnd < 15.0F ? net.minecraft.core.particles.ParticleTypes.FLAME : net.minecraft.core.particles.ParticleTypes.LARGE_SMOKE,
                getX() - Math.sin(Math.toRadians(getYRot())) * 1.0D, getY() + 1.0D, getZ() + Math.cos(Math.toRadians(getYRot())) * 1.0D, 2, 0.15D, 0.1D, 0.15D, 0.01D);
        }
        if (!(getControllingPassenger() instanceof Player driver)) return;
        serverDriveLogic(driver);
        if (isEngineOn()) { // burn fuel: idling plus speed
            fuelReal = Math.max(0.0D, fuelReal - (0.0004D + absSpeed * 0.004D) * getModel().thirst);
            if (Math.abs(fuelReal - getFuel()) >= 0.1D || fuelReal == 0.0D) entityData.set(FUEL, (float) fuelReal);
            if (fuelReal <= 0.0D) {
                stopEngine();
                driver.displayClientMessage(Component.translatable("msg.maniaccity.car_empty"), true);
            } else if (fuelReal < 6.0D && tickCount % 200 == 0) {
                driver.displayClientMessage(Component.translatable("msg.maniaccity.car_low_fuel"), true);
            }
        }
        // run people over
        if (absSpeed > 0.18D) {
            Vec3 dir = new Vec3(dx, 0, dz).normalize();
            for (LivingEntity e : level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(0.35D),
                t -> t != this && t != driver && !(t instanceof CarEntity) && !t.isPassengerOfSameVehicle(this))) {
                e.hurt(level().damageSources().playerAttack(driver), (float) (absSpeed * 28.0D));
                setCondition(getCondition() - 1.5F);
                e.push(dir.x * 0.8D, 0.3D, dir.z * 0.8D);
            }
        }
    }

    /**
     * A crash reported by the driver's client (see travel): damage to the driver and the car, a bang, the engine may die.
     * The server checks only that it is plausible and not a repeat.
     */
    public void crash(Player driver, double loss) {
        if (level().isClientSide || tickCount - lastCrashTick < 15 || !Double.isFinite(loss)) return;
        lastCrashTick = tickCount;
        loss = Math.max(0.0D, Math.min(2.0D, loss));
        driver.hurt(level().damageSources().flyIntoWall(), (float) (loss * 14.0D));
        setCondition(getCondition() - (float) (loss * 45.0D));
        if (getCondition() <= 0.0F || loss > 0.7D) stopEngine();
        level().playSound(null, blockPosition(), SoundEvents.IRON_GOLEM_DAMAGE, SoundSource.NEUTRAL, 1.5F, 0.6F);
    }

    /** Automatic shifting, stalling of the manual box. */
    private void serverDriveLogic(Player driver) {
        boolean on = isEngineOn();
        int g = getGear();
        float z = driver.zza;
        boolean gas = g == Gearbox.REVERSE ? z < 0 : z > 0;
        boolean brake = g == Gearbox.REVERSE ? z > 0 : z < 0;
        if (!on) { lugTicks = 0; return; }
        double scale = Math.max(0.25D, (1.0D + 0.05D * getEngineLevel()) * getModel().speed);
        if (isAuto()) {
            int ng = g;
            if (g == Gearbox.NEUTRAL) {
                if (z > 0) ng = 1;
                else if (z < 0 && Math.abs(smoothFwd) < 0.06D) ng = Gearbox.REVERSE;
            } else if (g == Gearbox.REVERSE) {
                if (z > 0 && Math.abs(smoothFwd) < 0.06D) ng = 1;
            } else if (z < 0 && smoothFwd < 0.03D) {
                ng = Gearbox.REVERSE;
            } else {
                ng = Gearbox.autoGear(g, smoothFwd / scale, gas);
            }
            if (ng != g && tickCount - lastShiftTick >= 5) shiftTo(ng);
            return;
        }
        if (Gearbox.lugging(g, fwdSpeed, gas, brake)) {
            if (++lugTicks > 12) {
                lugTicks = 0;
                stopEngine();
                driver.displayClientMessage(Component.translatable("msg.maniaccity.car_stalled"), true);
            }
        } else {
            lugTicks = 0;
        }
    }

    // ---- save ----

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putString("CarType", getModel().id);
        tag.putUUID("Registration", registration());
        if (showroomTier >= 0) tag.putInt("ShowroomTier", showroomTier);
        tag.putInt("Color", getColor());
        tag.putBoolean("StolenReported", stolenReported);
        tag.putBoolean("Auto", isAuto());
        tag.putFloat("Fuel", (float) fuelReal);
        tag.putFloat("Condition", getCondition());
        tag.putInt("Tune", entityData.get(TUNE));
        tag.putInt("Radio", getRadio());
        tag.putBoolean("Ambient", ambient);
        tag.putBoolean("ShiftLoan", shiftLoan);
        tag.putBoolean("ShiftCargo", shiftCargo);
        if (isTanker() && getCisternFuel() > 0.0F) tag.putFloat("Cistern", getCisternFuel());
        if (trafficDriver != null) tag.putUUID("TrafficDriver", trafficDriver);
        if (owner != null) tag.putUUID("Owner", owner);
        if (homePos != null) tag.put("HomePos", NbtUtils.writeBlockPos(homePos));
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        registration = tag.hasUUID("Registration") ? tag.getUUID("Registration") : null;
        setShowroomTier(tag.contains("ShowroomTier") ? tag.getInt("ShowroomTier") : -1);
        if (tag.contains("CarType")) {
            CarDef d = Cars.byId(tag.getString("CarType"));
            setModel(d != null ? d : Cars.byIndex(0));
        } else { // saved by an older version: 0-4 civilian, 5 police, 6 ambulance, 7 fire truck
            int old = tag.getInt("Variant");
            setModel(old == 5 ? Cars.service("police") : old == 6 ? Cars.service("ambulance") : old == 7 ? Cars.service("fire_truck") : Cars.byId("tarantas"));
        }
        setColor(tag.getInt("Color"));
        stolenReported = tag.getBoolean("StolenReported");
        if (tag.contains("Auto")) setAuto(tag.getBoolean("Auto"));
        if (tag.contains("Condition")) setCondition(tag.getFloat("Condition"));
        entityData.set(TUNE, tag.getInt("Tune"));
        setRadio(tag.getInt("Radio"));
        ambient = tag.getBoolean("Ambient");
        shiftLoan = tag.getBoolean("ShiftLoan");
        shiftCargo = tag.getBoolean("ShiftCargo");
        if (tag.contains("Cistern")) entityData.set(CISTERN, Math.max(0.0F, Math.min(getCisternMax(), tag.getFloat("Cistern"))));
        trafficDriver = tag.hasUUID("TrafficDriver") ? tag.getUUID("TrafficDriver") : null;
        if (tag.hasUUID("Owner")) owner = tag.getUUID("Owner");
        if (tag.contains("Fuel")) { fuelReal = Math.min(tag.getFloat("Fuel"), getTank()); entityData.set(FUEL, (float) fuelReal); }
        if (tag.contains("HomePos")) homePos = NbtUtils.readBlockPos(tag.getCompound("HomePos"));
    }
}
