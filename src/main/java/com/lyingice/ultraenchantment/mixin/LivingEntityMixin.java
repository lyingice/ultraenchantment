package com.lyingice.ultraenchantment.mixin;

import com.lyingice.ultraenchantment.logic.StageEffectRuntime;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 1.20.1 伤害管线中的阶段效果落点（护甲有效性 / 完全免疫 / 水下呼吸）。 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {

    @Inject(method = "getDamageAfterArmorAbsorb", at = @At("RETURN"), cancellable = true)
    private void ue$armorEffectiveness(DamageSource source, float amount, CallbackInfoReturnable<Float> cir) {
        if (source.is(DamageTypeTags.BYPASSES_ARMOR) || amount <= 0.0f) {
            return;
        }
        LivingEntity self = (LivingEntity) (Object) this;
        float result = cir.getReturnValueF();
        float oldRatio = 1.0f - result / amount;
        ItemStack weapon = ItemStack.EMPTY;
        if (source.getDirectEntity() instanceof LivingEntity living) {
            weapon = living.getMainHandItem();
        } else if (source.getEntity() instanceof LivingEntity living) {
            weapon = living.getMainHandItem();
        }
        if (weapon.isEmpty()) {
            return;
        }
        float newRatio = Mth.clamp(
                StageEffectRuntime.armorEffectiveness(weapon, self, source, oldRatio), 0.0f, 1.0f);
        if (newRatio != oldRatio) {
            cir.setReturnValue(amount * (1.0f - newRatio));
        }
    }

    @Inject(method = "decreaseAirSupply", at = @At("HEAD"), cancellable = true)
    private void ue$oxygenBonus(int airSupply, CallbackInfoReturnable<Integer> cir) {
        LivingEntity self = (LivingEntity) (Object) this;
        double bonus = StageEffectRuntime.oxygenBonus(self);
        if (bonus > 0.0) {
            boolean keep = self.getRandom().nextDouble() >= 1.0 / (bonus + 1.0);
            cir.setReturnValue(keep ? airSupply : airSupply - 1);
        }
    }
}
