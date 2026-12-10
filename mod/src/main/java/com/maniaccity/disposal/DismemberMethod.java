package com.maniaccity.disposal;

import com.maniaccity.api.BaseDisposal;
import com.maniaccity.api.DisposalContext;
import com.maniaccity.data.CityData;
import com.maniaccity.entity.CorpseEntity;
import com.maniaccity.mechanic.BloodMechanic;
import com.maniaccity.registry.ModItems;
import com.maniaccity.util.ItemHelper;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Cleaver or axe + corpse: cut the body into six parts that fit in a bag. The corpse itself is gone. */
public class DismemberMethod extends BaseDisposal {
    public DismemberMethod() {
        super("dismember");
    }

    @Override
    public boolean tryDispose(DisposalContext ctx) {
        CorpseEntity corpse = ctx.entity() == null ? null : Bodies.corpse(ctx.entity());
        ItemStack tool = ctx.stack();
        if (corpse == null || !Bodies.isCleaver(tool)) return false;

        CityData data = CityData.get(ctx.level().getServer());
        data.destroy(corpse.getEvidenceId());

        Item[] parts = {ModItems.PART_HEAD.get(), ModItems.PART_TORSO.get(), ModItems.PART_ARM.get(),
            ModItems.PART_ARM.get(), ModItems.PART_LEG.get(), ModItems.PART_LEG.get()};
        for (Item part : parts) {
            ItemHelper.give(ctx.player(), Bodies.makeItem(ctx.player(), corpse, part, false));
        }

        BloodMechanic.spill(ctx.level(), corpse.blockPosition(), corpse.getVictimId(), ctx.player().getUUID(), 3);
        BloodMechanic.markBloody(ctx.player(), 3600L);
        Bodies.damage(ctx.player(), tool, 4);
        ctx.level().playSound(null, corpse.blockPosition(), SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1.0F, 0.5F);
        corpse.discard();
        say(ctx.player(), "Тело разделано. Уберите кровь и спрячьте части.");
        return true;
    }
}
