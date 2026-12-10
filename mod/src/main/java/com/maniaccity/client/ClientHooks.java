package com.maniaccity.client;

import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;

/** Client side of the server-to-client packets. Only ever loaded on the client. */
public final class ClientHooks {
    private ClientHooks() {}

    public static void handle(String type, CompoundTag data) {
        Minecraft mc = Minecraft.getInstance();
        switch (type) {
            case "atm" -> {
                if(data.getBoolean("close")){if(mc.screen instanceof AtmScreen)mc.setScreen(null);}
                else mc.setScreen(new AtmScreen(data));
            }
            case "phone" -> {
                boolean keypad = data.getBoolean("button");
                if (data.getBoolean("open")) mc.setScreen(keypad ? new KeypadScreen(data) : new PhoneScreen(data));
                else if (keypad && mc.screen instanceof KeypadScreen ks) ks.update(data);
                else if (!keypad && mc.screen instanceof PhoneScreen ps) ps.update(data);
            }
            case "game" -> mc.setScreen(new MiniGameScreen(data.getString("job"), data.getString("game"),
                data.getInt("max"), data.getInt("seed")));
            case "shop" -> mc.setScreen(new ShopScreen(data));
            case "flat_lock" -> mc.setScreen(new FlatLockScreen(data));
            case "dealer" -> mc.setScreen(new DealerScreen(data));
            case "dealer_receipt" -> {
                ClientState.money = data.getLong("money");
                ClientState.cents = data.getInt("cents");
                if (mc.screen instanceof DealerScreen ds) ds.receipt(data);
            }
            case "garage" -> {
                if (mc.screen instanceof GarageScreen gs) gs.update(data); else mc.setScreen(new GarageScreen(data));
            }
            case "casino" -> {
                if (mc.screen instanceof CasinoScreen cs) cs.update(data); else mc.setScreen(new CasinoScreen(data));
            }
            case "dialog" -> {
                if (data.getBoolean("close")) {
                    if (mc.screen instanceof DialogScreen) mc.setScreen(null);
                } else if (mc.screen instanceof DialogScreen ds) {
                    ds.update(data);
                } else {
                    mc.setScreen(new DialogScreen(data));
                }
            }
            case "civic" -> {
                if (mc.screen instanceof CivicScreen cs) cs.update(data); else mc.setScreen(new CivicScreen(data));
            }
            case "origin" -> mc.setScreen(new OriginScreen());
            case "city_loading" -> {
                if (mc.screen instanceof CityLoadingScreen cls) cls.update(data);
                else if (!data.getBoolean("finished")) mc.setScreen(new CityLoadingScreen(data));
            }
            case "planner" -> {
                if (mc.screen instanceof PlannerScreen ps) ps.update(data); else mc.setScreen(new PlannerScreen(data));
            }
            case "job_target" -> {
                ClientState.jobOn = data.getBoolean("on");
                ClientState.jobX = data.getInt("x");
                ClientState.jobY = data.getInt("y");
                ClientState.jobZ = data.getInt("z");
                ClientState.jobKind = data.getString("kind");
                ClientState.jobDone = data.getInt("done");
                ClientState.jobTotal = data.getInt("total");
                ClientState.jobLeft = data.getLong("left");
            }
            case "hud" -> {
                ClientState.money = data.getLong("money");
                ClientState.cents = data.getInt("cents");
                ClientState.stars = data.getInt("stars");
                ClientState.dirty = data.getLong("dirty");
            }
            default -> {}
        }
    }
}
