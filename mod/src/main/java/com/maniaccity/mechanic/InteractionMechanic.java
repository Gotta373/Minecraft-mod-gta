package com.maniaccity.mechanic;

import com.maniaccity.Tuning;
import com.maniaccity.api.BaseMechanic;
import com.maniaccity.dialog.DialogService;
import com.maniaccity.entity.CitizenEntity;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** Right click on a citizen opens the dialogue window (talk, favours, trade). Captives, recruiters, gifts and sneaking keep their old behaviour. */
public class InteractionMechanic extends BaseMechanic {
    public InteractionMechanic() {
        super("interaction");
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEvent.EntityInteract event) {
        if (event.getHand() != InteractionHand.MAIN_HAND) return;
        if (event.getEntity().getMainHandItem().getItem() instanceof com.maniaccity.item.GunItem) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.PASS);
            return;
        }
        if (event.getLevel().isClientSide) return;
        if (!(event.getTarget() instanceof CitizenEntity c) || !(event.getEntity() instanceof ServerPlayer p)) return;

        boolean handled = false;
        if (c.isBound() && !(p.getMainHandItem().getItem() instanceof com.maniaccity.item.RopeItem)) {
            captive(p, c);
            handled = true;
        } else if (c.getProfession() == com.maniaccity.library.Professions.RECRUITER) {
            com.maniaccity.army.ArmyService.interact(p, c);
            handled = true;
        } else if (!p.isShiftKeyDown() && !TrustMechanic.isGift(p.getMainHandItem())
            && !(p.getMainHandItem().getItem() instanceof com.maniaccity.item.RopeItem)) {
            DialogService.open(p, c);
            handled = true;
        }
        if (handled) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
        }
    }

    /** Empty hand: free the captive. Shift: demand a ransom, then collect it once the family has paid. */
    private static void captive(ServerPlayer p, CitizenEntity c) {
        if (!p.getMainHandItem().isEmpty()) return;
        long now = p.level().getGameTime();
        if (!p.isShiftKeyDown()) {
            c.untie();
            p.displayClientMessage(Component.translatable("msg.maniaccity.rope_freed", c.getBaseName()), true);
            return;
        }
        if (c.getCaptor() != null && !c.getCaptor().equals(p.getUUID())) return;
        if (c.getRansomReadyAt() == 0L) {
            int sum = c.getProfession().isFamous() ? 3000 : 400 + p.getRandom().nextInt(600);
            c.demandRansom(now + Tuning.RANSOM_WAIT_TICKS, sum);
            p.displayClientMessage(Component.translatable("msg.maniaccity.ransom_demand", c.getBaseName(), sum), false);
            if (p.getRandom().nextFloat() < Tuning.RANSOM_POLICE_TIP && p.level() instanceof net.minecraft.server.level.ServerLevel sl) {
                com.maniaccity.dispatch.Dispatcher.call(sl, com.maniaccity.dispatch.DispatchType.POLICE, c.position(), null);
            }
        } else if (now < c.getRansomReadyAt()) {
            p.displayClientMessage(Component.translatable("msg.maniaccity.ransom_wait", (int) ((c.getRansomReadyAt() - now) / 20L)), true);
        } else {
            int sum = c.getRansomAmount();
            com.maniaccity.util.Economy.addDirty(p, sum);
            c.untie();
            c.addTrust(p.getUUID(), -100f);
            com.maniaccity.data.CityData.get(p.server).addSuspicion(p.getUUID(), Tuning.RANSOM_SUSPICION);
            p.displayClientMessage(Component.translatable("msg.maniaccity.ransom_paid", sum), false);
        }
    }
}
