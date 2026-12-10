package com.maniaccity.client;

import com.maniaccity.ManiacCity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** What the HUD shows, kept in sync by the "hud" packet. */
@Mod.EventBusSubscriber(modid = ManiacCity.MODID, value = Dist.CLIENT)
public final class ClientState {
    private ClientState() {}

    public static long money, dirty;
    public static int stars;
    public static int cents;
    public static String balance(){return com.maniaccity.util.Economy.display(money,cents);}
    public static boolean inCity;
    public static int day;
    /** Current world-shift target (job_target packet): what to do and where. */
    public static boolean jobOn;
    public static int jobX, jobY, jobZ, jobDone, jobTotal;
    public static long jobLeft;
    public static String jobKind = "";

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        money = 0L;
        cents = 0;
        dirty = 0L;
        stars = 0;
        inCity = false;
        day = 0;
        jobOn = false;
    }
}
