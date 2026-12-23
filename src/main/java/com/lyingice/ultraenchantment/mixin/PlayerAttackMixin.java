package com.lyingice.ultraenchantment.mixin;

import com.lyingice.ultraenchantment.event.UECombatEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 记录 Player.attack 的主目标，供横扫上下文计算目标数。 */
@Mixin(Player.class)
public abstract class PlayerAttackMixin {

    @Inject(method = "attack", at = @At("HEAD"))
    private void ue$beforeAttack(Entity target, CallbackInfo ci) {
        UECombatEvents.CURRENT_ATTACK_TARGET.set(target);
    }

    @Inject(method = "attack", at = @At("RETURN"))
    private void ue$afterAttack(Entity target, CallbackInfo ci) {
        UECombatEvents.CURRENT_ATTACK_TARGET.remove();
    }
}
