package com.lyingice.ultraenchantment.mixin;

import com.lyingice.ultraenchantment.logic.StageEffectRuntime;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.enchantment.ProtectionEnchantment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 火焰保护阶段的 burning_time 属性：缩放点燃时长。 */
@Mixin(ProtectionEnchantment.class)
public abstract class ProtectionEnchantmentMixin {

    @Inject(method = "getFireAfterDampener", at = @At("RETURN"), cancellable = true)
    private static void ue$burningTime(LivingEntity entity, int ticks, CallbackInfoReturnable<Integer> cir) {
        float factor = StageEffectRuntime.burningTimeFactor(entity);
        if (factor != 1.0f) {
            int scaled = factor <= 0.0f ? 0 : (int) Math.ceil(ticks * factor);
            cir.setReturnValue(Math.max(0, scaled));
        }
    }
}
