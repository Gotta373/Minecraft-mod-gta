package com.maniaccity.mechanic;

import com.maniaccity.Tuning;
import com.maniaccity.api.BaseMechanic;
import com.maniaccity.api.EvidenceType;
import com.maniaccity.data.CityData;
import com.maniaccity.data.Evidence;
import com.maniaccity.entity.CitizenEntity;
import com.maniaccity.item.ButcherBagItem;
import com.maniaccity.item.EvidenceItem;
import com.maniaccity.library.EvidenceTypes;
import com.maniaccity.util.Levels;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.item.ItemTossEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.UUID;

/**
 * Smell model + bookkeeping for evidence that travels with items.
 * Items in a player's inventory follow the player (hidden, muffled by bags); tossed items stay where they land.
 */
public class SmellMechanic extends BaseMechanic {
    public SmellMechanic() {
        super("smell");
    }

    /** Effective smell strength, which is also the radius in blocks dogs can pick it up from. */
    public static float smellOf(CityData data, Evidence e, ServerLevel level, long now) {
        EvidenceType t = EvidenceTypes.REGISTRY.get(e.type);
        if (t == null || e.destroyed) return 0f;
        float ageDays = (now - e.created) / 24000f;
        float decay = (float) Math.pow(0.5D, ageDays / Math.max(0.01f, t.halfLifeDays()));
        float s = t.baseSmell() * decay * e.packaging;
        if (e.exposed && level.isRainingAt(BlockPos.containing(e.pos()))) s *= 0.6f;
        s *= 1f - data.smellMaskAt(e.dim, e.pos());
        return s;
    }

    @Override
    public void onServerTick(MinecraftServer server, long now) {
        if (now % 20 != 0) return;
        CityData data = CityData.get(server);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            float[] strongest = {0f};
            String dim = Levels.dimOf(p.level());
            for (ItemStack s : p.getInventory().items) touch(data, s, p.position(), dim, 1f, p.serverLevel(), now, strongest);
            for (ItemStack s : p.getInventory().offhand) touch(data, s, p.position(), dim, 1f, p.serverLevel(), now, strongest);
            if (now % 60 == 0 && strongest[0] >= 10f) react(data, p, strongest[0], now);
        }
        data.setDirty();
    }

    private static void touch(CityData data, ItemStack s, Vec3 pos, String dim, float outerPack,
                              ServerLevel level, long now, float[] strongest) {
        if (s.isEmpty()) return;
        if (s.getItem() instanceof EvidenceItem) {
            UUID id = EvidenceItem.getEvidenceId(s);
            Evidence e = id == null ? null : data.evidence.get(id);
            if (e == null || e.destroyed) return;
            e.setPos(pos);
            e.dim = dim;
            e.exposed = false;
            e.packaging = outerPack;
            strongest[0] = Math.max(strongest[0], smellOf(data, e, level, now));
        } else if (s.getItem() instanceof ButcherBagItem bag) {
            for (ItemStack inner : ButcherBagItem.contents(s)) {
                touch(data, inner, pos, dim, bag.packaging(), level, now, strongest);
            }
        }
    }

    /** Citizens close to someone who stinks of death get wary. */
    private static void react(CityData data, ServerPlayer p, float smell, long now) {
        double radius = Math.min(16.0D, smell * 0.5D);
        ServerLevel level = p.serverLevel();
        for (CitizenEntity c : level.getEntitiesOfClass(CitizenEntity.class, p.getBoundingBox().inflate(radius), x -> x.isAlive())) {
            c.addTrust(p.getUUID(), -1.0f);
            if (c.getRandom().nextFloat() < 0.15f) {
                InvestigationMechanic.schedule(level, c, null, p.getUUID(), 3f);
            }
        }
    }

    @SubscribeEvent
    public void onToss(ItemTossEvent event) {
        ItemEntity ie = event.getEntity();
        if (ie.level().isClientSide) return;
        ItemStack stack = ie.getItem();
        CityData data = CityData.get(ie.getServer());
        applyDropped(data, stack, ie.position(), Levels.dimOf(ie.level()), true, 1f);
    }

    private static void applyDropped(CityData data, ItemStack s, Vec3 pos, String dim, boolean exposed, float pack) {
        if (s.getItem() instanceof EvidenceItem) {
            UUID id = EvidenceItem.getEvidenceId(s);
            Evidence e = id == null ? null : data.evidence.get(id);
            if (e != null && !e.destroyed) {
                e.setPos(pos);
                e.dim = dim;
                e.exposed = exposed;
                e.packaging = pack;
                data.setDirty();
            }
        } else if (s.getItem() instanceof ButcherBagItem bag) {
            for (ItemStack inner : ButcherBagItem.contents(s)) {
                applyDropped(data, inner, pos, dim, false, bag.packaging());
            }
        }
    }
}
