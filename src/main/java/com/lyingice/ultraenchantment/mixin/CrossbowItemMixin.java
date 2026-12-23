package com.lyingice.ultraenchantment.mixin;

import com.lyingice.ultraenchantment.logic.StageEffectRuntime;
import java.util.List;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 弩：多重射击数量 / 散射角 / 穿透的阶段效果。 */
@Mixin(CrossbowItem.class)
public abstract class CrossbowItemMixin {

    @Shadow
    private static boolean loadProjectile(LivingEntity shooter, ItemStack crossbow, ItemStack projectile,
                                          boolean simulate, boolean creative) {
        return false;
    }

    @Shadow
    private static List<ItemStack> getChargedProjectiles(ItemStack crossbow) {
        return List.of();
    }

    @Shadow
    private static float[] getShotPitches(RandomSource random) {
        return new float[0];
    }

    @Shadow
    private static void shootProjectile(Level level, LivingEntity shooter, InteractionHand hand,
                                        ItemStack crossbow, ItemStack projectile, float pitch, boolean creative,
                                        float velocity, float inaccuracy, float angle) {
    }

    @Shadow
    private static void onCrossbowShot(Level level, LivingEntity shooter, ItemStack crossbow) {
    }

    private static boolean hasStageShot(ItemStack crossbow) {
        return StageEffectRuntime.stagesOf(crossbow).stream().anyMatch(s ->
                !s.stage().effects().projectileCount().isEmpty()
                        || !s.stage().effects().projectileSpread().isEmpty());
    }

    @Inject(method = "tryLoadProjectiles", at = @At("HEAD"), cancellable = true)
    private static void ue$loadProjectiles(LivingEntity shooter, ItemStack crossbow,
                                           CallbackInfoReturnable<Boolean> cir) {
        if (!hasStageShot(crossbow)) {
            return;
        }
        int count = Math.max(1, StageEffectRuntime.projectileCount(crossbow, shooter, 1));
        boolean creative = shooter instanceof Player p && p.getAbilities().instabuild;
        ItemStack ammo = shooter.getProjectile(crossbow);
        ItemStack copy = ammo.copy();
        for (int k = 0; k < count; k++) {
            if (k > 0) {
                ammo = copy.copy();
            }
            if (ammo.isEmpty() && creative) {
                ammo = new ItemStack(Items.ARROW);
                copy = ammo.copy();
            }
            if (!loadProjectile(shooter, crossbow, ammo, k > 0, creative)) {
                cir.setReturnValue(false);
                return;
            }
        }
        cir.setReturnValue(true);
    }

    @Inject(method = "performShooting", at = @At("HEAD"), cancellable = true)
    private static void ue$performShooting(Level level, LivingEntity shooter, InteractionHand hand,
                                           ItemStack crossbow, float velocity, float inaccuracy, CallbackInfo ci) {
        if (!hasStageShot(crossbow)) {
            return;
        }
        ci.cancel();
        if (shooter instanceof Player && net.minecraftforge.event.ForgeEventFactory.onArrowLoose(
                crossbow, level, (Player) shooter, 1, true) < 0) {
            return;
        }
        List<ItemStack> list = getChargedProjectiles(crossbow);
        if (list.isEmpty()) {
            onCrossbowShot(level, shooter, crossbow);
            return;
        }
        float[] pitches = getShotPitches(shooter.getRandom());
        int n = list.size();
        float spread = StageEffectRuntime.projectileSpread(crossbow, shooter, 0.0f);
        float step = n <= 1 ? 0.0f : 2.0f * spread / (n - 1);
        float start = (n - 1) % 2 == 0 ? 0.0f : step / 2.0f;
        float sign = 1.0f;
        boolean creative = shooter instanceof Player p && p.getAbilities().instabuild;
        for (int i = 0; i < n; i++) {
            ItemStack ammo = list.get(i);
            if (ammo.isEmpty()) {
                continue;
            }
            float angle = start + sign * ((i + 1) / 2) * step;
            sign = -sign;
            shootProjectile(level, shooter, hand, crossbow, ammo, pitches[i % pitches.length],
                    creative, velocity, inaccuracy, angle);
        }
        onCrossbowShot(level, shooter, crossbow);
    }

    @Redirect(method = "getArrow",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;getItemEnchantmentLevel(Lnet/minecraft/world/item/enchantment/Enchantment;Lnet/minecraft/world/item/ItemStack;)I"))
    private static int ue$piercing(Enchantment enchantment, ItemStack stack) {
        int base = EnchantmentHelper.getItemEnchantmentLevel(enchantment, stack);
        int stage = StageEffectRuntime.projectilePiercing(stack, null, 0);
        return Math.max(base, stage);
    }
}
