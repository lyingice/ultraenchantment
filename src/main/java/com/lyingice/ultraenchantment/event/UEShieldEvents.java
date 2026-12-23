package com.lyingice.ultraenchantment.event;

import com.lyingice.ultraenchantment.content.UEEffect;
import com.lyingice.ultraenchantment.logic.UEEffectExecution;
import com.lyingice.ultraenchantment.logic.UEEffectGuard;
import com.lyingice.ultraenchantment.logic.UEEffectLookup;
import java.util.List;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.event.entity.living.ShieldBlockEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** 盾牌效果：格挡成功触发 on_block，破防触发 on_shield_disabled。 */
public final class UEShieldEvents {
    private UEShieldEvents() {}

    public static final UEShieldEvents INSTANCE = new UEShieldEvents();

    @SubscribeEvent
    public void onShieldBlock(ShieldBlockEvent event) {
        if (UEEffectExecution.disabled() || event.isCanceled()) {
            return;
        }
        LivingEntity blocker = event.getEntity();
        if (!UEEffectExecution.serverSide(blocker)) {
            return;
        }
        float blocked = event.getBlockedDamage();
        if (blocked <= 0.0f) {
            return;
        }
        LivingEntity attacker = UECombatEvents.resolveAttacker(event.getDamageSource());
        for (UEEffectLookup.Resolved entry : UEEffectLookup.fromOffhand(blocker)) {
            if (entry.effect() instanceof UEEffect.OnBlock onBlock) {
                trigger(onBlock.back(), onBlock.effects(), entry.level(), blocker, attacker, blocked);
            }
        }
    }

    public static void onShieldDisabled(LivingEntity blocker) {
        if (UEEffectExecution.disabled() || blocker == null || !UEEffectExecution.serverSide(blocker)) {
            return;
        }
        LivingEntity attacker = blocker.getLastHurtByMob();
        for (UEEffectLookup.Resolved entry : UEEffectLookup.fromOffhand(blocker)) {
            if (entry.effect() instanceof UEEffect.OnShieldDisabled disabled) {
                trigger(disabled.back(), disabled.effects(), entry.level(), blocker, attacker, 0.0f);
            }
        }
    }

    private static void trigger(UEEffect.DamageBack back, List<UEEffect.AppliedEffect> effects,
                                int level, LivingEntity blocker, LivingEntity attacker, float blocked) {
        UEEffectExecution.applyEffects(effects, level, blocker, attacker);
        if (attacker == null || attacker == blocker || !attacker.isAlive()) {
            return;
        }
        UEEffectGuard.run(blocker, () -> {
            float counter = back.counterDamage().at(level);
            if (counter > 0.0f) {
                attacker.hurt(blocker.damageSources().thorns(blocker), counter);
            }
            float chance = UEEffectExecution.clamp01(back.reflectChance().at(level));
            if (blocked > 0.0f && chance > 0.0f && blocker.getRandom().nextFloat() < chance) {
                float ratio = UEEffectExecution.clamp01(back.reflectRatio().at(level));
                float reflected = blocked * (ratio > 0.0f ? ratio : 1.0f);
                if (reflected > 0.0f) {
                    attacker.hurt(blocker.damageSources().thorns(blocker), reflected);
                }
            }
        });
    }
}
