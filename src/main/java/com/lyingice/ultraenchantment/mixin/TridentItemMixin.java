package com.lyingice.ultraenchantment.mixin;

import com.lyingice.ultraenchantment.logic.StageEffectRuntime;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 三叉戟：激流强度阶段效果。 */
@Mixin(TridentItem.class)
public abstract class TridentItemMixin {

    private static float ue$spinStrength(ItemStack stack, Player player) {
        if (StageEffectRuntime.hasAscendedRiptide(stack)) {
            return StageEffectRuntime.tridentSpinStrength(stack, player, 0.0f);
        }
        int level = EnchantmentHelper.getRiptide(stack);
        return level > 0 ? 3.0f * ((1.0f + (float) level) / 4.0f) : 0.0f;
    }

    @Inject(method = "releaseUsing", at = @At("HEAD"), cancellable = true)
    private void ue$releaseUsing(ItemStack stack, Level level, LivingEntity entity, int remaining,
                                 CallbackInfo ci) {
        if (!(entity instanceof Player player)) {
            return;
        }
        ci.cancel();
        int used = ((TridentItem) (Object) this).getUseDuration(stack) - remaining;
        if (used < 10) {
            return;
        }
        float strength = ue$spinStrength(stack, player);
        if (strength > 0.0f && !player.isInWaterOrRain()) {
            return;
        }
        if (!level.isClientSide) {
            stack.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(entity.getUsedItemHand()));
            if (strength <= 0.0f) {
                ThrownTrident trident = new ThrownTrident(level, player, stack);
                trident.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0F, 2.5F, 1.0F);
                if (player.getAbilities().instabuild) {
                    trident.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
                }
                level.addFreshEntity(trident);
                level.playSound(null, trident, SoundEvents.TRIDENT_THROW, SoundSource.PLAYERS, 1.0F, 1.0F);
                if (!player.getAbilities().instabuild) {
                    player.getInventory().removeItem(stack);
                }
            }
        }
        player.awardStat(Stats.ITEM_USED.get((TridentItem) (Object) this));
        if (strength > 0.0f) {
            float yaw = player.getYRot();
            float pitch = player.getXRot();
            float dx = -Mth.sin(yaw * (float) (Math.PI / 180.0)) * Mth.cos(pitch * (float) (Math.PI / 180.0));
            float dy = -Mth.sin(pitch * (float) (Math.PI / 180.0));
            float dz = Mth.cos(yaw * (float) (Math.PI / 180.0)) * Mth.cos(pitch * (float) (Math.PI / 180.0));
            float len = Mth.sqrt(dx * dx + dy * dy + dz * dz);
            float speed = strength;
            dx *= speed / len;
            dy *= speed / len;
            dz *= speed / len;
            player.push((double) dx, (double) dy, (double) dz);
            player.startAutoSpinAttack(20);
            if (player.onGround()) {
                player.move(MoverType.SELF, new Vec3(0.0, 1.1999999F, 0.0));
            }
            int old = EnchantmentHelper.getRiptide(stack);
            SoundEvent sound = !StageEffectRuntime.hasAscendedRiptide(stack) && old >= 3
                    ? SoundEvents.TRIDENT_RIPTIDE_3
                    : (old == 2 ? SoundEvents.TRIDENT_RIPTIDE_2 : SoundEvents.TRIDENT_RIPTIDE_1);
            level.playSound(null, player, sound, SoundSource.PLAYERS, 1.0F, 1.0F);
        }
    }

    @Inject(method = "use", at = @At("HEAD"), cancellable = true)
    private void ue$use(Level level, Player player, InteractionHand hand,
                        CallbackInfoReturnable<InteractionResultHolder<ItemStack>> cir) {
        ItemStack stack = player.getItemInHand(hand);
        if (!StageEffectRuntime.hasAscendedRiptide(stack)) {
            return;
        }
        if (stack.getDamageValue() >= stack.getMaxDamage() - 1) {
            cir.setReturnValue(InteractionResultHolder.fail(stack));
            return;
        }
        float strength = ue$spinStrength(stack, player);
        if (strength > 0.0F && !player.isInWaterOrRain()) {
            cir.setReturnValue(InteractionResultHolder.fail(stack));
            return;
        }
        player.startUsingItem(hand);
        cir.setReturnValue(InteractionResultHolder.consume(stack));
    }
}
