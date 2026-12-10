package com.maniaccity.item;

import com.maniaccity.data.CityData;
import com.maniaccity.entity.CitizenEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

/**
 * Ties up a citizen. A healthy, alert citizen fights it: the victim must be blinded (pepper spray), asleep,
 * hurt below half health, or trust you completely. A tied citizen cannot move. Empty hand frees them; Shift + empty hand demands ransom.
 */
public class RopeItem extends Item {
    public RopeItem(Properties props) {
        super(props.stacksTo(16));
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        if (!(target instanceof CitizenEntity c)) return InteractionResult.PASS;
        if (player.level().isClientSide) return InteractionResult.SUCCESS;
        if (!(player instanceof ServerPlayer sp)) return InteractionResult.PASS;
        if (c.isBound()) {
            sp.displayClientMessage(Component.translatable("msg.maniaccity.rope_already"), true);
            return InteractionResult.CONSUME;
        }
        if (c.getProfession().isLaw()) {
            sp.displayClientMessage(Component.translatable("msg.maniaccity.rope_law"), true);
            return InteractionResult.CONSUME;
        }
        boolean subdued = c.hasEffect(MobEffects.BLINDNESS) || c.isSleeping() || c.getHealth() < c.getMaxHealth() * 0.5F
            || c.getTrust(sp.getUUID()) >= 85f;
        if (!subdued) {
            sp.displayClientMessage(Component.translatable("msg.maniaccity.rope_struggle", c.getBaseName()), true);
            c.hurt(player.damageSources().playerAttack(player), 1.0F);
            CityData.get(sp.server).addSuspicion(sp.getUUID(), 2.0f);
            return InteractionResult.CONSUME;
        }
        c.tie(sp.getUUID());
        if (c.isSleeping()) c.stopSleeping();
        if (!sp.getAbilities().instabuild) stack.shrink(1);
        CityData.get(sp.server).addSuspicion(sp.getUUID(), 6.0f);
        sp.displayClientMessage(Component.translatable("msg.maniaccity.rope_tied", c.getBaseName()), true);
        return InteractionResult.CONSUME;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tips, TooltipFlag flag) {
        tips.add(Component.translatable("tooltip.maniaccity.rope").withStyle(ChatFormatting.GRAY));
    }
}
