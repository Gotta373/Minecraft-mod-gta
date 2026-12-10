package com.maniaccity.car;

import com.maniaccity.entity.CarEntity;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/** Server side of the driver's keys: engine, gears, auto mode, horn. Validated against the real seat. */
public final class CarService {
    private CarService() {}

    public static void handle(ServerPlayer p, String key) {
        if (!(p.getVehicle() instanceof CarEntity car) || car.getControllingPassenger() != p) return;
        switch (key) {
            case "engine" -> {
                if (car.isEngineOn() || car.isCranking()) {
                    car.stopEngine();
                } else if (car.getCondition() <= 0.0F) {
                    p.displayClientMessage(Component.translatable("msg.maniaccity.car_broken"), true);
                } else if (car.getFuel() <= 0.0F) {
                    p.displayClientMessage(Component.translatable("msg.maniaccity.car_empty"), true);
                } else if (!car.isAuto() && car.getGear() != Gearbox.NEUTRAL) {
                    p.displayClientMessage(Component.translatable("msg.maniaccity.car_neutral"), true);
                } else {
                    car.crank();
                }
            }
            case "up", "down" -> {
                if (car.isAuto()) {
                    p.displayClientMessage(Component.translatable("msg.maniaccity.car_auto_on"), true);
                    return;
                }
                if (!car.shiftAllowed()) return;
                int g = car.getGear() + (key.equals("up") ? 1 : -1);
                g = Math.max(Gearbox.REVERSE, Math.min(Gearbox.TOP, g));
                if (g == Gearbox.REVERSE && Math.abs(car.getForwardSpeed()) > 0.25D) {
                    p.level().playSound(null, car.blockPosition(), SoundEvents.ANVIL_LAND, SoundSource.NEUTRAL, 0.3F, 0.5F);
                    p.displayClientMessage(Component.translatable("msg.maniaccity.car_grind"), true);
                    return;
                }
                car.shiftTo(g);
            }
            case "auto" -> {
                car.setAuto(!car.isAuto());
                p.displayClientMessage(Component.translatable(car.isAuto() ? "msg.maniaccity.car_auto_on" : "msg.maniaccity.car_manual_on"), true);
            }
            case "horn" -> car.honk();
            case "radio" -> car.setRadio(car.getRadio() + 1);
            default -> {}
        }
    }
}
