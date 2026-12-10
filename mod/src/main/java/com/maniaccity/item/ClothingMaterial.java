package com.maniaccity.item;

import com.maniaccity.ManiacCity;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.crafting.Ingredient;

/** Street clothes: no protection, just looks. Each garment has its own texture "textures/models/armor/<name>_layer_N.png". */
public record ClothingMaterial(String name) implements ArmorMaterial {
    @Override public int getDurabilityForType(ArmorItem.Type type) { return 200; }
    @Override public int getDefenseForType(ArmorItem.Type type) { return 0; }
    @Override public int getEnchantmentValue() { return 5; }
    @Override public SoundEvent getEquipSound() { return SoundEvents.ARMOR_EQUIP_LEATHER; }
    @Override public Ingredient getRepairIngredient() { return Ingredient.of(net.minecraft.world.item.Items.STRING); }
    @Override public String getName() { return ManiacCity.MODID + ":" + name; }
    @Override public float getToughness() { return 0.0F; }
    @Override public float getKnockbackResistance() { return 0.0F; }
}
