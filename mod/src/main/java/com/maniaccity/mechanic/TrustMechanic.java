package com.maniaccity.mechanic;

import com.maniaccity.Tuning;
import com.maniaccity.api.BaseMechanic;
import com.maniaccity.entity.CitizenEntity;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.Map;

/**
 * Trust is built slowly by spending time near people, faster with gifts and legal businesses.
 * Only trusted citizens agree to follow you (sneak + right click with an empty hand).
 */
public class TrustMechanic extends BaseMechanic {
    private static final Map<Item, Float> GIFTS = Map.ofEntries(
        Map.entry(Items.BREAD, 3f), Map.entry(Items.COOKIE, 2f), Map.entry(Items.APPLE, 2f),
        Map.entry(Items.COOKED_BEEF, 4f), Map.entry(Items.COOKED_PORKCHOP, 4f),
        Map.entry(Items.GOLDEN_APPLE, 12f), Map.entry(Items.DIAMOND, 15f));

    /** Passive "getting to know you" trust stops here; the rest has to be earned. */
    private static final float PASSIVE_CAP = 40f;

    public TrustMechanic() {
        super("trust");
    }

    @SubscribeEvent
    public void onInteract(PlayerInteractEvent.EntityInteract event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || event.getLevel().isClientSide) return;
        if (!(event.getTarget() instanceof CitizenEntity c) || !(event.getEntity() instanceof ServerPlayer p)) return;
        ServerLevel level = (ServerLevel) event.getLevel();
        ItemStack held = p.getMainHandItem();
        long now = level.getGameTime();

        Float gift = GIFTS.get(held.getItem());
        if (gift != null) {
            if (now - c.getPersistentData().getLong("gift_cd") < 1200L) {
                p.displayClientMessage(Component.translatable("msg.maniaccity.no_more_gifts", c.getBaseName()), true);
            } else {
                c.getPersistentData().putLong("gift_cd", now);
                c.addTrust(p.getUUID(), gift);
                com.maniaccity.civic.Civic.help(p, com.maniaccity.civic.Civic.classOf(c), 0.6F, 2.0F);
                if (!p.isCreative()) held.shrink(1);
                level.sendParticles(ParticleTypes.HEART, c.getX(), c.getEyeY() + 0.4D, c.getZ(), 5, 0.3, 0.2, 0.3, 0.0);
                report(p, c);
            }
        } else if (p.isShiftKeyDown() && held.isEmpty()) {
            if (c.getProfession().isLaw()) {
                p.displayClientMessage(Component.translatable("msg.maniaccity.lure_refused_law", c.getBaseName()), true);
            } else if (c.getTrust(p.getUUID()) >= Tuning.TRUST_TO_LURE) {
                c.startLure(p);
                p.displayClientMessage(Component.translatable("msg.maniaccity.lure_ok", c.getBaseName()), true);
            } else {
                p.displayClientMessage(Component.translatable("msg.maniaccity.lure_no", c.getBaseName(),
                    (int) c.getTrust(p.getUUID()), (int) Tuning.TRUST_TO_LURE), true);
            }
        } else {
            report(p, c);
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
    }

    public static boolean isGift(ItemStack stack) {
        return GIFTS.containsKey(stack.getItem());
    }

    /** Gives the gift in the main hand to the citizen. Returns the reply key: gift_ok, gift_cd (too soon) or gift_none. */
    public static String gift(ServerPlayer p, CitizenEntity c) {
        ItemStack held = p.getMainHandItem();
        Float value = GIFTS.get(held.getItem());
        if (value == null) return "gift_none";
        long now = p.level().getGameTime();
        if (now - c.getPersistentData().getLong("gift_cd") < 1200L) return "gift_cd";
        c.getPersistentData().putLong("gift_cd", now);
        c.addTrust(p.getUUID(), value);
        com.maniaccity.civic.Civic.help(p, com.maniaccity.civic.Civic.classOf(c), 0.6F, 2.0F);
        if (!p.isCreative()) held.shrink(1);
        if (p.level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.HEART, c.getX(), c.getEyeY() + 0.4D, c.getZ(), 5, 0.3, 0.2, 0.3, 0.0);
        }
        return "gift_ok";
    }

    private static void report(ServerPlayer p, CitizenEntity c) {
        p.displayClientMessage(Component.translatable("msg.maniaccity.trust", c.getBaseName(), (int) c.getTrust(p.getUUID())), true);
    }

    @Override
    public void onServerTick(MinecraftServer server, long now) {
        if (now % 100 != 0) return;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p.isSpectator() || BloodMechanic.isBloody(p)) continue;
            for (CitizenEntity c : p.serverLevel().getEntitiesOfClass(CitizenEntity.class, p.getBoundingBox().inflate(6.0D),
                x -> x.isAlive() && x.hasLineOfSight(p))) {
                if (c.getTrust(p.getUUID()) < PASSIVE_CAP) c.addTrust(p.getUUID(), 0.5f);
            }
        }
    }
}
