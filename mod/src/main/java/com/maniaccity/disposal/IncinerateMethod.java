package com.maniaccity.disposal;

import com.maniaccity.api.BaseDisposal;
import com.maniaccity.api.DisposalContext;
import com.maniaccity.data.CityData;
import com.maniaccity.data.Evidence;
import com.maniaccity.item.ButcherBagItem;
import com.maniaccity.item.EvidenceItem;
import com.maniaccity.library.EvidenceTypes;
import com.maniaccity.util.Evidences;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Burn parts, organs or a whole bag in a lit furnace or campfire. The smoke is visible for a minute. */
public class IncinerateMethod extends BaseDisposal {
    public IncinerateMethod() {
        super("incinerate");
    }

    @Override
    public boolean tryDispose(DisposalContext ctx) {
        if (ctx.block() == null) return false;
        ItemStack held = ctx.stack();
        boolean part = held.getItem() instanceof EvidenceItem;
        boolean bag = held.getItem() instanceof ButcherBagItem;
        if (!part && !bag) return false;

        BlockPos pos = ctx.block();
        BlockState state = ctx.level().getBlockState(pos);
        boolean furnace = state.getBlock() instanceof AbstractFurnaceBlock && state.getValue(AbstractFurnaceBlock.LIT);
        boolean fire = CampfireBlock.isLitCampfire(state);
        if (!furnace && !fire) return false;

        CityData data = CityData.get(ctx.level().getServer());
        int burned = 0;
        if (part) {
            data.destroy(EvidenceItem.getEvidenceId(held));
            held.shrink(1);
            burned = 1;
        } else {
            for (ItemStack inner : ButcherBagItem.contents(held)) {
                data.destroy(EvidenceItem.getEvidenceId(inner));
                burned++;
            }
            held.getOrCreateTag().remove("Contents");
        }
        if (burned == 0) return false;

        Evidence smoke = Evidences.create(ctx.level(), EvidenceTypes.SMOKE, Vec3.atCenterOf(pos.above()), null, ctx.player().getUUID());
        smoke.label = "smoke";
        ctx.level().sendParticles(ParticleTypes.LARGE_SMOKE, pos.getX() + 0.5D, pos.getY() + 1.2D, pos.getZ() + 0.5D, 25, 0.2, 0.4, 0.2, 0.03);
        ctx.level().playSound(null, pos, SoundEvents.FIRE_AMBIENT, SoundSource.BLOCKS, 1.0F, 0.6F);
        say(ctx.player(), "Сожжено: " + burned + ". Дым могут заметить.");
        return true;
    }
}
