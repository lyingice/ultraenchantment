package com.lyingice.ultraenchantment.mixin;

import com.lyingice.ultraenchantment.event.UEPickupEvents;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 自动拾取：允许拥有 auto_pickup 的原主人跳过 pickupDelay 立刻回收自己的掉落物。 */
@Mixin(ItemEntity.class)
public abstract class ItemEntityMixin {

    @Inject(method = "playerTouch", at = @At("HEAD"))
    private void ue$autoPickup(Player player, CallbackInfo ci) {
        UEPickupEvents.onPickupAttempt((ItemEntity) (Object) this, player);
    }
}
