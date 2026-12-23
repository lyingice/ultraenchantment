package com.lyingice.ultraenchantment.event;

import com.lyingice.ultraenchantment.content.UEEffect;
import com.lyingice.ultraenchantment.logic.StageEffectRuntime;
import com.lyingice.ultraenchantment.logic.UEEffectExecution;
import com.lyingice.ultraenchantment.logic.UEEffectLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** 弹射物：速度 ×、阶段远程效果（伤害/击退/点燃/穿透）。 */
public final class UEProjectileEvents {
    private UEProjectileEvents() {}

    public static final UEProjectileEvents INSTANCE = new UEProjectileEvents();
    private static final String ACCELERATED_TAG = "ultraenchantment.projectile_speed";
    private static final String STAGED_TAG = "ultraenchantment.projectile_stage";

    @SubscribeEvent
    public void onEntityJoin(EntityJoinLevelEvent event) {
        if (UEEffectExecution.disabled() || event.getLevel().isClientSide()) {
            return;
        }
        if (!(event.getEntity() instanceof Projectile projectile)) {
            return;
        }
        if (event.loadedFromDisk()) {
            return;
        }
        CompoundTag data = projectile.getPersistentData();
        Entity owner = projectile.getOwner();
        if (!(owner instanceof LivingEntity shooter)) {
            return;
        }
        ItemStack weapon = shooter.getMainHandItem();

        // ① ue:projectile_speed（一次性）
        if (!data.getBoolean(ACCELERATED_TAG)) {
            float multiplier = speedMultiplier(shooter);
            if (multiplier != 1.0f) {
                Vec3 motion = projectile.getDeltaMovement();
                if (motion.lengthSqr() >= 1.0E-6) {
                    projectile.setDeltaMovement(motion.scale(multiplier));
                }
            }
            data.putBoolean(ACCELERATED_TAG, true);
        }

        // ② 远程武器阶段效果（箭矢）
        if (projectile instanceof AbstractArrow arrow && !(projectile instanceof ThrownTrident)
                && !data.getBoolean(STAGED_TAG) && isRangedWeapon(weapon)) {
            float damage = StageEffectRuntime.projectileDamage(weapon, arrow, null, null);
            if (damage != 0.0f) {
                arrow.setBaseDamage(arrow.getBaseDamage() + damage);
            }
            float knockback = StageEffectRuntime.knockback(weapon, shooter, null, null, arrow, 0.0f);
            if (knockback > 0.0f) {
                arrow.setKnockback(Math.max(arrow.getKnockback(), Math.round(knockback)));
            }
            int piercing = StageEffectRuntime.projectilePiercing(weapon, shooter, 0);
            if (piercing > arrow.getPierceLevel()) {
                arrow.setPierceLevel((byte) Math.min(127, piercing));
            }
            StageEffectRuntime.applyProjectileSpawned(weapon, shooter, arrow, shooter.getRandom());
            data.putBoolean(STAGED_TAG, true);
        }
    }

    private static boolean isRangedWeapon(ItemStack stack) {
        return !stack.isEmpty() && (stack.getItem() instanceof BowItem || stack.getItem() instanceof CrossbowItem);
    }

    private static float speedMultiplier(LivingEntity shooter) {
        float best = 1.0f;
        for (UEEffectLookup.Resolved entry : UEEffectLookup.fromWeapon(shooter)) {
            if (entry.effect() instanceof UEEffect.ProjectileSpeed speed) {
                best = Math.max(best, Math.max(1.0f, speed.multiplier().at(entry.level())));
            }
        }
        return best;
    }
}
