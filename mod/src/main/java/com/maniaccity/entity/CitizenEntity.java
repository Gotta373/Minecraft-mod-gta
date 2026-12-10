package com.maniaccity.entity;

import com.maniaccity.ManiacCity;
import com.maniaccity.Tuning;
import com.maniaccity.api.Profession;
import com.maniaccity.data.CityData;
import com.maniaccity.data.CityInfo;
import com.maniaccity.world.CityLayout;
import com.maniaccity.entity.goal.FollowLureGoal;
import com.maniaccity.entity.goal.ManiacGoal;
import com.maniaccity.library.Professions;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

/** A townsperson. Behaviour, gear and stats come from its {@link Profession}. */
public class CitizenEntity extends PathfinderMob {
    private static final EntityDataAccessor<String> DATA_PROFESSION =
        SynchedEntityData.defineId(CitizenEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> DATA_NAME =
        SynchedEntityData.defineId(CitizenEntity.class, EntityDataSerializers.STRING);

    private static final EntityDataAccessor<Integer> DATA_LOOK =
        SynchedEntityData.defineId(CitizenEntity.class, EntityDataSerializers.INT);
    /** Index of the NPC-pack skin (see {@link Skins}), -1 = the profession's own uniform texture. */
    private static final EntityDataAccessor<Integer> DATA_SKIN =
        SynchedEntityData.defineId(CitizenEntity.class, EntityDataSerializers.INT);
    /** Current body-language gesture, see GESTURE_* (only for show, the client animates it). */
    private static final EntityDataAccessor<Integer> DATA_GESTURE =
        SynchedEntityData.defineId(CitizenEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_GANG =
        SynchedEntityData.defineId(CitizenEntity.class, EntityDataSerializers.INT);
    /** Shopping mall pose: bits 0-2 cart (0 none, 1 empty, 2-4 filling up), bit 3 sitting. */
    private static final EntityDataAccessor<Integer> DATA_MALL =
        SynchedEntityData.defineId(CitizenEntity.class, EntityDataSerializers.INT);

    public static final int GESTURE_NONE = 0, GESTURE_WAVE = 1, GESTURE_TALK = 2, GESTURE_HANDS_UP = 3, GESTURE_FLEE = 4, GESTURE_AIM = 5;

    private static final String[] NAMES = {
        "Ivan", "Anna", "Piotr", "Olga", "Dmitri", "Marta", "Viktor", "Elena", "Boris", "Nina",
        "Pavel", "Irina", "Oleg", "Katya", "Sergei", "Vera", "Gleb", "Tanya", "Misha", "Lena",
        "Andrei", "Sonya", "Yuri", "Dasha", "Roman", "Alina", "Fedor", "Zoya", "Timur", "Lara"
    };

    // NOTE: registerGoals() runs inside the Mob constructor, before these fields are initialised.
    private List<Goal> professionGoals;
    @Nullable private Profession cachedProfession;
    private Map<UUID, Float> trust;
    @Nullable private BlockPos home;
    @Nullable private CityInfo homeCity;
    private long homeRetry;
    private boolean highAlert;
    private boolean batonDrawn;
    @Nullable private java.util.UUID boss;
    private boolean bound;
    @Nullable private java.util.UUID captor;
    private long ransomReadyAt;
    private int ransomAmount;
    @Nullable private BlockPos work;
    @Nullable private BlockPos leisure;
    @Nullable private UUID lureTarget;
    private long lureUntil;
    @Nullable private Vec3 respondPos;
    @Nullable private UUID respondCall;
    private boolean maniac;
    @Nullable private Goal maniacGoal;
    /** Game time before which this citizen will not report a bloody player again. */
    public long bloodReportCooldown;
    /** District wealth this citizen was spawned in (0 slum, 1 ordinary, 2 rich, -1 unknown): decides the clothes. */
    private int socialClass = -1;
    /** Game time before which this citizen will not lend money again. */
    public long borrowUntil;
    private int gestureTicks;
    @Nullable private UUID talkWith;
    private long talkUntil;

    public CitizenEntity(EntityType<? extends CitizenEntity> type, Level level) {
        super(type, level);
        init();
    }

    private void init() {
        if (professionGoals == null) professionGoals = new ArrayList<>();
        if (trust == null) trust = new HashMap<>();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
            .add(Attributes.MAX_HEALTH, 20.0D)
            .add(Attributes.MOVEMENT_SPEED, 0.27D)   // was 0.5: with the walking speed factor 1.0 they ran at twice a player's sprint
            .add(Attributes.ATTACK_DAMAGE, 2.0D)
            .add(Attributes.FOLLOW_RANGE, 32.0D);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(DATA_PROFESSION, Professions.CIVILIAN.id().toString());
        entityData.define(DATA_NAME, "");
        entityData.define(DATA_LOOK, 0);
        entityData.define(DATA_SKIN, -1);
        entityData.define(DATA_GESTURE, GESTURE_NONE);
        entityData.define(DATA_GANG, 0);
        entityData.define(DATA_MALL, 0);
    }

    @Override
    protected net.minecraft.world.entity.ai.navigation.PathNavigation createNavigation(Level level) {
        return new SidewalkNavigation(this, level);
    }

    private com.maniaccity.entity.goal.TalkGoal.StepAside stepAside;
    public boolean giveWayAt(BlockPos pos){return stepAside.request(pos);}
    public void waitAtCurb(Vec3 pos){stepAside.curb(pos);}

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new com.maniaccity.entity.goal.TalkGoal(this));
        goalSelector.addGoal(2, stepAside=new com.maniaccity.entity.goal.TalkGoal.StepAside(this));
        goalSelector.addGoal(2, new OpenDoorGoal(this, true));
        goalSelector.addGoal(2, new com.maniaccity.entity.goal.HenchmanGoal(this));
        goalSelector.addGoal(3, new FollowLureGoal(this, 1.0D));
        goalSelector.addGoal(3, new com.maniaccity.entity.goal.CivicGoal(this));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 8.0F));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        if (getNavigation() instanceof GroundPathNavigation nav) {
            nav.setCanOpenDoors(true);
            nav.setCanFloat(true);
        }
    }

    // ---- profession ----
    public Profession getProfession() {
        if (cachedProfession != null) return cachedProfession;
        ResourceLocation id = ResourceLocation.tryParse(entityData.get(DATA_PROFESSION));
        cachedProfession = id == null ? Professions.CIVILIAN : Professions.REGISTRY.getOrDefault(id, Professions.CIVILIAN);
        return cachedProfession;
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (DATA_PROFESSION.equals(key)) {
            cachedProfession = null;
            Profession p = getProfession();
            youthScale = p == Professions.PRESCHOOLER ? 0.54F :
                p == Professions.PUPIL ? 0.74F : p == Professions.STREET_CHILD ? 0.70F
                : p == Professions.MALL_CHILD || p == Professions.WALKER_CHILD ? 0.66F : 0;
            refreshDimensions();
        }
    }

    private float youthScale;
    public boolean isYouth() { return youthScale > 0; }
    /** Only while the transit goal owns MOVE; the actual alighting stop is persisted once seated. */
    @Nullable public com.maniaccity.transit.LocalCommute.Trip busTrip;
    @Override public float getScale() { return isYouth() ? youthScale : super.getScale(); }

    public void setProfession(Profession p) {
        init();
        cachedProfession = p;
        entityData.set(DATA_PROFESSION, p.id().toString());
        applyProfession();
        entityData.set(DATA_SKIN, Skins.pick(random, p, socialClass));
    }

    // ---- looks and body language ----
    public int getSkin() { return entityData.get(DATA_SKIN); }

    public void setSkin(int skin) { entityData.set(DATA_SKIN, skin); }

    /** District wealth of the place this citizen lives in; call before setProfession. */
    public void setSocialClass(int wealth) { this.socialClass = wealth; }

    public int getGesture() { return entityData.get(DATA_GESTURE); }
    public int getGang() { return entityData.get(DATA_GANG); }
    public void setGang(int gang) { entityData.set(DATA_GANG, Math.max(0, Math.min(3, gang))); }

    /** Shows a gesture for the given time (the client animates it). */
    public void gesture(int gesture, int ticks) {
        entityData.set(DATA_GESTURE, gesture);
        gestureTicks = ticks;
    }

    /** A player is talking to us: stand still, look at them and gesture for a while. */
    public void beginTalk(Player p, int ticks) {
        talkWith = p.getUUID();
        talkUntil = level().getGameTime() + ticks;
        getNavigation().stop();
        gesture(GESTURE_TALK, Math.min(ticks, 60));
    }

    public void endTalk() {
        talkWith = null;
        talkUntil = 0L;
    }

    public boolean isTalking() {
        return talkWith != null && level().getGameTime() < talkUntil;
    }

    @Nullable
    public Player getTalkTarget() {
        return talkWith == null ? null : level().getPlayerByUUID(talkWith);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hit = super.hurt(source, amount);
        if (hit && !level().isClientSide && isAlive() && !bound) {
            gesture(GESTURE_FLEE, 80);
        }
        return hit;
    }

    private void applyProfession() {
        init();
        Profession p = getProfession();
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(p.maxHealth());
        getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(p.attackDamage());
        if (getHealth() > p.maxHealth() || getHealth() <= 0) setHealth((float) p.maxHealth());

        for (EquipmentSlot slot : EquipmentSlot.values()) {
            setItemSlot(slot, ItemStack.EMPTY);
            setDropChance(slot, 0.0F);
        }
        p.gear().forEach((slot, stack) -> setItemSlot(slot, stack.get()));
        if (p == Professions.BANDIT) {
            int g = getGang();
            if (g == 0) {
                g = 1 + Math.floorMod((blockPosition().getX() >> 5) * 31 + (blockPosition().getZ() >> 5) * 17, 3);
                setGang(g);
            }
            int color = g == 1 ? 0xA81E1E : g == 2 ? 0x227A34 : 0x6D28A8;
            ItemStack jacket = getItemBySlot(EquipmentSlot.CHEST);
            if (jacket.getItem() instanceof net.minecraft.world.item.DyeableLeatherItem d) d.setColor(jacket, color);
            ItemStack mask = getItemBySlot(EquipmentSlot.HEAD);
            if (mask.getItem() instanceof net.minecraft.world.item.DyeableLeatherItem d) d.setColor(mask, color);
            float r = random.nextFloat();
            if (r < 0.30F) setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(com.maniaccity.registry.ModItems.SAWED_OFF.get()));
            else if (r < 0.42F) setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(com.maniaccity.registry.ModItems.SUBMACHINE_GUN.get()));
        }

        for (Goal g : professionGoals) goalSelector.removeGoal(g);
        professionGoals.clear();
        for (Profession.GoalEntry e : p.goals()) {
            Goal g = e.factory().create(this);
            professionGoals.add(g);
            goalSelector.addGoal(e.priority(), g);
        }
    }

    // ---- emergency response ----
    @Nullable public Vec3 getRespondPos() { return respondPos; }
    @Nullable public UUID getRespondCall() { return respondCall; }
    public boolean isResponding() { return respondPos != null; }

    public void setRespond(Vec3 pos, UUID call) {
        this.respondPos = pos;
        this.respondCall = call;
    }

    public void clearRespond() {
        this.respondPos = null;
        this.respondCall = null;
        if ((highAlert || batonDrawn) && getProfession() == Professions.POLICE) {
            setItemSlot(EquipmentSlot.MAINHAND, getProfession().gear().get(EquipmentSlot.MAINHAND).get());
        }
        highAlert = false;
        batonDrawn = false;
    }

    /** One-star call: the officer goes with the baton instead of the pistol (put back in {@link #clearRespond()}). */
    public void equipBaton() {
        if (highAlert) return;
        batonDrawn = true;
        setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(com.maniaccity.registry.ModItems.POLICE_BATON.get()));
    }

    public void equipForHighAlert() {
        highAlert = true;
        batonDrawn = false;
        setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(com.maniaccity.registry.ModItems.SUBMACHINE_GUN.get()));
    }

    // ---- hidden killer ----
    public boolean isManiac() { return maniac; }

    public void setManiac(boolean value) {
        this.maniac = value;
        if (maniacGoal != null) {
            goalSelector.removeGoal(maniacGoal);
            maniacGoal = null;
        }
        if (value) {
            maniacGoal = new ManiacGoal(this);
            goalSelector.addGoal(2, maniacGoal);
        }
    }

    // ---- identity ----
    /** Outfit variant 0..7 (civilians and office workers have several wardrobes). */
    public int getLook() { return entityData.get(DATA_LOOK); }

    public String getBaseName() {
        String n = entityData.get(DATA_NAME);
        return n.isEmpty() ? "Citizen" : n;
    }

    // ---- shopping mall ----
    public int getMallCart() { return entityData.get(DATA_MALL) & 7; }
    public boolean isMallSitting() { return (entityData.get(DATA_MALL) & 8) != 0; }
    public void setMallCart(int fill) { entityData.set(DATA_MALL, (entityData.get(DATA_MALL) & ~7) | Math.max(0, Math.min(4, fill))); }
    public void setMallSitting(boolean sit) { entityData.set(DATA_MALL, (entityData.get(DATA_MALL) & ~8) | (sit ? 8 : 0)); }

    /** A random first name; the list alternates men's and women's names. */
    public static String randomName(net.minecraft.util.RandomSource r, boolean female) {
        int i = r.nextInt(NAMES.length / 2) * 2 + (female ? 1 : 0);
        return NAMES[Math.min(i, NAMES.length - 1)];
    }

    public void setBaseName(String n) {
        entityData.set(DATA_NAME, n);
        setCustomName(null);
    }

    /** Sleepers do not walk around. */
    @Override
    protected boolean isImmobile() { return super.isImmobile() || isSleeping() || bound; }

    @Override public void aiStep() {
        // Vanilla skips the goal selector entirely while immobile, including after loading a sleeping NPC.
        if (!level().isClientSide && isSleeping() && (isResponding() || bound ||
            !com.maniaccity.entity.goal.SleepGoal.isNight(level().getDayTime()))) stopSleeping();
        if (!level().isClientSide && getPersistentData().contains(com.maniaccity.mechanic.DispatchMechanic.BACKUP_UNTIL)
            && level().getGameTime() >= getPersistentData().getLong(com.maniaccity.mechanic.DispatchMechanic.BACKUP_UNTIL)) {
            discard();
            return;
        }
        super.aiStep();
    }

    // ---- captivity (rope, ransom) ----
    public boolean isBound() { return bound; }
    @Nullable public java.util.UUID getCaptor() { return captor; }
    public long getRansomReadyAt() { return ransomReadyAt; }
    public int getRansomAmount() { return ransomAmount; }

    public void tie(java.util.UUID by) {
        bound = true;
        gesture(GESTURE_HANDS_UP, 0);
        captor = by;
        ransomReadyAt = 0L;
        ransomAmount = 0;
        getNavigation().stop();
    }

    public void untie() {
        bound = false;
        gesture(GESTURE_NONE, 0);
        captor = null;
        ransomReadyAt = 0L;
        ransomAmount = 0;
    }

    public void demandRansom(long readyAt, int amount) {
        ransomReadyAt = readyAt;
        ransomAmount = amount;
    }

    /** The player who hired this citizen as a henchman, if any. */
    @Nullable public java.util.UUID getBoss() { return boss; }
    public void setBoss(@Nullable java.util.UUID id) { this.boss = id; }

    @Nullable
    public BlockPos getHome() { return home; }

    public void setHome(@Nullable BlockPos pos) {
        home = pos; homeCity = null; homeRetry = 0; leisure = null;
    }

    /** A resident keeps their home city even after being chased beyond its edge. */
    @Nullable public CityInfo homeCity() {
        if (homeCity != null || home == null || !(level() instanceof ServerLevel sl)) return homeCity;
        long now = sl.getGameTime();
        if (now < homeRetry) return null;
        homeRetry = now + 100;
        for (CityInfo city : CityData.get(sl.getServer()).cities) {
            int x = home.getX() - city.ox(), z = home.getZ() - city.oz();
            if (x >= 0 && z >= 0 && x < CityInfo.SIZE && z < CityInfo.SIZE
                && city.dim().equals(sl.dimension().location().toString()) && CityLayout.of(city).containsBlock(x,z)) {
                homeCity = city;
                break;
            }
        }
        return homeCity;
    }

    @Nullable
    public BlockPos getWork() { return work; }

    public void setWork(@Nullable BlockPos pos) { this.work = pos; }

    @Nullable
    public BlockPos getLeisure() { return leisure; }

    public void setLeisure(@Nullable BlockPos pos) { this.leisure = pos; }

    // ---- trust & lure ----
    public float getTrust(UUID player) {
        init();
        return trust.getOrDefault(player, Tuning.DEFAULT_TRUST);
    }

    public void addTrust(UUID player, float delta) {
        init();
        trust.put(player, Math.max(0f, Math.min(100f, getTrust(player) + delta)));
    }

    public void startLure(ServerPlayer player) {
        lureTarget = player.getUUID();
        lureUntil = level().getGameTime() + Tuning.LURE_TICKS;
    }

    public void stopLure() {
        lureTarget = null;
        lureUntil = 0L;
    }

    @Nullable
    public Player getLureTarget() {
        if (lureTarget == null || level().getGameTime() > lureUntil) return null;
        return level().getPlayerByUUID(lureTarget);
    }

    // ---- lifecycle ----
    @Nullable
    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance diff, MobSpawnType reason,
                                        @Nullable SpawnGroupData data, @Nullable CompoundTag tag) {
        SpawnGroupData d = super.finalizeSpawn(level, diff, reason, data, tag);
        init();
        if (home == null) home = blockPosition();
        if (entityData.get(DATA_NAME).isEmpty()) setBaseName(NAMES[random.nextInt(NAMES.length)]);
        entityData.set(DATA_LOOK, random.nextInt(8));
        applyProfession();
        if (getSkin() < 0) setSkin(Skins.pick(random, getProfession(), socialClass));
        return d;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        int phase = tickCount + getId();
        tickGestures(phase);
        if (phase % 160 == 0 && level() instanceof ServerLevel sl && !sl.players().isEmpty())
            com.maniaccity.mechanic.DispatchMechanic.witness(sl, this);
        if (getProfession().isFamous() && (phase & 15) == 0 && level() instanceof ServerLevel fs
            && fs.getNearestPlayer(this, 32.0D) != null) {
            fs.sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD, getX(), getY() + 2.1D, getZ(), 2, 0.3D, 0.15D, 0.3D, 0.01D);
        }
        if (level() instanceof ServerLevel sl && phase % 60 == 0 && isAlive()) {
            com.maniaccity.world.Canteens.relocateResident(sl,this);
            CityData.get(sl.getServer()).touch(this, sl.getGameTime());
        }
        if (lureTarget != null && level() instanceof ServerLevel sl && phase % 20 == 0 && isAlive()) {
            Player lured = getLureTarget();
            if (lured != null) trackCompany(sl, lured);
            else stopLure();
        }
    }

    /** Gestures run out by themselves; idle citizens wave at people they know and chat with their neighbours. */
    private void tickGestures(int phase) {
        int g = getGesture();
        if (g != GESTURE_NONE && !bound && gestureTicks > 0 && --gestureTicks == 0) entityData.set(DATA_GESTURE, GESTURE_NONE);
        if (g != GESTURE_NONE || bound || phase % 20 != 0 || !getNavigation().isDone() || isManiac()) return;
        Player near = level().getNearestPlayer(this, 24.0D);
        if (near == null) return;
        if (distanceToSqr(near) <= 36.0D && getTrust(near.getUUID()) >= 30f && random.nextInt(25) == 0) {
            gesture(GESTURE_WAVE, 40);
        } else if (random.nextInt(80) == 0 && !level().getEntitiesOfClass(CitizenEntity.class, getBoundingBox().inflate(3.0D), c -> c != this).isEmpty()) {
            gesture(GESTURE_TALK, 70);
        }
    }

    /** If another citizen can see us walking with the lured player, the city remembers it. */
    private void trackCompany(ServerLevel sl, Player player) {
        List<CitizenEntity> others = sl.getEntitiesOfClass(CitizenEntity.class, getBoundingBox().inflate(14.0D),
            c -> c != this && c.isAlive());
        for (CitizenEntity o : others) {
            if (o.hasLineOfSight(this) && o.hasLineOfSight(player)) {
                CityData.get(sl.getServer()).markWith(getUUID(), player.getUUID(), sl.getGameTime());
                return;
            }
        }
    }

    @Override
    protected void dropCustomDeathLoot(DamageSource src, int looting, boolean recentlyHit) {
        // Citizens drop nothing: their uniforms stay with the body.
    }

    @Override
    public boolean removeWhenFarAway(double dist) {
        return false;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("MallPose", entityData.get(DATA_MALL));
        init();
        tag.putString("Profession", entityData.get(DATA_PROFESSION));
        tag.putString("BaseName", entityData.get(DATA_NAME));
        tag.putBoolean("Maniac", maniac);
        tag.putInt("Look", entityData.get(DATA_LOOK));
        tag.putInt("Skin", entityData.get(DATA_SKIN));
        tag.putInt("Gang", getGang());
        if (home != null) tag.put("Home", NbtUtils.writeBlockPos(home));
        if (work != null) tag.put("Work", NbtUtils.writeBlockPos(work));
        if (boss != null) tag.putUUID("Boss", boss);
        tag.putBoolean("Bound", bound);
        if (captor != null) tag.putUUID("Captor", captor);
        tag.putLong("RansomAt", ransomReadyAt);
        tag.putInt("RansomSum", ransomAmount);
        ListTag list = new ListTag();
        trust.forEach((id, v) -> {
            CompoundTag t = new CompoundTag();
            t.putUUID("Id", id);
            t.putFloat("V", v);
            list.add(t);
        });
        tag.put("Trust", list);
        if (lureTarget != null) {
            tag.putUUID("LureTarget", lureTarget);
            tag.putLong("LureLeft", Math.max(0L, lureUntil - level().getGameTime()));
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(DATA_MALL, tag.getInt("MallPose") & 7); // never wake up sitting
        init();
        // citizens saved before the slowdown carry the old base speed in their attributes
        if (getAttribute(Attributes.MOVEMENT_SPEED) != null) getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.27D);
        if (tag.contains("Profession")) { cachedProfession = null; entityData.set(DATA_PROFESSION, tag.getString("Profession")); }
        entityData.set(DATA_NAME, tag.getString("BaseName"));
        if (tag.contains("Look")) entityData.set(DATA_LOOK, tag.getInt("Look"));
        if (tag.contains("Skin")) entityData.set(DATA_SKIN, tag.getInt("Skin"));
        if (tag.contains("Gang")) setGang(tag.getInt("Gang"));
        if (tag.contains("Home")) home = NbtUtils.readBlockPos(tag.getCompound("Home"));
        if (tag.contains("Work")) work = NbtUtils.readBlockPos(tag.getCompound("Work"));
        boss = tag.hasUUID("Boss") ? tag.getUUID("Boss") : null;
        bound = tag.getBoolean("Bound");
        if (bound) entityData.set(DATA_GESTURE, GESTURE_HANDS_UP);
        captor = tag.hasUUID("Captor") ? tag.getUUID("Captor") : null;
        ransomReadyAt = tag.getLong("RansomAt");
        ransomAmount = tag.getInt("RansomSum");
        trust.clear();
        for (Tag t : tag.getList("Trust", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            trust.put(c.getUUID("Id"), c.getFloat("V"));
        }
        if (tag.hasUUID("LureTarget")) {
            lureTarget = tag.getUUID("LureTarget");
            lureUntil = level().getGameTime() + tag.getLong("LureLeft");
        }
        applyProfession();
        if (tag.getBoolean("Maniac")) setManiac(true);
    }

    @Override
    public net.minecraft.network.chat.Component getName() {
        return net.minecraft.network.chat.Component.literal((getProfession().isFamous() ? "\u2605 " : "") + getBaseName() + " (")
            .append(net.minecraft.network.chat.Component.translatable(getProfession().translationKey()))
            .append(")");
    }
}
