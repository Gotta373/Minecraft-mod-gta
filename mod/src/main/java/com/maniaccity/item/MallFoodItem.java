package com.maniaccity.item;

import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;

/** Food and drinks from the mall: pizza, burgers, shawarma, cola, coffee and sweets. */
public class MallFoodItem extends Item {
    private final boolean drink;

    public MallFoodItem(Properties props, int nutrition, float saturation, boolean drink, boolean fast, int speedSeconds) {
        super(props.food(food(nutrition, saturation, drink, fast, speedSeconds)));
        this.drink = drink;
    }

    private static FoodProperties food(int nutrition, float saturation, boolean drink, boolean fast, int speedSeconds) {
        FoodProperties.Builder b = new FoodProperties.Builder().nutrition(nutrition).saturationMod(saturation);
        if (drink) b.alwaysEat();
        if (fast) b.fast();
        if (speedSeconds > 0) b.effect(() -> new MobEffectInstance(MobEffects.MOVEMENT_SPEED, speedSeconds * 20, 0), 1.0F);
        return b.build();
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return drink ? UseAnim.DRINK : UseAnim.EAT;
    }
}
