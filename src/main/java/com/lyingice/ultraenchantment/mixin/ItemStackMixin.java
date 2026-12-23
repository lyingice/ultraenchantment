package com.lyingice.ultraenchantment.mixin;

import com.lyingice.ultraenchantment.logic.StageEffectRuntime;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 耐久消耗：将阶段 item_damage 的 remove_binomial 语义接到 1.20.1 的 ItemStack.hurt。 */
@Mixin(ItemStack.class)
public abstract class ItemStackMixin {

    @Inject(method = "hurt", at = @At("HEAD"), cancellable = true)
    private void ue$itemDamage(int amount, RandomSource random, ServerPlayer player,
                               CallbackInfoReturnable<Boolean> cir) {
        ItemStack self = (ItemStack) (Object) this;
        if (amount <= 0 || !self.isDamageableItem() || !StageEffectRuntime.hasItemDamageStage(self)) {
            return;
        }
        int reduced = StageEffectRuntime.itemDamage(self, amount, random);
        if (reduced <= 0) {
            cir.setReturnValue(false);
            return;
        }
        if (player != null) {
            CriteriaTriggers.ITEM_DURABILITY_CHANGED.trigger(player, self, self.getDamageValue() + reduced);
        }
        int next = self.getDamageValue() + reduced;
        self.setDamageValue(next);
        cir.setReturnValue(next >= self.getMaxDamage());
    }
}
