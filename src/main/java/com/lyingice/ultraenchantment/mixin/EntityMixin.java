package com.lyingice.ultraenchantment.mixin;

import com.lyingice.ultraenchantment.logic.StageEffectRuntime;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 伤害完全免疫（fire/blast/projectile/fall protection 的阶级效果）。 */
@Mixin(Entity.class)
public abstract class EntityMixin {

    @Inject(method = "isInvulnerableTo", at = @At("HEAD"), cancellable = true)
    private void ue$damageImmunity(DamageSource source, CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this instanceof LivingEntity living
                && StageEffectRuntime.isImmune(living, source)) {
            cir.setReturnValue(true);
        }
    }
}
