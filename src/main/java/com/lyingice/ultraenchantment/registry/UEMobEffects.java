package com.lyingice.ultraenchantment.registry;

import com.lyingice.ultraenchantment.Ultraenchantment;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class UEMobEffects {
    private UEMobEffects() {}

    public static final DeferredRegister<MobEffect> MOB_EFFECTS =
            DeferredRegister.create(ForgeRegistries.MOB_EFFECTS, Ultraenchantment.MODID);

    public static final RegistryObject<MobEffect> FIRE_VULNERABILITY =
            MOB_EFFECTS.register("fire_vulnerability",
                    () -> new Marker(MobEffectCategory.HARMFUL, 0xFF8C1A));

    public static final RegistryObject<MobEffect> BURN_AGONY =
            MOB_EFFECTS.register("burn_agony",
                    () -> new Marker(MobEffectCategory.HARMFUL, 0x8B0000));

    private static final class Marker extends MobEffect {
        private Marker(MobEffectCategory category, int color) {
            super(category, color);
        }
    }
}
