package com.maniaccity.disposal;

import com.maniaccity.api.BaseDisposal;
import com.maniaccity.api.DisposalContext;
import com.maniaccity.data.CityData;
import com.maniaccity.data.Evidence;
import com.maniaccity.entity.CitizenEntity;
import com.maniaccity.item.EvidenceItem;
import com.maniaccity.api.EvidenceType;
import com.maniaccity.library.EvidenceTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * Click a citizen while holding a body part or organ: it is planted in their home and now points at them.
 * Police only find it through dogs, so a frame needs patience (and a nose).
 */
public class FrameMethod extends BaseDisposal {
    public FrameMethod() {
        super("frame");
    }

    @Override
    public boolean tryDispose(DisposalContext ctx) {
        if (!(ctx.entity() instanceof CitizenEntity target)) return false;
        ItemStack held = ctx.stack();
        if (!Bodies.isEvidenceItem(held)) return false;

        CityData data = CityData.get(ctx.level().getServer());
        Evidence e = data.evidence.get(EvidenceItem.getEvidenceId(held));
        if (e == null || e.destroyed) return false;

        BlockPos home = target.getHome() != null ? target.getHome() : target.blockPosition();
        e.culprit = target.getUUID();
        e.planted = true;
        e.exposed = false;
        e.packaging = 1f;
        e.setPos(Vec3.atCenterOf(home));
        EvidenceType t = EvidenceTypes.REGISTRY.get(e.type);
        e.weightOverride = t == null ? 25f : t.suspicionWeight() * 1.5f;
        held.shrink(1);
        data.setDirty();

        say(ctx.player(), "Улика подброшена: " + target.getBaseName() + ".");
        return true;
    }
}
