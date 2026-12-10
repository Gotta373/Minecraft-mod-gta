package com.maniaccity.registry;

import com.maniaccity.ManiacCity;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModEffects {
    public static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(ForgeRegistries.MOB_EFFECTS, ManiacCity.MODID);
    public static final RegistryObject<MobEffect> INTOXICATION = EFFECTS.register("intoxication", Intoxication::new);

    private ModEffects() {}

    private static final class Intoxication extends MobEffect {
        private Intoxication() {
            super(MobEffectCategory.HARMFUL, 0xA78845);
            addAttributeModifier(Attributes.MOVEMENT_SPEED, "78fad6a8-f3c0-44c7-b427-90dc42d12b74", -0.045, AttributeModifier.Operation.MULTIPLY_TOTAL);
            addAttributeModifier(Attributes.ATTACK_SPEED, "b61b48be-d50a-49ec-bc0b-28668959cd2a", -0.07, AttributeModifier.Operation.MULTIPLY_TOTAL);
        }
    }
}
