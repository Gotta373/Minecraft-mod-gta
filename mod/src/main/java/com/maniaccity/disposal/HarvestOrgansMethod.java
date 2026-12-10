package com.maniaccity.disposal;

import com.maniaccity.api.BaseDisposal;
import com.maniaccity.api.DisposalContext;
import com.maniaccity.entity.CorpseEntity;
import com.maniaccity.mechanic.BloodMechanic;
import com.maniaccity.registry.ModItems;
import com.maniaccity.util.ItemHelper;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Scalpel + corpse: cut out an organ (up to three per body). Organs smell strongly and sell on the black market. */
public class HarvestOrgansMethod extends BaseDisposal {
    public HarvestOrgansMethod() {
        super("harvest_organs");
    }

    @Override
    public boolean tryDispose(DisposalContext ctx) {
        CorpseEntity corpse = ctx.entity() == null ? null : Bodies.corpse(ctx.entity());
        ItemStack tool = ctx.stack();
        if (corpse == null || !tool.is(ModItems.SCALPEL.get())) return false;
        if (corpse.getOrgansTaken() >= 3) {
            say(ctx.player(), "Больше нечего забирать.");
            return true;
        }
        Item organ = ModItems.ORGANS[ctx.level().random.nextInt(ModItems.ORGANS.length)].get();
        ItemHelper.give(ctx.player(), Bodies.makeItem(ctx.player(), corpse, organ, true));
        corpse.setOrgansTaken(corpse.getOrgansTaken() + 1);

        BloodMechanic.spill(ctx.level(), corpse.blockPosition(), corpse.getVictimId(), ctx.player().getUUID(), 1);
        BloodMechanic.markBloody(ctx.player(), 2400L);
        Bodies.damage(ctx.player(), tool, 1);
        ctx.level().playSound(null, corpse.blockPosition(), SoundEvents.SLIME_SQUISH, SoundSource.PLAYERS, 1.0F, 0.6F);
        say(ctx.player(), "Орган извлечён (" + corpse.getOrgansTaken() + "/3).");
        return true;
    }
}
