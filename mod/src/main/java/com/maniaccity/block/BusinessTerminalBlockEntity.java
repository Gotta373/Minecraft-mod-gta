package com.maniaccity.block;

import com.maniaccity.ManiacCity;
import com.maniaccity.Tuning;
import com.maniaccity.api.BusinessType;
import com.maniaccity.data.CityData;
import com.maniaccity.item.BusinessLicenseItem;
import com.maniaccity.item.EvidenceItem;
import com.maniaccity.library.Businesses;
import com.maniaccity.registry.ModBlockEntities;
import com.maniaccity.util.ItemHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class BusinessTerminalBlockEntity extends BlockEntity {
    @Nullable private ResourceLocation business;
    @Nullable private UUID owner;
    private int stored;
    private int selected;

    public BusinessTerminalBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.BUSINESS_TERMINAL.get(), pos, state);
    }

    @Nullable
    public BusinessType type() {
        return business == null ? null : Businesses.REGISTRY.get(business);
    }

    @Nullable public UUID owner() { return owner; }

    @Override
    public void onLoad() {
        super.onLoad();
        register();
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
    }

    private void register() {
        BusinessType t = type();
        if (t != null && owner != null && level instanceof ServerLevel sl) {
            CityData.get(sl.getServer()).registerBusiness(sl.dimension().location().toString(), worldPosition, t, owner);
        }
    }

    public boolean takesCustomers() {
        BusinessType t=type();
        return owner!=null && t!=null && t.incomeEmeralds()>0 && stored<256;
    }

    public void completeSale() {
        if (!takesCustomers()) return;
        stored=Math.min(256,stored+type().incomeEmeralds());
        setChanged();
    }

    public void handleUse(ServerPlayer player) {
        if (level == null) return;
        BusinessType t = type();
        if (t == null) {
            open(player);
            return;
        }
        if (owner != null && !owner.equals(player.getUUID())) {
            msg(player, "msg.maniaccity.not_your_business");
            return;
        }
        int paid = 0;
        if (stored > 0) {
            com.maniaccity.util.Economy.add(player, stored);
            paid += stored;
            stored = 0;
            setChanged();
        }
        int organs = 0;
        if (t.buysOrgans()) {
            Inventory inv = player.getInventory();
            CityData data = CityData.get(player.server);
            for (int i = 0; i < inv.getContainerSize(); i++) {
                ItemStack s = inv.getItem(i);
                if (s.getItem() instanceof EvidenceItem ei && ei.isOrgan()) {
                    data.destroy(EvidenceItem.getEvidenceId(s));
                    inv.setItem(i, ItemStack.EMPTY);
                    organs++;
                }
            }
            if (organs > 0) {
                com.maniaccity.util.Economy.add(player, (long) organs * Tuning.ORGAN_PRICE);
                paid += organs * Tuning.ORGAN_PRICE;
            }
        }
        player.displayClientMessage(Component.translatable("msg.maniaccity.business_status",
            Component.translatable(t.translationKey()), paid, organs), true);
    }

    /** Sneak + click cycles the business type; a plain click pays emeralds (or a license) and opens it. */
    private void open(ServerPlayer player) {
        ItemStack held = player.getMainHandItem();
        BusinessType licensed = held.getItem() instanceof BusinessLicenseItem ? BusinessLicenseItem.typeOf(held) : null;
        List<BusinessType> all = new ArrayList<>(Businesses.REGISTRY.all());
        if (all.isEmpty()) return;

        if (licensed == null && player.isShiftKeyDown()) {
            selected = (selected + 1) % all.size();
            BusinessType s = all.get(selected);
            player.displayClientMessage(Component.translatable("msg.maniaccity.business_selected",
                Component.translatable(s.translationKey()), s.setupCost()), true);
            return;
        }

        BusinessType t = licensed != null ? licensed : all.get(selected % all.size());
        if (licensed != null) {
            held.shrink(1);
        } else {
            if (!com.maniaccity.util.Economy.take(player, t.setupCost())) return;
        }
        business = t.id();
        owner = player.getUUID();
        setChanged();
        register();
        player.displayClientMessage(Component.translatable("msg.maniaccity.business_opened",
            Component.translatable(t.translationKey())), true);
    }

    private static void msg(ServerPlayer p, String key) {
        p.displayClientMessage(Component.translatable(key), true);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (business != null) tag.putString("Business", business.toString());
        if (owner != null) tag.putUUID("Owner", owner);
        tag.putInt("Stored", stored);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        business = tag.contains("Business") ? ResourceLocation.tryParse(tag.getString("Business")) : null;
        owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
        stored = tag.getInt("Stored");
    }
}
