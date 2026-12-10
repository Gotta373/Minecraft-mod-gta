package com.maniaccity.alcohol;

import com.maniaccity.ManiacCity;
import com.maniaccity.registry.ModEffects;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.SleepFinishedTimeEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Locale;

@Mod.EventBusSubscriber(modid = ManiacCity.MODID)
public final class IntoxicationService {
    private static final String KEY = "ManiacCityAlcohol";
    private static final String PENDING = "PendingGrams";
    private static final String BAC = "BacPermille";
    private static final String QUEASY = "QueasySeconds";
    private static final String COOLDOWN = "VomitCooldown";
    private static final String TOXIC = "ToxicSeconds";

    private IntoxicationService() {}

    public static void drink(ServerPlayer player, int sipMl, double abvPercent) {
        CompoundTag root = player.getPersistentData();
        CompoundTag tag = root.getCompound(KEY);
        AlcoholModel.State state = AlcoholModel.drink(read(tag), sipMl, abvPercent);
        save(tag, state);
        root.put(KEY, tag);
        status(player, "message.maniaccity.alcohol.drink", sipMl, formattedBac(state.bac()));
    }

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer p)
            || p.tickCount % 20 != 0 || !p.isAlive() || p.isSpectator()) return;
        CompoundTag root = p.getPersistentData();
        if (!root.contains(KEY, Tag.TAG_COMPOUND)) return;
        CompoundTag tag = root.getCompound(KEY);
        AlcoholModel.State before = read(tag);
        AlcoholModel.State state = AlcoholModel.step(before);
        if (state.pendingGrams() == 0.0 && state.bac() == 0.0) {
            clear(p);
            return;
        }
        int band = AlcoholModel.band(state.bac());
        var effect = ModEffects.INTOXICATION.get();
        MobEffectInstance current = p.getEffect(effect);
        if (current != null && band != current.getAmplifier()) {
            p.removeEffect(effect);
            current = null;
        }
        if (band >= 0 && (current == null || current.getDuration() <= 40)) {
            p.addEffect(new MobEffectInstance(effect, 100, band, false, false, true));
        }

        int cooldown = Math.max(0, tag.getInt(COOLDOWN) - 1);
        int queasy = state.bac() >= AlcoholModel.VOMIT_AT && !p.isSleeping() ? tag.getInt(QUEASY) + 1 : 0;
        if (queasy >= 4 && cooldown == 0) {
            vomit(p);
            state = AlcoholModel.vomit(state);
            queasy = 0;
            cooldown = 40;
        } else if (band != AlcoholModel.band(before.bac()) || (p.tickCount % 100 == 0 && !p.isPassenger())) {
            status(p, "message.maniaccity.alcohol.bac", formattedBac(state.bac()));
        }
        int toxic = state.bac() >= AlcoholModel.TOXIC_AT ? tag.getInt(TOXIC) + 1 : 0;
        if (toxic >= 10) {
            p.hurt(p.damageSources().magic(), 1.0F);
            toxic = 0;
        }
        tag.putInt(QUEASY, queasy);
        tag.putInt(COOLDOWN, cooldown);
        tag.putInt(TOXIC, toxic);
        save(tag, state);
    }

    @SubscribeEvent
    public static void sleepFinished(SleepFinishedTimeEvent event) {
        if (event.getLevel() instanceof ServerLevel level) {
            for (ServerPlayer player : level.players()) {
                if (player.isSleepingLongEnough()) clear(player);
            }
        }
    }

    @SubscribeEvent
    public static void clonePlayer(PlayerEvent.Clone event) {
        if (event.isWasDeath()) return;
        CompoundTag original = event.getOriginal().getPersistentData();
        if (original.contains(KEY, Tag.TAG_COMPOUND)) {
            event.getEntity().getPersistentData().put(KEY, original.getCompound(KEY).copy());
        }
    }

    private static void clear(ServerPlayer p) {
        if (!p.getPersistentData().contains(KEY, Tag.TAG_COMPOUND)) return;
        p.getPersistentData().remove(KEY);
        p.removeEffect(ModEffects.INTOXICATION.get());
        status(p, "message.maniaccity.alcohol.sober");
    }

    private static void vomit(ServerPlayer p) {
        p.stopUsingItem();
        p.causeFoodExhaustion(6.0F);
        ServerLevel level = p.serverLevel();
        Vec3 look = p.getLookAngle();
        Vec3 at = p.getEyePosition().add(look.x * 0.6, look.y * 0.25 - 0.25, look.z * 0.6);
        level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(Items.BAKED_POTATO)),
            at.x, at.y, at.z, 16, 0.21, 0.13, 0.21, 0.10);
        level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(Items.ROTTEN_FLESH)),
            at.x, at.y, at.z, 10, 0.19, 0.14, 0.19, 0.11);
        level.playSound(null, p.blockPosition(), SoundEvents.PLAYER_BURP, SoundSource.PLAYERS, 0.8F, 0.63F);
        status(p, "message.maniaccity.alcohol.vomit");
    }

    private static AlcoholModel.State read(CompoundTag tag) {
        return new AlcoholModel.State(tag.getDouble(PENDING), tag.getDouble(BAC));
    }

    private static void save(CompoundTag tag, AlcoholModel.State state) {
        tag.putDouble(PENDING, state.pendingGrams());
        tag.putDouble(BAC, state.bac());
    }

    private static String formattedBac(double bac) {
        return String.format(Locale.ROOT, "%.2f", bac);
    }

    private static void status(ServerPlayer p, String key, Object... args) {
        p.displayClientMessage(Component.translatable(key, args), true);
    }
}
