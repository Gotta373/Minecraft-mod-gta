package com.maniaccity.item;

import net.minecraft.ChatFormatting;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.DyeableLeatherItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

import javax.annotation.Nullable;
import java.util.List;
import java.util.function.Consumer;

/**
 * A garment. The texture is a light base that is tinted with the dye colour plus an untinted overlay with seams, pockets and
 * zips, so every garment can be dyed in the crafting grid (any dye) and is sold in several colours. Worn on a tight model
 * (see ClothingModels), not on the fat armour model. The balaclava hides your face: witnesses remember you less.
 */
public class ClothingItem extends ArmorItem implements DyeableLeatherItem {
    private final String garmentName;
    private final boolean masks;
    private final int defaultColor;

    public ClothingItem(String name, ArmorItem.Type type, boolean masks, int defaultColor, Properties props) {
        super(new ClothingMaterial(name), type, props.stacksTo(1));
        this.garmentName = name;
        this.masks = masks;
        this.defaultColor = defaultColor;
    }

    public boolean masks() { return masks; }

    @Override
    public int getColor(ItemStack stack) {
        net.minecraft.nbt.CompoundTag tag = stack.getTagElement("display");
        return tag != null && tag.contains("color", 99) ? tag.getInt("color") : defaultColor;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tips, TooltipFlag flag) {
        if (masks) tips.add(Component.translatable("tooltip.maniaccity.mask").withStyle(ChatFormatting.DARK_GRAY));
        tips.add(Component.translatable("tooltip.maniaccity.dyeable").withStyle(ChatFormatting.DARK_GRAY));
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(new IClientItemExtensions() {
            @Override
            public HumanoidModel<?> getHumanoidArmorModel(LivingEntity entity, ItemStack stack, EquipmentSlot slot,
                                                          HumanoidModel<?> original) {
                return com.maniaccity.client.ClothingModels.model(slot, garmentName);
            }
        });
    }
}
