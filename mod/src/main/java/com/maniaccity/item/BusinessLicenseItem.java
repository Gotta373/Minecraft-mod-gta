package com.maniaccity.item;

import com.maniaccity.api.BusinessType;
import com.maniaccity.library.Businesses;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

/** Right click a Business Terminal with one of these (and pay the setup cost) to open that business. */
public class BusinessLicenseItem extends Item {
    public BusinessLicenseItem(Properties props) {
        super(props.stacksTo(1));
    }

    public static ItemStack of(BusinessType type) {
        ItemStack s = new ItemStack(com.maniaccity.registry.ModItems.BUSINESS_LICENSE.get());
        s.getOrCreateTag().putString("Business", type.id().toString());
        return s;
    }

    @Nullable
    public static BusinessType typeOf(ItemStack stack) {
        CompoundTag t = stack.getTag();
        if (t == null) return null;
        ResourceLocation id = ResourceLocation.tryParse(t.getString("Business"));
        return id == null ? null : Businesses.REGISTRY.get(id);
    }

    @Override
    public Component getName(ItemStack stack) {
        BusinessType type = typeOf(stack);
        if (type == null) return super.getName(stack);
        return Component.translatable("item.maniaccity.business_license")
            .append(": ").append(Component.translatable(type.translationKey()));
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tips, TooltipFlag flag) {
        BusinessType type = typeOf(stack);
        if (type == null) return;
        tips.add(Component.translatable("tooltip.maniaccity.license_cost", type.setupCost()).withStyle(ChatFormatting.GREEN));
        tips.add(Component.translatable(type.legal() ? "tooltip.maniaccity.legal" : "tooltip.maniaccity.illegal")
            .withStyle(type.legal() ? ChatFormatting.GRAY : ChatFormatting.DARK_RED));
    }
}
