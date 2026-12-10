package com.maniaccity.disposal;

import com.maniaccity.api.BaseDisposal;
import com.maniaccity.api.DisposalContext;
import com.maniaccity.data.CityData;
import com.maniaccity.entity.CorpseEntity;
import com.maniaccity.item.ButcherBagItem;
import com.maniaccity.item.EvidenceItem;
import com.maniaccity.library.EvidenceTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Shovel + corpse: bury the whole body under it. Shovel on soil with a body part, organ or bag in the off hand:
 * bury that. Buried evidence is hidden from eyes but still smells (less) to dogs.
 */
public class BuryMethod extends BaseDisposal {
    private static final float SOIL = 0.7f;

    public BuryMethod() {
        super("bury");
    }

    @Override
    public boolean tryDispose(DisposalContext ctx) {
        if (!Bodies.isShovel(ctx.stack())) return false;
        CityData data = CityData.get(ctx.level().getServer());

        CorpseEntity corpse = ctx.entity() == null ? null : Bodies.corpse(ctx.entity());
        if (corpse != null) {
            BlockPos below = corpse.blockPosition().below();
            if (!ctx.level().getBlockState(below).is(BlockTags.MINEABLE_WITH_SHOVEL)) {
                say(ctx.player(), "Здесь не выкопать могилу: нужна земля, песок или гравий.");
                return true;
            }
            Bodies.convert(data, corpse.getEvidenceId(), EvidenceTypes.GRAVE.id(), corpse.position(), false, SOIL);
            corpse.discard();
            finish(ctx, below);
            return true;
        }

        if (ctx.block() == null) return false;
        ItemStack off = ctx.player().getOffhandItem();
        boolean part = off.getItem() instanceof EvidenceItem;
        boolean bag = off.getItem() instanceof ButcherBagItem;
        if (!part && !bag) return false;

        BlockPos pos = ctx.block();
        BlockState state = ctx.level().getBlockState(pos);
        if (!state.is(BlockTags.MINEABLE_WITH_SHOVEL)) return false;
        Vec3 at = Vec3.atCenterOf(pos);

        if (part) {
            Bodies.convert(data, EvidenceItem.getEvidenceId(off), EvidenceTypes.GRAVE.id(), at, false, SOIL);
            off.shrink(1);
        } else {
            for (ItemStack inner : ButcherBagItem.contents(off)) {
                Bodies.convert(data, EvidenceItem.getEvidenceId(inner), EvidenceTypes.GRAVE.id(), at, false, SOIL);
            }
            off.getOrCreateTag().remove("Contents");
        }
        finish(ctx, pos);
        return true;
    }

    private static void finish(DisposalContext ctx, BlockPos pos) {
        Bodies.damage(ctx.player(), ctx.stack(), 3);
        ctx.level().playSound(null, pos, SoundEvents.GRAVEL_BREAK, SoundSource.PLAYERS, 1.0F, 0.8F);
        say(ctx.player(), "Закопано.");
    }
}
