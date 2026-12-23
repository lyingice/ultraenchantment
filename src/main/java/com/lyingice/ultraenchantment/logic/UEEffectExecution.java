package com.lyingice.ultraenchantment.logic;

import com.lyingice.ultraenchantment.UEConfig;
import com.lyingice.ultraenchantment.Ultraenchantment;
import com.lyingice.ultraenchantment.content.UEEffect;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;

/** ue:* 效果执行辅助。 */
public final class UEEffectExecution {
    private UEEffectExecution() {}

    public static final ResourceKey<DamageType> KINETIC_TYPE = ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(Ultraenchantment.MODID, "kinetic"));

    public static float clamp01(double value) {
        return (float) Math.max(0.0, Math.min(1.0, value));
    }

    public static float clampRealRatio(double value) {
        return (float) Math.min(clamp01(value), UEConfig.MAX_REAL_DAMAGE_CAP.get());
    }

    public static float clampProtection(double value) {
        return (float) Math.min(Math.max(0.0, value), UEConfig.MAX_DOUBLE_PROTECTION_PER_ITEM.get());
    }

    public static void applyEffect(UEEffect.AppliedEffect applied, int level,
                                   LivingEntity self, LivingEntity attacker) {
        LivingEntity target = applied.target() == UEEffect.EffectTarget.SELF ? self : attacker;
        if (target == null || !target.isAlive()) {
            return;
        }
        int duration = Math.max(1, applied.duration().atInt(level));
        int amplifier = Math.max(0, applied.amplifier().atInt(level));
        target.addEffect(new MobEffectInstance(applied.effect(), duration, amplifier));
    }

    public static void applyEffects(List<UEEffect.AppliedEffect> effects, int level,
                                    LivingEntity self, LivingEntity attacker) {
        for (UEEffect.AppliedEffect applied : effects) {
            applyEffect(applied, level, self, attacker);
        }
    }

    public static void clearEffects(LivingEntity target) {
        for (MobEffect effect : new ArrayList<>(target.getActiveEffectsMap().keySet())) {
            target.removeEffect(effect);
        }
    }

    public static int stripBuffs(LivingEntity target, int count) {
        if (count <= 0) {
            return 0;
        }
        int removed = 0;
        for (MobEffect effect : new ArrayList<>(target.getActiveEffectsMap().keySet())) {
            if (removed >= count) {
                break;
            }
            if (effect.isBeneficial() && target.removeEffect(effect)) {
                removed++;
            }
        }
        return removed;
    }

    public static void applyTrueDamage(LivingEntity target, float amount) {
        if (amount <= 0.0f || !target.isAlive()) {
            return;
        }
        target.setHealth(target.getHealth() - amount);
    }

    public static boolean applyKineticDamage(LivingEntity attacker, LivingEntity victim, float amount) {
        if (attacker == null || victim == null || amount <= 0.0f
                || victim.level().isClientSide() || !victim.isAlive()) {
            return false;
        }
        Holder<DamageType> type = victim.level().registryAccess()
                .registry(Registries.DAMAGE_TYPE)
                .flatMap(registry -> registry.getHolder(KINETIC_TYPE))
                .orElse(null);
        DamageSource source = type == null
                ? attacker.damageSources().generic()
                : new DamageSource(type, attacker, attacker);
        victim.invulnerableTime = 0;
        victim.hurtTime = 0;
        return victim.hurt(source, amount);
    }

    public static boolean swap(LivingEntity a, LivingEntity b) {
        if (a == b || a.level() != b.level() || a.level().isClientSide()) {
            return false;
        }
        if (!a.isAlive() || !b.isAlive() || a.isPassenger() || b.isPassenger()) {
            return false;
        }
        if (!a.getPassengers().isEmpty() || !b.getPassengers().isEmpty()) {
            return false;
        }
        double ax = a.getX(), ay = a.getY(), az = a.getZ();
        float ayRot = a.getYRot(), axRot = a.getXRot();
        a.moveTo(b.getX(), b.getY(), b.getZ(), b.getYRot(), b.getXRot());
        b.moveTo(ax, ay, az, ayRot, axRot);
        return true;
    }

    public static boolean carriesPassengers(LivingEntity entity) {
        return !entity.getPassengers().isEmpty();
    }

    public static boolean disabled() {
        return !UEConfig.UE_EFFECTS_ENABLED.get();
    }

    public static boolean serverSide(LivingEntity entity) {
        return entity != null && !entity.level().isClientSide();
    }
}
