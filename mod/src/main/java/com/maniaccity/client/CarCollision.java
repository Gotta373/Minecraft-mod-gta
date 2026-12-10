package com.maniaccity.client;

import com.maniaccity.ManiacCity;
import com.maniaccity.car.CarDef;
import com.maniaccity.car.CarMesh;
import com.maniaccity.entity.CarEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Cars are solid for a walking player. The vanilla hit box of a car is a 2.2 x 2.2 square that cannot follow the car's
 * heading, so a pedestrian could walk through the front or the tail of a long car. The player moves on his own client, so
 * the client pushes him out of the real, rotated outline of the car (taken from the car's mesh) at the end of every tick.
 */
@Mod.EventBusSubscriber(modid = ManiacCity.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class CarCollision {
    private CarCollision() {}

    private static final double PLAYER_RADIUS = 0.3D;

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        Player p = mc.player;
        if (p == null || mc.level == null || p.isPassenger() || p.isSpectator()) return;
        AABB search = p.getBoundingBox().inflate(7.0D, 1.0D, 7.0D);
        for (CarEntity car : mc.level.getEntitiesOfClass(CarEntity.class, search)) {
            if (car.isRemoved()) continue;
            pushOut(p, car);
        }
    }

    private static void pushOut(Player p, CarEntity car) {
        CarDef def = car.getModel();
        double roof = car.getY() + def.hitHeight;
        if (p.getY() >= roof - 0.15D || p.getY() + p.getBbHeight() <= car.getY() + 0.1D) return;   // above or below the car
        CarMesh mesh = def.mesh();
        double r = Math.toRadians(car.getYRot());
        double fx = -Math.sin(r), fz = Math.cos(r), lx = Math.cos(r), lz = Math.sin(r);
        double dx = p.getX() - car.getX(), dz = p.getZ() - car.getZ();
        double along = dx * fx + dz * fz - mesh.centerZ();
        double side = dx * lx + dz * lz;
        double hl = mesh.halfLength() + PLAYER_RADIUS, hw = mesh.halfWidth() + PLAYER_RADIUS;
        if (Math.abs(along) >= hl || Math.abs(side) >= hw) return;
        double penAlong = hl - Math.abs(along), penSide = hw - Math.abs(side);
        double pushAlong = 0.0D, pushSide = 0.0D;
        if (penAlong < penSide) pushAlong = (along >= 0.0D ? 1.0D : -1.0D) * penAlong;
        else pushSide = (side >= 0.0D ? 1.0D : -1.0D) * penSide;
        p.setPos(p.getX() + pushAlong * fx + pushSide * lx, p.getY(), p.getZ() + pushAlong * fz + pushSide * lz);
    }
}
