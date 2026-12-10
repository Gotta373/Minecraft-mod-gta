package com.maniaccity.disposal;

import com.maniaccity.api.BaseDisposal;
import com.maniaccity.api.DisposalContext;
import com.maniaccity.data.CityData;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.item.ItemStack;

/** A body part or organ in hand, click a pig: it eats the evidence. */
public class FeedPigsMethod extends BaseDisposal {
    public FeedPigsMethod() {
        super("feed_pigs");
    }

    @Override
    public boolean tryDispose(DisposalContext ctx) {
        if (!(ctx.entity() instanceof Pig pig)) return false;
        ItemStack held = ctx.stack();
        if (!Bodies.isEvidenceItem(held)) return false;

        Bodies.destroyEvidenceOf(CityData.get(ctx.level().getServer()), held);
        held.shrink(1);
        ctx.level().sendParticles(ParticleTypes.CRIMSON_SPORE, pig.getX(), pig.getY() + 0.6D, pig.getZ(), 10, 0.3, 0.2, 0.3, 0.02);
        ctx.level().playSound(null, pig.blockPosition(), SoundEvents.GENERIC_EAT, SoundSource.NEUTRAL, 1.0F, 0.7F);
        say(ctx.player(), "Свинья всё съела.");
        return true;
    }
}
