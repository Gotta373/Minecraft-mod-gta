package com.maniaccity.disposal;

import com.maniaccity.data.CityData;
import com.maniaccity.data.Evidence;
import com.maniaccity.entity.CorpseEntity;
import com.maniaccity.item.EvidenceItem;
import com.maniaccity.library.EvidenceTypes;
import com.maniaccity.util.Evidences;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.phys.Vec3;

import com.maniaccity.registry.ModItems;

import javax.annotation.Nullable;
import java.util.UUID;

/** Small helpers shared by the disposal methods. */
final class Bodies {
    private Bodies() {}

    static boolean isCleaver(ItemStack s) {
        return s.is(ModItems.CLEAVER.get()) || s.getItem() instanceof AxeItem;
    }

    static boolean isShovel(ItemStack s) {
        return s.getItem() instanceof ShovelItem;
    }

    static boolean isEvidenceItem(ItemStack s) {
        return s.getItem() instanceof EvidenceItem;
    }

    @Nullable
    static CorpseEntity corpse(net.minecraft.world.entity.Entity e) {
        return e instanceof CorpseEntity c ? c : null;
    }

    /**
     * Creates a carried piece of evidence (body part or organ) and returns the matching item stack.
     * The player who cut it is the culprit; the victim is the corpse's owner.
     */
    static ItemStack makeItem(ServerPlayer p, CorpseEntity corpse, Item item, boolean organ) {
        Evidence e = Evidences.create(p.serverLevel(), organ ? EvidenceTypes.ORGAN : EvidenceTypes.BODY_PART,
            p.position(), corpse.getVictimId(), p.getUUID());
        e.exposed = false;
        e.label = corpse.getVictimName();
        ItemStack stack = new ItemStack(item);
        EvidenceItem.setEvidence(stack, e.id, corpse.getVictimName());
        return stack;
    }

    static void destroyEvidenceOf(CityData data, ItemStack stack) {
        data.destroy(EvidenceItem.getEvidenceId(stack));
    }

    /** Evidence changes type in place (a buried body becomes a hidden grave, for example). */
    static void convert(CityData data, @Nullable UUID evidenceId, net.minecraft.resources.ResourceLocation type,
                        Vec3 pos, boolean exposed, float packaging) {
        if (evidenceId == null) return;
        Evidence e = data.evidence.get(evidenceId);
        if (e == null || e.destroyed) return;
        e.type = type;
        e.setPos(pos);
        e.exposed = exposed;
        e.packaging = packaging;
        data.setDirty();
    }

    static void damage(ServerPlayer p, ItemStack tool, int amount) {
        tool.hurtAndBreak(amount, p, x -> x.broadcastBreakEvent(net.minecraft.world.InteractionHand.MAIN_HAND));
    }
}
