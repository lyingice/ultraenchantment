package com.lyingice.ultraenchantment.mixin;

import com.lyingice.ultraenchantment.event.UEShieldEvents;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 盾牌破防钩子。 */
@Mixin(Player.class)
public abstract class PlayerDisableShieldMixin {

    @Inject(method = "disableShield", at = @At("HEAD"))
    private void ue$onShieldDisabled(boolean becauseOfAxe, CallbackInfo ci) {
        UEShieldEvents.onShieldDisabled((Player) (Object) this);
    }
}
