package com.lyingice.ultraenchantment.mixin;

import com.lyingice.ultraenchantment.logic.StageEffectRuntime;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;

/** 经验修补：进阶后的经验修补使用阶段 repair_with_xp 倍率。 */
@Mixin(ExperienceOrb.class)
public abstract class ExperienceOrbMixin {

    @Shadow
    private int value;

    @Inject(method = "repairPlayerItems", at = @At("HEAD"), cancellable = true)
    private void ue$repair(Player player, int xp, CallbackInfoReturnable<Integer> cir) {
        boolean hasAscended = false;
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ItemStack stack = player.getItemBySlot(slot);
            if (!stack.isEmpty() && stack.isDamaged() && StageEffectRuntime.hasAscendedRepair(stack)) {
                hasAscended = true;
                break;
            }
        }
        if (!hasAscended) {
            return;
        }
        cir.setReturnValue(this.ue$repairLoop(player, xp));
    }

    private int ue$repairLoop(Player player, int xpLeft) {
        int remainingXp = xpLeft;
        while (remainingXp > 0) {
            List<ItemStack> candidates = new ArrayList<>();
            for (EquipmentSlot slot : EquipmentSlot.values()) {
                ItemStack stack = player.getItemBySlot(slot);
                if (stack.isEmpty() || !stack.isDamaged()) {
                    continue;
                }
                boolean ok = StageEffectRuntime.hasAscendedRepair(stack)
                        || EnchantmentHelper.getItemEnchantmentLevel(Enchantments.MENDING, stack) > 0;
                if (ok) {
                    candidates.add(stack);
                }
            }
            if (candidates.isEmpty()) {
                return remainingXp;
            }
            ItemStack stack = candidates.get(player.getRandom().nextInt(candidates.size()));
            float ratio = StageEffectRuntime.repairRatio(stack, stack.getXpRepairRatio());
            int potential = (int) (remainingXp * ratio);
            if (potential <= 0) {
                return remainingXp;
            }
            int repaired = Math.min(potential, stack.getDamageValue());
            stack.setDamageValue(stack.getDamageValue() - repaired);
            if (repaired <= 0) {
                return remainingXp;
            }
            int used = (int) ((long) repaired * remainingXp / potential);
            int left = remainingXp - used;
            if (left >= remainingXp) {
                return 0;
            }
            remainingXp = left;
        }
        return 0;
    }
}
