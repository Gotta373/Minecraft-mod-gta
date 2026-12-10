package com.maniaccity.net;

import com.maniaccity.phone.JobService;
import com.maniaccity.phone.PhoneService;
import com.maniaccity.phone.ShopService;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;

/** Server side of the client-to-server packets. Everything is re-validated here, the client is never trusted. */
public final class ServerHooks {
    private ServerHooks() {}

    public static void handle(ServerPlayer p, String type, CompoundTag data) {
        switch (type) {
            case "atm" -> com.maniaccity.market.CashMachine.deposit(p,data);
            case "action" -> PhoneService.handle(p, data.getString("a"), data.getString("arg"));
            case "finish" -> JobService.finish(p, data.getString("job"), data.getInt("score"));
            case "flat_answer" -> com.maniaccity.mechanic.ApartmentLocks.finish(p,data);
            case "buy" -> {
                if (data.contains("pos")) ShopService.buyCase(p, net.minecraft.core.BlockPos.of(data.getLong("pos")), data.getInt("index"));
                else ShopService.buy(p, data.getInt("vendor"), data.getInt("index"));
            }
            case "car_crash" -> {
                if (p.getVehicle() instanceof com.maniaccity.entity.CarEntity car && car.getId() == data.getInt("car")
                    && car.getControllingPassenger() == p) {
                    car.crash(p, data.getDouble("loss"));
                }
            }
            case "car" -> com.maniaccity.car.CarService.handle(p, data.getString("k"));
            case "casino" -> com.maniaccity.casino.CasinoService.handle(p, data);
            case "dialog_act" -> com.maniaccity.dialog.DialogService.act(p, data);
            case "planner_act" -> com.maniaccity.civic.CivicService.plannerAct(p, data);
            case "civic_act" -> com.maniaccity.civic.CivicService.act(p, data);
            case "garage" -> com.maniaccity.garage.GarageService.handle(p, data);
            case "gun_fire" -> com.maniaccity.item.GunItem.tryFire(p);
            case "gun_reload" -> {
                if (p.getMainHandItem().getItem() instanceof com.maniaccity.item.FlameProjectorItem flame) flame.reload(p);
                else com.maniaccity.item.GunItem.tryReload(p);
            }
            case "pick_origin" -> com.maniaccity.mechanic.OriginService.apply(p, data.getInt("origin"));
            default -> {}
        }
    }
}
