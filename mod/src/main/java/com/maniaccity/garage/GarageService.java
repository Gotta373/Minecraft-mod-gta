package com.maniaccity.garage;

import com.maniaccity.Tuning;
import com.maniaccity.data.CityData;
import com.maniaccity.entity.CarEntity;
import com.maniaccity.net.Net;
import com.maniaccity.util.Economy;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;

import javax.annotation.Nullable;
import java.util.Comparator;

/** Workshop services: repair, engine and tyre tuning, repaint, and selling a car (your own, or no questions asked). */
public final class GarageService {
    private GarageService() {}

    @Nullable
    private static CarEntity nearestCar(ServerPlayer p) {
        return p.level().getEntitiesOfClass(CarEntity.class, new AABB(p.blockPosition()).inflate(8.0D),
            c -> c.isAlive() && !c.isAmbient() && c.showroomTier() < 0 && c.getPassengers().stream().noneMatch(e -> e instanceof ServerPlayer))
            .stream().min(Comparator.comparingDouble(c -> c.distanceToSqr(p))).orElse(null);
    }

    // workshop prices follow the class of the car: parts for a supercar cost far more than for an economy hatch
    private static float mult(CarEntity c) { return c.getModel().cls.garageMult; }
    public static int repairPrice(CarEntity c) { return (int) Math.ceil((100.0F - c.getCondition()) * Tuning.REPAIR_PER_POINT * mult(c)); }
    public static int enginePrice(CarEntity c) { return Math.round(Tuning.ENGINE_UPGRADE_BASE * (c.getEngineLevel() + 1) * mult(c)); }
    public static int tirePrice(CarEntity c) { return Math.round(Tuning.TIRE_UPGRADE_BASE * (c.getTireLevel() + 1) * mult(c)); }
    public static int repaintPrice(CarEntity c) { return Math.round(Tuning.REPAINT_PRICE * mult(c)); }
    public static int platePrice(CarEntity c, ServerPlayer p) {
        int base = isLegalSale(c, p) ? 180 : Math.max(320, Math.round(c.getModel().price * 0.22F));
        return Math.round(base * mult(c));
    }

    /** What the car fetches at a dealer: about two thirds of the new price, falls with damage, tuning adds to it, emergency vehicles are worth double. */
    public static int value(CarEntity c) {
        double v = c.getModel().price * Tuning.RESALE_SHARE * (c.getCondition() / 100.0D) * (1.0D + 0.3D * c.getEngineLevel() + 0.1D * c.getTireLevel());
        return (int) Math.round(c.isEmergency() ? v * 2.0D : v);
    }

    public static boolean isLegalSale(CarEntity c, ServerPlayer p) {
        return !c.isEmergency() && p.getUUID().equals(c.getOwner());
    }

    public static void open(ServerPlayer p) {
        send(p, "");
    }

    private static boolean nearGarage(ServerPlayer p) {
        net.minecraft.core.BlockPos base = p.blockPosition();
        for (net.minecraft.core.BlockPos pos : net.minecraft.core.BlockPos.betweenClosed(
                base.offset(-10, -4, -10), base.offset(10, 4, 10))) {
            if (p.level().getBlockState(pos).getBlock() instanceof com.maniaccity.block.GarageBayBlock) return true;
        }
        return false;
    }

    public static void handle(ServerPlayer p, CompoundTag d) {
        if (!nearGarage(p)) return;
        CarEntity c = nearestCar(p);
        String a = d.getString("a");
        if (c == null) {
            send(p, "no_car");
            return;
        }
        String msg = "";
        switch (a) {
            case "repair" -> {
                int price = repairPrice(c);
                if (price <= 0) msg = "nothing";
                else if (Economy.take(p, price)) { c.setCondition(100.0F); msg = "repaired"; }
            }
            case "engine" -> {
                if (c.isEmergency()) msg = "emergency";
                else if (c.getEngineLevel() >= Tuning.MAX_TUNE) msg = "maxed";
                else if (Economy.take(p, enginePrice(c))) { c.setEngineLevel(c.getEngineLevel() + 1); msg = "tuned"; }
            }
            case "tires" -> {
                if (c.isEmergency()) msg = "emergency";
                else if (c.getTireLevel() >= Tuning.MAX_TUNE) msg = "maxed";
                else if (Economy.take(p, tirePrice(c))) { c.setTireLevel(c.getTireLevel() + 1); msg = "tuned"; }
            }
            case "repaint" -> {
                if (c.isEmergency() || c.isShiftLoan()) msg = "emergency";
                else if (c.getModel().palette.length <= 1) msg = "nothing";
                else if (Economy.take(p, repaintPrice(c))) {
                    c.setColor(c.getColor() + 1);
                    CityData.get(p.server).addSuspicion(p.getUUID(), -4.0F);
                    msg = "repainted";
                }
            }
            case "replate" -> {
                if (c.isEmergency() || c.isShiftLoan() || com.maniaccity.phone.CityJobs.assigned(c)) msg = "emergency";
                else {
                    CityData cd = CityData.get(p.server);
                    boolean stolen = !isLegalSale(c, p);
                    if (Economy.take(p, platePrice(c, p))) {
                        c.setOwner(p.getUUID());
                        c.setRegistration(java.util.UUID.randomUUID());
                        c.setStolenReported(false);
                        c.setAmbient(false);
                        cd.addSuspicion(p.getUUID(), stolen ? -14.0F : -8.0F);
                        msg = stolen ? "legalized" : "replated";
                    }
                }
            }
            case "sell" -> {
                if (c.isShiftLoan() || com.maniaccity.phone.CityJobs.assigned(c)) { send(p, "emergency"); return; }
                int v = value(c);
                c.ejectPassengers();
                if (isLegalSale(c, p)) {
                    Economy.addIncome(p, v);
                    msg = "sold";
                } else {
                    Economy.addDirty(p, Math.round(v * Tuning.CHOP_SHARE));
                    CityData.get(p.server).addSuspicion(p.getUUID(), c.isEmergency() ? 2.5F : 0.5F);
                    msg = "chopped";
                }
                c.discard();
                send(p, msg.equals("sold") ? "sold" : "chopped");
                return;
            }
            default -> {}
        }
        send(p, msg);
    }

    private static void send(ServerPlayer p, String msg) {
        CompoundTag t = new CompoundTag();
        t.putString("msg", msg);
        CarEntity c = nearestCar(p);
        if (c != null) {
            t.putBoolean("car", true);
            t.putString("carId", c.getModel().id);
            t.putString("plate", c.plate()); t.putString("vin", c.vin());
            t.putFloat("cond", c.getCondition());
            t.putInt("eng", c.getEngineLevel());
            t.putInt("tires", c.getTireLevel());
            t.putInt("repair", repairPrice(c));
            t.putInt("enginePrice", enginePrice(c));
            t.putInt("tirePrice", tirePrice(c));
            t.putInt("repaintPrice", repaintPrice(c));
            t.putInt("platePrice", platePrice(c, p));
            t.putBoolean("canPaint", !c.isEmergency() && !c.isShiftLoan() && c.getModel().palette.length > 1);
            t.putBoolean("canPlate", !c.isEmergency() && !c.isShiftLoan() && !com.maniaccity.phone.CityJobs.assigned(c));
            t.putBoolean("shiftLoan", c.isShiftLoan() || com.maniaccity.phone.CityJobs.assigned(c));
            t.putInt("value", value(c));
            t.putBoolean("legal", isLegalSale(c, p));
            t.putBoolean("emergency", c.isEmergency());
        }
        Net.send(p, "garage", t);
    }
}
