package com.lyingice.ultraenchantment.mixin;

import com.lyingice.ultraenchantment.logic.StageEffectRuntime;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArrowItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** 弓：进阶无限对所有箭种都不消耗。 */
@Mixin(BowItem.class)
public abstract class BowItemMixin {

    @Redirect(method = "releaseUsing", remap = false,
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/item/ArrowItem;isInfinite(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/player/Player;)Z"))
    private boolean ue$infiniteAmmo(ArrowItem item, ItemStack arrow, ItemStack bow, Player player) {
        return item.isInfinite(arrow, bow, player) || StageEffectRuntime.hasInfiniteAmmo(bow);
    }
}
