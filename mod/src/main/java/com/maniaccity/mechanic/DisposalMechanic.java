package com.maniaccity.mechanic;

import com.maniaccity.api.BaseMechanic;
import com.maniaccity.api.DisposalContext;
import com.maniaccity.api.DisposalMethod;
import com.maniaccity.library.DisposalMethods;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** Routes right clicks on entities and blocks to the first {@link DisposalMethod} that accepts them. */
public class DisposalMechanic extends BaseMechanic {
    public DisposalMechanic() {
        super("disposal");
    }

    private static boolean run(DisposalContext ctx) {
        for (DisposalMethod m : DisposalMethods.REGISTRY.all()) {
            if (m.tryDispose(ctx)) return true;
        }
        return false;
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onEntity(PlayerInteractEvent.EntityInteract event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || event.getLevel().isClientSide) return;
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        DisposalContext ctx = new DisposalContext(p, (ServerLevel) event.getLevel(), p.getMainHandItem(), event.getTarget(), null);
        if (run(ctx)) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || event.getLevel().isClientSide) return;
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        DisposalContext ctx = new DisposalContext(p, (ServerLevel) event.getLevel(), p.getMainHandItem(), null, event.getPos());
        if (run(ctx)) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
        }
    }
}
