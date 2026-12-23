package com.lyingice.ultraenchantment.mixin;

import com.lyingice.ultraenchantment.event.UECombatEvents;
import com.lyingice.ultraenchantment.logic.StageEffectRuntime;
import com.lyingice.ultraenchantment.registry.UEComponents;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 结算层：屏蔽已进阶附魔的原版效果，并把阶段条目的 effects 注入到 1.20.1 的查询点。
 */
@Mixin(EnchantmentHelper.class)
public abstract class EnchantmentHelperMixin {

    /** 效果遍历时跳过已经进阶（由阶段系统接管）的附魔。 */
    @Redirect(method = "runIterationOnItem", remap = false,
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/item/ItemStack;getAllEnchantments()Ljava/util/Map;"))
    private static Map<Enchantment, Integer> ue$filterIteration(ItemStack stack) {
        return StageEffectRuntime.filteredEnchantments(stack);
    }

    /** 单附魔等级查询：进阶谱系一律返回 0（无限保留 1 供原版弓逻辑识别，再由 BowItemMixin 扩展）。 */
    @Inject(method = "getTagEnchantmentLevel", at = @At("HEAD"), cancellable = true, remap = false)
    private static void ue$blockVanillaLevel(Enchantment enchantment, ItemStack stack,
                                             CallbackInfoReturnable<Integer> cir) {
        if (stack.isEmpty() || enchantment == null) {
            return;
        }
        var data = UEComponents.ascensionOf(stack);
        if (data.isEmpty()) {
            return;
        }
        ResourceLocation id = BuiltInRegistries.ENCHANTMENT.getKey(enchantment);
        if (id == null || !data.stages().containsKey(id)) {
            return;
        }
        if (id.getNamespace().equals("minecraft") && id.getPath().equals("infinity")) {
            cir.setReturnValue(1);
        } else {
            cir.setReturnValue(0);
        }
    }

    @Inject(method = "getDamageBonus", at = @At("RETURN"), cancellable = true)
    private static void ue$addDamageBonus(ItemStack stack, MobType mobType,
                                          CallbackInfoReturnable<Float> cir) {
        float extra = StageEffectRuntime.damageBonus(stack, mobType);
        if (extra != 0.0f) {
            cir.setReturnValue(cir.getReturnValueF() + extra);
        }
    }

    @Inject(method = "getDamageProtection", at = @At("RETURN"), cancellable = true)
    private static void ue$addDamageProtection(Iterable<ItemStack> armor, DamageSource source,
                                               CallbackInfoReturnable<Integer> cir) {
        float extra = StageEffectRuntime.damageProtection(armor, source);
        if (extra != 0.0f) {
            cir.setReturnValue(cir.getReturnValue() + Math.round(extra));
        }
    }

    @Inject(method = "getKnockbackBonus", at = @At("RETURN"), cancellable = true)
    private static void ue$addKnockback(LivingEntity entity, CallbackInfoReturnable<Integer> cir) {
        float extra = StageEffectRuntime.knockback(entity.getMainHandItem(), entity, null, null, entity, 0.0f);
        if (extra != 0.0f) {
            cir.setReturnValue(cir.getReturnValue() + Math.round(extra));
        }
    }

    @Inject(method = "getFireAspect", at = @At("RETURN"), cancellable = true)
    private static void ue$blockFireAspect(LivingEntity entity, CallbackInfoReturnable<Integer> cir) {
        // 已进阶的火焰附加由 post_attack 阶段效果接管；原版查询返回 0。
        // （getEnchantmentLevel 已被 getTagEnchantmentLevel 屏蔽，这里只是双保险。）
        if (UEComponents.ascensionOf(entity.getMainHandItem()).stages()
                .containsKey(ResourceLocation.withDefaultNamespace("fire_aspect"))) {
            cir.setReturnValue(0);
        }
    }

    @Inject(method = "getSweepingDamageRatio", at = @At("RETURN"), cancellable = true)
    private static void ue$sweepingRatio(LivingEntity entity, CallbackInfoReturnable<Float> cir) {
        if (entity instanceof Player player) {
            UECombatEvents.captureSweepContext(player);
        }
        float value = StageEffectRuntime.sweepingRatio(entity.getMainHandItem(), cir.getReturnValueF());
        if (value != cir.getReturnValueF()) {
            cir.setReturnValue(value);
        }
    }

    @Inject(method = "getFishingLuckBonus", at = @At("RETURN"), cancellable = true)
    private static void ue$fishingLuck(ItemStack stack, CallbackInfoReturnable<Integer> cir) {
        int value = StageEffectRuntime.fishingLuck(stack, cir.getReturnValue());
        if (value != cir.getReturnValue()) {
            cir.setReturnValue(value);
        }
    }

    @Inject(method = "getFishingSpeedBonus", at = @At("RETURN"), cancellable = true)
    private static void ue$fishingSpeed(ItemStack stack, CallbackInfoReturnable<Integer> cir) {
        // 1.20.1 以「饵钓等级」表示咬钩加速：每级 = 100 tick = 5 秒。
        int seconds = StageEffectRuntime.fishingTimeReduction(stack, cir.getReturnValue() * 5);
        int lureLevel = Math.round(seconds / 5.0f);
        if (lureLevel != cir.getReturnValue()) {
            cir.setReturnValue(lureLevel);
        }
    }
}
