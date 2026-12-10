package com.maniaccity.client;

import com.maniaccity.ManiacCity;
import com.maniaccity.car.CarInput;
import com.maniaccity.entity.CarEntity;
import com.maniaccity.net.Net;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

/** Driver controls. W/S gas and brake, A/D steering, space handbrake (vanilla keys); the rest are bound here. */
public final class CarKeys {
    private CarKeys() {}

    public static final String CATEGORY = "key.categories.maniaccity";
    public static final KeyMapping ENGINE = new KeyMapping("key.maniaccity.car_engine", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, CATEGORY);
    public static final KeyMapping GEAR_UP = new KeyMapping("key.maniaccity.car_gear_up", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_X, CATEGORY);
    public static final KeyMapping GEAR_DOWN = new KeyMapping("key.maniaccity.car_gear_down", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_Z, CATEGORY);
    public static final KeyMapping AUTO = new KeyMapping("key.maniaccity.car_auto", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, CATEGORY);
    public static final KeyMapping RADIO = new KeyMapping("key.maniaccity.car_radio", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_N, CATEGORY);
    public static final KeyMapping HORN = new KeyMapping("key.maniaccity.car_horn", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_H, CATEGORY);

    @Mod.EventBusSubscriber(modid = ManiacCity.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class Register {
        @SubscribeEvent
        public static void onKeys(RegisterKeyMappingsEvent event) {
            event.register(ENGINE);
            event.register(GEAR_UP);
            event.register(GEAR_DOWN);
            event.register(AUTO);
            event.register(HORN);
            event.register(RADIO);
        }
    }

    @Mod.EventBusSubscriber(modid = ManiacCity.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
    public static final class Tick {
        @SubscribeEvent
        public static void onTick(TickEvent.ClientTickEvent event) {
            if (event.phase != TickEvent.Phase.END) return;
            Minecraft mc = Minecraft.getInstance();
            boolean driving = mc.player != null && mc.player.getVehicle() instanceof CarEntity car
                && car.getControllingPassenger() == mc.player && mc.screen == null;
            CarInput.handbrake = driving && mc.options.keyJump.isDown();
            if (!driving) {
                while (ENGINE.consumeClick() || GEAR_UP.consumeClick() || GEAR_DOWN.consumeClick()
                    || AUTO.consumeClick() || HORN.consumeClick() || RADIO.consumeClick()) { /* drain */ }
                return;
            }
            while (ENGINE.consumeClick()) send("engine");
            while (GEAR_UP.consumeClick()) send("up");
            while (GEAR_DOWN.consumeClick()) send("down");
            while (AUTO.consumeClick()) send("auto");
            while (HORN.consumeClick()) send("horn");
            while (RADIO.consumeClick()) send("radio");
        }

        private static void send(String k) {
            CompoundTag t = new CompoundTag();
            t.putString("k", k);
            Net.sendToServer("car", t);
        }
    }
}
