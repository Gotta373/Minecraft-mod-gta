package com.maniaccity.client;

import com.maniaccity.ManiacCity;
import com.maniaccity.entity.CarEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.resources.sounds.TickableSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Car radio: stations are looping vanilla music discs heard by whoever sits in the car. */
@Mod.EventBusSubscriber(modid = ManiacCity.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class CarRadio {
    private CarRadio() {}

    private static final SoundEvent[] STATIONS = {null, SoundEvents.MUSIC_DISC_CAT, SoundEvents.MUSIC_DISC_BLOCKS,
        SoundEvents.MUSIC_DISC_CHIRP, SoundEvents.MUSIC_DISC_FAR};

    private static Station playing;

    private static final class Station extends AbstractSoundInstance implements TickableSoundInstance {
        final CarEntity car;
        final int station;
        boolean stopped;

        Station(CarEntity car, int station) {
            super(STATIONS[station], SoundSource.RECORDS, RandomSource.create());
            this.car = car;
            this.station = station;
            this.looping = true;
            this.volume = 0.6F;
            this.attenuation = SoundInstance.Attenuation.NONE;
        }

        @Override public boolean isStopped() { return stopped; }

        @Override
        public void tick() {
            Minecraft mc = Minecraft.getInstance();
            if (car.isRemoved() || mc.player == null || !car.hasPassenger(mc.player) || car.getRadio() != station) stopped = true;
        }
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (playing != null && playing.isStopped()) playing = null;
        if (mc.player == null || !(mc.player.getVehicle() instanceof CarEntity car)) return;
        int st = car.getRadio();
        if (st > 0 && st < STATIONS.length && (playing == null || playing.station != st)) {
            if (playing != null) playing.stopped = true;
            playing = new Station(car, st);
            mc.getSoundManager().play(playing);
        }
    }
}
