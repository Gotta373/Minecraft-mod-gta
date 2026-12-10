package com.maniaccity.mechanic;

import com.maniaccity.Tuning;
import com.maniaccity.api.BaseMechanic;
import com.maniaccity.data.CityData;
import com.maniaccity.data.CityInfo;
import com.maniaccity.data.JailTerm;
import com.maniaccity.data.Trial;
import com.maniaccity.entity.CitizenEntity;
import com.maniaccity.library.Professions;
import com.maniaccity.registry.ModEntities;
import com.maniaccity.util.ItemHelper;
import com.maniaccity.util.Levels;
import com.maniaccity.util.Locker;
import com.maniaccity.world.CityLayout;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;

/**
 * Courts. An arrested player (or citizen) gets a trial. Players pick a lawyer, a plea or a bribe before the hearing
 * starts; the hearing then plays out in the courthouse and ends in a verdict and a sentence.
 * Strength of the case = suspicion at the moment of arrest.
 */
public class TrialMechanic extends BaseMechanic {
    private static final int STEP_TICKS = 80;
    private static final Random RNG = new Random();

    public TrialMechanic() {
        super("trial");
    }

    // ---- opening a case ----

    public static void openForPlayer(ServerLevel level, ServerPlayer p, float strength) {
        MinecraftServer server = level.getServer();
        CityData data = CityData.get(server);
        Trial t = new Trial(p.getUUID());
        t.isPlayer = true;
        t.name = p.getGameProfile().getName();
        t.strength = strength;
        t.city = -1;
        double nearest = 650.0D * 650.0D;
        for (int n = 0; n < data.cities.size(); n++) {
            CityInfo info = data.cities.get(n);
            if (!info.dim().equals(Levels.dimOf(level)) || com.maniaccity.world.CityProfile.of(info).lawless()) continue;
            double distance = info.center().distanceToSqr(p.position());
            if (distance < nearest) { nearest = distance; t.city = n; }
        }
        t.due = server.overworld().getGameTime() + Math.min(Tuning.TRIAL_AUTO_TICKS, 600L);
        data.trials.put(p.getUUID(), t);
        if (t.city >= 0) {
            toCell(server, data, p, t.city);
        } else {
            p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, Tuning.JAIL_TICKS, 4));
        }
        sendMenu(p);
        data.setDirty();
    }

    public static void openForCitizen(ServerLevel level, CitizenEntity c, float strength) {
        CityData data = CityData.get(level.getServer());
        Trial t = new Trial(c.getUUID());
        t.isPlayer = false;
        t.name = c.getBaseName();
        t.professionId = c.getProfession().id().toString();
        t.home = c.getHome();
        t.forceCity = CityForces.detain(level,c);
        t.maniac = c.isManiac();
        t.strength = strength;
        t.city = data.nearestCity(Levels.dimOf(level), c.position(), 650.0D);
        t.due = level.getServer().overworld().getGameTime() + Math.min(Tuning.TRIAL_AUTO_TICKS, 600L);
        t.lawyer = RNG.nextBoolean() ? Trial.LAWYER_PUBLIC : Trial.LAWYER_PRIVATE;
        t.plea = Trial.PLEA_NOT_GUILTY;
        data.trials.put(c.getUUID(), t);
        data.setDirty();
    }

    // ---- what the defendant can do (called from /trial and the phone) ----

    private static Trial pending(ServerPlayer p) {
        Trial t = CityData.get(p.server).trials.get(p.getUUID());
        if (t == null || !t.isPlayer || t.stage != Trial.PENDING) {
            p.displayClientMessage(Component.translatable("trial.maniaccity.none"), true);
            return null;
        }
        return t;
    }

    private static boolean pay(ServerPlayer p, int cost) {
        return com.maniaccity.util.Economy.take(p, cost);
    }

    public static void setLawyer(ServerPlayer p, int kind) {
        Trial t = pending(p);
        if (t == null) return;
        if (kind == Trial.LAWYER_PRIVATE) {
            if (t.lawyer == Trial.LAWYER_PRIVATE) {
                p.displayClientMessage(Component.translatable("trial.maniaccity.already_private"), true);
                return;
            }
            if (!pay(p, Tuning.LAWYER_PRIVATE_COST)) return;
        }
        t.lawyer = kind;
        CityData.get(p.server).setDirty();
        p.displayClientMessage(Component.translatable("trial.maniaccity.lawyer_set." + kind), true);
    }

    /** Used by the phone: call a lawyer = hire a private one. */
    public static void hireLawyer(ServerPlayer p) {
        setLawyer(p, Trial.LAWYER_PRIVATE);
    }

    public static void setPlea(ServerPlayer p, int plea) {
        Trial t = pending(p);
        if (t == null) return;
        t.plea = plea;
        CityData.get(p.server).setDirty();
        p.displayClientMessage(Component.translatable("trial.maniaccity.plea_set." + plea), true);
    }

    public static void bribe(ServerPlayer p) {
        Trial t = pending(p);
        if (t == null) return;
        if (t.bribed || t.bribeFailed) {
            p.displayClientMessage(Component.translatable("trial.maniaccity.bribe_done"), true);
            return;
        }
        if (!pay(p, Tuning.BRIBE_COST)) return;
        if (RNG.nextFloat() < 0.5f) t.bribed = true; else t.bribeFailed = true;
        CityData.get(p.server).setDirty();
        p.displayClientMessage(Component.translatable("trial.maniaccity.bribe_taken"), true);
    }

    public static void requestStart(ServerPlayer p) {
        Trial t = pending(p);
        if (t == null) return;
        t.startRequested = true;
        CityData.get(p.server).setDirty();
        p.displayClientMessage(Component.translatable("trial.maniaccity.starting"), true);
    }

    public static void status(ServerPlayer p) {
        Trial t = CityData.get(p.server).trials.get(p.getUUID());
        if (t == null) {
            p.displayClientMessage(Component.translatable("trial.maniaccity.none"), true);
            return;
        }
        long left = Math.max(0L, t.due - p.level().getGameTime()) / 20L;
        p.sendSystemMessage(Component.translatable("trial.maniaccity.status", t.lawyer, t.plea, left));
    }

    private static MutableComponent button(String key, String command, ChatFormatting color) {
        return Component.literal("[").append(Component.translatable(key)).append("]")
            .withStyle(s -> s.withColor(color).withUnderlined(true)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, command)));
    }

    public static void sendMenu(ServerPlayer p) {
        MutableComponent m = Component.translatable("trial.maniaccity.menu_title").withStyle(ChatFormatting.GOLD).append("\n");
        m.append(button("trial.maniaccity.btn_public", "/trial lawyer public", ChatFormatting.GRAY)).append(" ");
        m.append(button("trial.maniaccity.btn_private", "/trial lawyer private", ChatFormatting.AQUA)).append("\n");
        m.append(button("trial.maniaccity.btn_guilty", "/trial plea guilty", ChatFormatting.YELLOW)).append(" ");
        m.append(button("trial.maniaccity.btn_notguilty", "/trial plea notguilty", ChatFormatting.GREEN)).append("\n");
        m.append(button("trial.maniaccity.btn_bribe", "/trial bribe", ChatFormatting.DARK_RED)).append(" ");
        m.append(button("trial.maniaccity.btn_start", "/trial start", ChatFormatting.WHITE));
        p.sendSystemMessage(m);
    }

    // ---- tick: hearings ----

    @Override
    public void onServerTick(MinecraftServer server, long now) {
        if (now % 20 != 0) return;
        CityData data = CityData.get(server);
        for (Trial t : new ArrayList<>(data.trials.values())) {
            ServerPlayer defendant = t.isPlayer ? server.getPlayerList().getPlayer(t.defendant) : null;
            if (t.isPlayer && (defendant == null || !defendant.isAlive())) continue;
            if (t.stage == Trial.PENDING) {
                if (defendant != null && JailMechanic.outsidePrison(data, defendant, t.city)) {
                    data.trials.remove(t.defendant);
                    JailMechanic.escape(data, defendant);
                } else if (t.startRequested || now >= t.due) startHearing(server, data, t, now);
                else if (defendant != null && t.city >= 0) defendant.displayClientMessage(Component.translatable(
                    "jail.maniaccity.awaiting", (t.due - now + 19L) / 20L), true);
            } else if (t.stage == Trial.HEARING && now >= t.nextStepAt) {
                step(server, data, t, now);
            } else if (t.stage == Trial.DONE && !t.isPlayer && !t.guilty && restoreCitizen(server,data,t)) {
                data.trials.remove(t.defendant);
                data.setDirty();
            }
        }
    }

    private void startHearing(MinecraftServer server, CityData data, Trial t, long now) {
        t.stage = Trial.HEARING;
        t.step = 0;
        t.nextStepAt = now;
        if (t.isPlayer && t.city >= 0 && t.city < data.cities.size()) {
            ServerPlayer p = server.getPlayerList().getPlayer(t.defendant);
            CityInfo info = data.cities.get(t.city);
            ServerLevel lv = Levels.find(server, info.dim());
            if (p != null && lv != null) {
                p.stopRiding();
                BlockPos dock = CityLayout.of(info).courtDock();
                p.teleportTo(lv, dock.getX() + 0.5D, dock.getY() + 0.1D, dock.getZ() + 0.5D, p.getYRot(), 0.0F);
            }
        }
        data.setDirty();
    }

    private void step(MinecraftServer server, CityData data, Trial t, long now) {
        Component line;
        switch (t.step) {
            case 0 -> line = Component.translatable("trial.maniaccity.judge_open", t.name);
            case 1 -> line = Component.translatable("trial.maniaccity.prosecutor", t.name, (int) t.strength);
            case 2 -> line = Component.translatable(t.lawyer == Trial.LAWYER_PRIVATE ? "trial.maniaccity.defense_private"
                : t.lawyer == Trial.LAWYER_PUBLIC ? "trial.maniaccity.defense_public" : "trial.maniaccity.defense_none");
            case 3 -> line = Component.translatable(t.plea == Trial.PLEA_GUILTY ? "trial.maniaccity.plea_guilty"
                : "trial.maniaccity.plea_notguilty");
            default -> {
                verdict(server, data, t, now);
                return;
            }
        }
        say(server, data, t, line);
        t.step++;
        t.nextStepAt = now + STEP_TICKS;
        data.setDirty();
    }

    private static void say(MinecraftServer server, CityData data, Trial t, Component msg) {
        Set<ServerPlayer> targets = new HashSet<>();
        ServerPlayer d = t.isPlayer ? server.getPlayerList().getPlayer(t.defendant) : null;
        if (d != null) targets.add(d);
        if (t.city >= 0 && t.city < data.cities.size()) {
            CityInfo info = data.cities.get(t.city);
            ServerLevel lv = Levels.find(server, info.dim());
            if (lv != null) {
                Vec3 court = Vec3.atCenterOf(CityLayout.of(info).courtDock());
                for (ServerPlayer p : lv.players()) {
                    if (p.distanceToSqr(court) < 64.0D * 64.0D) targets.add(p);
                }
            }
        }
        for (ServerPlayer p : targets) p.sendSystemMessage(msg);
    }

    // ---- verdict ----

    private void verdict(MinecraftServer server, CityData data, Trial t, long now) {
        float skill = t.lawyer == Trial.LAWYER_PRIVATE ? 1.0f : t.lawyer == Trial.LAWYER_PUBLIC ? 0.5f : 0.0f;
        boolean guilty;
        if (t.bribed) {
            guilty = false;
        } else if (t.plea == Trial.PLEA_GUILTY) {
            guilty = true;
        } else {
            float defence = skill * 30f + RNG.nextFloat() * 25f;
            guilty = t.strength + RNG.nextFloat() * 20f > defence + 25f;
        }
        long sentence = 0L;
        if (guilty) {
            double s = Tuning.MIN_SENTENCE + t.strength * 120.0D;
            if (t.plea == Trial.PLEA_GUILTY) s *= 0.6D;
            if (t.bribeFailed) {
                say(server, data, t, Component.translatable("trial.maniaccity.bribe_outrage"));
                s *= 1.5D;
            }
            sentence = (long) Math.max(Tuning.MIN_SENTENCE, Math.min(Tuning.MAX_SENTENCE, s));
        }
        t.guilty = guilty;
        t.sentence = sentence;
        t.stage = Trial.DONE;
        data.trials.remove(t.defendant);

        if (t.isPlayer) {
            ServerPlayer p = server.getPlayerList().getPlayer(t.defendant);
            if (p != null) applyToPlayer(server, data, p, t, now);
        } else {
            if (!applyToCitizen(server, data, t) && t.forceCity != null) {
                var p = Professions.REGISTRY.getOrDefault(new ResourceLocation(t.professionId),Professions.CIVILIAN);
                CityForces.confirmLoss(com.maniaccity.data.GrowthData.get(server),t.forceCity,p);
            }
        }
        data.setDirty();
    }

    private void applyToPlayer(MinecraftServer server, CityData data, ServerPlayer p, Trial t, long now) {
        if (t.guilty) {
            say(server, data, t, Component.translatable("trial.maniaccity.verdict_guilty", t.name, t.sentence / 1200L));
            if (t.city >= 0 && t.city < data.cities.size()) {
                data.jail.put(p.getUUID(), new JailTerm(p.getUUID(), now + t.sentence, t.city));
                toCell(server, data, p, t.city);
            } else {
                p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, (int) t.sentence, 4));
                Locker.restore(data, p);
            }
        } else {
            say(server, data, t, Component.translatable(t.bribed ? "trial.maniaccity.verdict_bribed" : "trial.maniaccity.verdict_free", t.name));
            p.removeAllEffects();
            Locker.restore(data, p);
            if (t.city >= 0 && t.city < data.cities.size()) {
                CityInfo info = data.cities.get(t.city);
                ServerLevel lv = Levels.find(server, info.dim());
                if (lv != null) {
                    BlockPos exit = CityLayout.of(info).courtExit();
                    p.teleportTo(lv, exit.getX() + 0.5D, exit.getY(), exit.getZ() + 0.5D, p.getYRot(), 0.0F);
                }
            }
        }
    }

    private boolean applyToCitizen(MinecraftServer server, CityData data, Trial t) {
        if (t.guilty) {
            say(server, data, t, Component.translatable("trial.maniaccity.verdict_guilty_citizen", t.name));
            if (t.maniac) say(server, data, t, Component.translatable("trial.maniaccity.maniac_stopped"));
            // Actually place the convicted citizen inside a prison cell wearing an orange jumpsuit!
            if (t.city >= 0 && t.city < data.cities.size()) {
                CityInfo info = data.cities.get(t.city);
                ServerLevel lv = Levels.find(server, info.dim());
                BlockPos cell = CityLayout.of(info).cellSpawn(RNG.nextInt(3));
                if (lv != null && lv.isLoaded(cell)) {
                    CitizenEntity inmate = ModEntities.CITIZEN.get().create(lv);
                    if (inmate != null) {
                        inmate.moveTo(cell.getX() + 0.5D, cell.getY() + 0.1D, cell.getZ() + 0.5D, 0.0F, 0.0F);
                        inmate.finalizeSpawn(lv, lv.getCurrentDifficultyAt(cell), MobSpawnType.EVENT, null, null);
                        inmate.setProfession(Professions.CIVILIAN);
                        inmate.setBaseName(t.name);
                        inmate.setHome(cell);
                        net.minecraft.world.item.ItemStack top = new net.minecraft.world.item.ItemStack(com.maniaccity.registry.ModItems.TRACKSUIT.get());
                        ((net.minecraft.world.item.DyeableLeatherItem) top.getItem()).setColor(top, 0xE67E22);
                        net.minecraft.world.item.ItemStack legs = new net.minecraft.world.item.ItemStack(com.maniaccity.registry.ModItems.TROUSERS.get());
                        ((net.minecraft.world.item.DyeableLeatherItem) legs.getItem()).setColor(legs, 0xD35400);
                        inmate.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, top);
                        inmate.setItemSlot(net.minecraft.world.entity.EquipmentSlot.LEGS, legs);
                        lv.addFreshEntity(inmate);
                    }
                }
            }
            return false;
        }
        say(server, data, t, Component.translatable("trial.maniaccity.verdict_free_citizen", t.name));
        data.reopenCasesFor(t.defendant);
        if (t.city < 0 || t.city >= data.cities.size()) return false;
        // Keep the final verdict in SavedData until the courthouse is visited again.
        // An unloaded district is not a permanent loss to the city's workforce.
        if (!restoreCitizen(server,data,t)) data.trials.put(t.defendant,t);
        return true;
    }

    private boolean restoreCitizen(MinecraftServer server, CityData data, Trial t) {
        if (t.city < 0 || t.city >= data.cities.size()) return false;
        CityInfo info = data.cities.get(t.city);
        ServerLevel lv = Levels.find(server, info.dim());
        BlockPos exit = CityLayout.of(info).courtExit();
        if (lv == null || !lv.isLoaded(exit) || !lv.areEntitiesLoaded(net.minecraft.world.level.ChunkPos.asLong(exit))) return false;
        if (lv.getEntity(t.defendant) instanceof CitizenEntity existing && existing.isAlive()) return true;
        CitizenEntity c = ModEntities.CITIZEN.get().create(lv);
        if (c == null) return false;
        c.setUUID(t.defendant);
        c.moveTo(exit.getX() + 0.5D, exit.getY(), exit.getZ() + 0.5D, 0.0F, 0.0F);
        c.finalizeSpawn(lv, lv.getCurrentDifficultyAt(exit), MobSpawnType.EVENT, null, null);
        ResourceLocation prof = ResourceLocation.tryParse(t.professionId);
        c.setProfession(prof == null ? Professions.CIVILIAN : Professions.REGISTRY.getOrDefault(prof, Professions.CIVILIAN));
        c.setBaseName(t.name);
        if (t.home != null) c.setHome(t.home);
        if (t.maniac) c.setManiac(true);
        c.setPersistenceRequired();
        return lv.addFreshEntity(c);
    }

    /** Puts the player into one of the three cells of the city's prison. */
    public static void toCell(MinecraftServer server, CityData data, ServerPlayer p, int city) {
        if (city < 0 || city >= data.cities.size()) return;
        CityInfo info = data.cities.get(city);
        ServerLevel lv = Levels.find(server, info.dim());
        if (lv == null) return;
        // Keep the same cell across death/reconnect and after the hearing.
        BlockPos cell = CityLayout.of(info).cellSpawn(p.getUUID().hashCode());
        p.stopRiding();
        if (p.isSleeping()) p.stopSleeping();
        p.teleportTo(lv, cell.getX() + 0.5D, cell.getY(), cell.getZ() + 0.5D, p.getYRot(), 0.0F);
    }
}
