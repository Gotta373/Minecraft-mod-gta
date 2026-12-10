package com.maniaccity.item;

import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.crafting.Ingredient;

/**
 * Police baton. Melee damage 8, the same as a netherite sword: 1 (hand) + 4 (tier bonus) + 3 (sword modifier).
 * Attack speed 1.6 like a sword. A hit stuns the target for a moment (Slowness II, 1.5 s).
 */
public class PoliceBatonItem extends SwordItem {
    /** Fixed melee damage of the baton, used by police NPCs as well. */
    public static final float DAMAGE = 8.0F;

    public static final Tier TIER = new Tier() {
        @Override public int getUses() { return 900; }
        @Override public float getSpeed() { return 1.5F; }
        @Override public float getAttackDamageBonus() { return 4.0F; }
        @Override public int getLevel() { return 0; }
        @Override public int getEnchantmentValue() { return 10; }
        @Override public Ingredient getRepairIngredient() { return Ingredient.of(Items.IRON_INGOT); }
    };

    public PoliceBatonItem(Properties props) {
        super(TIER, 3, -2.4F, props);
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 1, false, true));
        return super.hurtEnemy(stack, target, attacker);
    }

    public static boolean isBaton(ItemStack stack) {
        return stack.getItem() instanceof PoliceBatonItem;
    }
}
