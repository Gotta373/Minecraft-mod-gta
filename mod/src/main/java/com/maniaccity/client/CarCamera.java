package com.maniaccity.client;

import com.maniaccity.ManiacCity;
import com.maniaccity.entity.CarEntity;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityMountEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Start at the wheel, allow F5 in the car and restore the player's previous perspective on exit.
 *
 * While driving, the player's view yaw is kept as "car heading + offset" and written once per client tick together with
 * the previous tick's value, so the game interpolates the camera exactly like the car body (no 20 Hz steps). In the chase
 * view the offset eases back to zero when the mouse is still, so the camera always ends up behind the car instead of
 * looking at it from a slight angle.
 */
@Mod.EventBusSubscriber(modid = ManiacCity.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class CarCamera {
    private CarCamera() {}

    /** View yaw minus car heading, degrees. */
    private static float rel;
    /** The yaw this class wrote at the end of the previous tick. */
    private static float lastSet;
    private static int lastCarId = -1;
    private static CameraType previous;

    @SubscribeEvent
    public static void handsAtWheel(RenderHandEvent event) {
        var mc=Minecraft.getInstance();
        var p=mc.player;
        if (p!=null && p.getVehicle() instanceof CarEntity car && car.getControllingPassenger()==p
            && !p.isUsingItem() && !event.getItemStack().is(net.minecraft.world.item.Items.FILLED_MAP)) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onMount(EntityMountEvent event) {
        if (!event.getLevel().isClientSide()) return;
        Minecraft mc = Minecraft.getInstance();
        if (event.getEntityMounting() != mc.player || !(event.getEntityBeingMounted() instanceof CarEntity)) return;
        if(event.isMounting()){
            previous=mc.options.getCameraType();mc.options.setCameraType(CameraType.FIRST_PERSON);
        }else if(previous!=null){mc.options.setCameraType(previous);previous=null;}
        lastCarId = -1;
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        Player p = mc.player;
        if (p == null || mc.level == null || !(p.getVehicle() instanceof CarEntity car) || car.getControllingPassenger() != p) {
            lastCarId = -1;
            return;
        }
        float carYaw = car.getYRot();
        if (lastCarId != car.getId()) {
            lastCarId = car.getId();
            rel=0;lastSet=carYaw;p.setYRot(carYaw);p.yRotO=carYaw;p.setYHeadRot(carYaw);p.yHeadRotO=carYaw;
            p.setXRot(0);p.xRotO=0;
            return;
        }
        if (mc.isPaused()) return;
        float mouse = Mth.wrapDegrees(p.getYRot() - lastSet);   // what the mouse turned during this tick
        rel += mouse;
        if (mc.options.getCameraType() == CameraType.THIRD_PERSON_BACK && Math.abs(mouse) < 0.01F) {
            rel *= 0.94F;                                       // glide back behind the car
            if (Math.abs(rel) < 0.05F) rel = 0.0F;
        }
        rel = Mth.wrapDegrees(rel);
        float now = carYaw + rel;
        float before = now - Mth.wrapDegrees(now - (lastSet + mouse));   // previous value on the same turn as 'now'
        p.setYRot(now);
        p.yRotO = before;
        p.setYHeadRot(now);
        p.yHeadRotO = before;
        lastSet = now;
    }
}
