package com.lyingice.ultraenchantment.event;

import com.lyingice.ultraenchantment.UEConfig;
import com.lyingice.ultraenchantment.content.UEEffect;
import com.lyingice.ultraenchantment.logic.UEEffectExecution;
import com.lyingice.ultraenchantment.logic.UEEffectGuard;
import com.lyingice.ultraenchantment.logic.UEEffectLookup;
import com.lyingice.ultraenchantment.registry.UEMobEffects;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.living.LivingExperienceDropEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.living.LootingLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** ue:* 战斗效果（1.20.1 Forge 事件映射）。 */
public final class UECombatEvents {
    private UECombatEvents() {}

    public static final UECombatEvents INSTANCE = new UECombatEvents();

    private record SweepContext(int tick, Entity target, Set<LivingEntity> pending, int totalTargets) {}

    private static final Map<Player, SweepContext> SWEEP_CONTEXTS = new WeakHashMap<>();

    /** 当前玩家攻击主目标（由 PlayerAttackMixin 写入，用于横扫目标计数）。 */
    public static final ThreadLocal<Entity> CURRENT_ATTACK_TARGET = new ThreadLocal<>();

    // ── ① 伤害前（LivingAttackEvent） ────────────────────────────────────

    @SubscribeEvent
    public void onLivingAttack(LivingAttackEvent event) {
        if (UEEffectExecution.disabled()) {
            return;
        }
        LivingEntity victim = event.getEntity();
        if (!UEEffectExecution.serverSide(victim)) {
            return;
        }
        if (event.getSource().is(UEEffectExecution.KINETIC_TYPE)) {
            return;
        }
        LivingEntity attacker = resolveAttacker(event.getSource());
        List<UEEffectLookup.Resolved> victimEquip = UEEffectLookup.fromEquipment(victim);
        for (UEEffectLookup.Resolved entry : victimEquip) {
            if (entry.effect() instanceof UEEffect.DamageDodge dodge
                    && victim.getRandom().nextFloat() < UEEffectExecution.clamp01(dodge.chance().at(entry.level()))) {
                event.setCanceled(true);
                return;
            }
        }
        if (attacker != null) {
            for (UEEffectLookup.Resolved entry : UEEffectLookup.fromWeapon(attacker)) {
                if (entry.effect() instanceof UEEffect.BypassIframes bypass
                        && attacker.getRandom().nextFloat()
                                < UEEffectExecution.clamp01(bypass.chance().at(entry.level()))) {
                    victim.invulnerableTime = 0;
                    victim.hurtTime = 0;
                    break;
                }
            }
        }
    }

    // ── ② 原始伤害（LivingHurtEvent，护甲结算前） ──────────────────────────

    @SubscribeEvent
    public void onLivingHurt(LivingHurtEvent event) {
        if (UEEffectExecution.disabled()) {
            return;
        }
        LivingEntity victim = event.getEntity();
        if (!UEEffectExecution.serverSide(victim)) {
            return;
        }
        if (event.getSource().is(UEEffectExecution.KINETIC_TYPE)) {
            return;
        }
        float amount = event.getAmount();
        if (amount <= 0.0f) {
            return;
        }
        // 火焰标记
        if (event.getSource().is(DamageTypeTags.IS_FIRE)) {
            if (victim.hasEffect(UEMobEffects.FIRE_VULNERABILITY.get())) {
                amount *= 2.0f;
            }
            if (victim.hasEffect(UEMobEffects.BURN_AGONY.get())) {
                amount += victim.getHealth() * 0.01f;
            }
        }
        LivingEntity attacker = resolveAttacker(event.getSource());
        if (attacker != null) {
            for (UEEffectLookup.Resolved entry : UEEffectLookup.fromWeapon(attacker)) {
                UEEffect effect = entry.effect();
                int level = entry.level();
                if (effect instanceof UEEffect.PercentDamage percent) {
                    amount *= (1.0f + UEEffectExecution.clamp01(percent.ratio().at(level)));
                } else if (effect instanceof UEEffect.InfernoMight inferno && isInferno(attacker)) {
                    amount *= (1.0f + Math.max(0.0f, inferno.multiplier().at(level)));
                } else if (effect instanceof UEEffect.ScalingDamage scaling) {
                    int nearby = countNearbyEntities(attacker, scaling.radius());
                    amount = (float) (amount * Math.max(0.0, scaling.multiplierFor(level, nearby)));
                }
            }
            amount = applySweepBonus(attacker, victim, amount);
        }
        for (UEEffectLookup.Resolved entry : UEEffectLookup.fromEquipment(victim)) {
            if (entry.effect() instanceof UEEffect.SelfVulnerability vulnerable) {
                amount *= (1.0f + UEEffectExecution.clamp01(vulnerable.multiplier().at(entry.level())));
            }
        }
        event.setAmount(amount);
    }

    // ── 横扫上下文 ──────────────────────────────────────────────────────

    /** getSweepingDamageRatio 被调用时（Player.attack 横扫分支内）记录本次横扫目标。 */
    public static void captureSweepContext(Player player) {
        if (UEEffectExecution.disabled() || player.level().isClientSide) {
            return;
        }
        Entity target = CURRENT_ATTACK_TARGET.get();
        if (!(target instanceof LivingEntity)) {
            SWEEP_CONTEXTS.remove(player);
            return;
        }
        Set<LivingEntity> victims = Collections.newSetFromMap(new IdentityHashMap<>());
        AABB box = player.getMainHandItem().getSweepHitBox(player, target);
        double reachSq = Mth.square(player.getAttributeValue(net.minecraftforge.common.ForgeMod.ENTITY_REACH.get()));
        for (LivingEntity candidate : player.level().getEntitiesOfClass(LivingEntity.class, box,
                other -> other != player && other != target && other.isAlive()
                        && !player.isAlliedTo(other)
                        && (!(other instanceof ArmorStand stand) || !stand.isMarker())
                        && player.distanceToSqr(other) < reachSq)) {
            victims.add(candidate);
        }
        if (victims.isEmpty()) {
            SWEEP_CONTEXTS.remove(player);
            return;
        }
        SWEEP_CONTEXTS.put(player, new SweepContext(player.tickCount, target, victims, victims.size() + 1));
    }

    private float applySweepBonus(LivingEntity attacker, LivingEntity victim, float amount) {
        if (!(attacker instanceof Player player)) {
            return amount;
        }
        SweepContext context = SWEEP_CONTEXTS.get(player);
        if (context == null || context.tick() != player.tickCount || !context.pending().remove(victim)) {
            return amount;
        }
        if (context.pending().isEmpty()) {
            SWEEP_CONTEXTS.remove(player);
        }
        for (UEEffectLookup.Resolved entry : UEEffectLookup.fromWeapon(player)) {
            if (entry.effect() instanceof UEEffect.SweepDamage sweep) {
                double multiplier = sweep.multiplierFor(entry.level(), context.totalTargets());
                return (float) (amount * Math.max(0.0, multiplier));
            }
        }
        return amount;
    }

    private int countNearbyEntities(LivingEntity attacker, double radius) {
        AABB box = attacker.getBoundingBox().inflate(radius);
        return attacker.level().getEntitiesOfClass(LivingEntity.class, box,
                other -> other != attacker && other.isAlive() && !other.isAlliedTo(attacker)).size();
    }

    private boolean isInferno(LivingEntity attacker) {
        return attacker.level().dimension() == Level.NETHER || attacker.isOnFire() || attacker.isInLava();
    }

    // ── ③ 护甲/保护后（LivingDamageEvent） ───────────────────────────────

    @SubscribeEvent
    public void onLivingDamage(LivingDamageEvent event) {
        if (UEEffectExecution.disabled()) {
            return;
        }
        LivingEntity victim = event.getEntity();
        if (!UEEffectExecution.serverSide(victim)) {
            return;
        }
        DamageSource source = event.getSource();
        if (source.is(UEEffectExecution.KINETIC_TYPE)) {
            return;
        }
        float remaining = event.getAmount();
        for (UEEffectLookup.Resolved entry : UEEffectLookup.fromEquipment(victim)) {
            if (entry.effect() instanceof UEEffect.DoubleProtection protection) {
                float reduction = UEEffectExecution.clampProtection(protection.reduction().at(entry.level()));
                remaining *= (1.0f - reduction);
            }
        }
        remaining = Math.max(0.0f, remaining);
        event.setAmount(remaining);
        if (remaining <= 0.0f) {
            return;
        }
        LivingEntity attacker = resolveAttacker(source);
        float dealt = remaining;
        UEEffectGuard.run(victim, () -> {
            if (attacker != null) {
                for (UEEffectLookup.Resolved entry : UEEffectLookup.fromWeapon(attacker)) {
                    onAttackEffect(entry, attacker, victim, dealt);
                }
            }
            for (UEEffectLookup.Resolved entry : UEEffectLookup.fromEquipment(victim)) {
                onHurtEffect(entry, victim, attacker, dealt, source);
            }
            if (attacker != null) {
                com.lyingice.ultraenchantment.logic.StageEffectRuntime.applyPostAttacks(
                        victim, attacker, source, victim.getRandom());
            }
        });
    }

    private void onAttackEffect(UEEffectLookup.Resolved entry, LivingEntity attacker,
                                LivingEntity victim, float dealt) {
        UEEffect effect = entry.effect();
        int level = entry.level();
        if (effect instanceof UEEffect.Hemophagia hemophagia) {
            float ratio = UEEffectExecution.clamp01(hemophagia.ratio().at(level));
            float afterHealth = Math.max(0.0f, victim.getHealth() - dealt);
            float missing = Math.max(0.0f, victim.getMaxHealth() - afterHealth);
            float heal = missing * ratio;
            if (heal > 0.0f) {
                attacker.heal(heal);
            }
            return;
        }
        if (effect instanceof UEEffect.RealDamage real) {
            float chance = UEEffectExecution.clamp01(real.chance().at(level));
            if (attacker.getRandom().nextFloat() >= chance) {
                return;
            }
            float ratio = UEEffectExecution.clampRealRatio(real.ratio().at(level) + real.bonus().at(level));
            float cap = UEEffectExecution.clampRealRatio(real.cap().at(level));
            float trueDamage = Math.min(dealt * ratio, dealt * cap);
            UEEffectExecution.applyTrueDamage(victim, trueDamage);
            return;
        }
        if (effect instanceof UEEffect.KineticDamage kinetic) {
            float ratio = Math.max(0.0f, kinetic.ratio().at(level));
            if (ratio > 0.0f) {
                UEEffectExecution.applyKineticDamage(attacker, victim, dealt * ratio);
            }
            return;
        }
        if (effect instanceof UEEffect.StripBuffs strip) {
            UEEffectExecution.stripBuffs(victim, strip.count().atInt(level));
            return;
        }
        if (effect instanceof UEEffect.SwapPosition swap && swap.activation().onHit()
                && attacker.getRandom().nextFloat() < UEEffectExecution.clamp01(swap.chance().at(level))) {
            UEEffectExecution.swap(attacker, victim);
        }
    }

    private void onHurtEffect(UEEffectLookup.Resolved entry, LivingEntity victim,
                              LivingEntity attacker, float dealt, DamageSource source) {
        UEEffect effect = entry.effect();
        int level = entry.level();
        if (effect instanceof UEEffect.DamageReflect reflect) {
            if (attacker == null || attacker == victim) {
                return;
            }
            float chance = UEEffectExecution.clamp01(reflect.chance().at(level));
            if (victim.getRandom().nextFloat() >= chance) {
                return;
            }
            UEEffectGuard.run(attacker, () -> attacker.hurt(victim.damageSources().thorns(victim), dealt));
            return;
        }
        if (effect instanceof UEEffect.BeAttacked attacked) {
            UEEffectExecution.applyEffects(attacked.effects(), level, victim, attacker);
            return;
        }
        if (effect instanceof UEEffect.SwapPosition swap && swap.activation().onHurt()
                && attacker != null && attacker != victim
                && victim.getRandom().nextFloat() < UEEffectExecution.clamp01(swap.chance().at(level))) {
            UEEffectExecution.swap(victim, attacker);
        }
    }

    // ── 死亡保护 ────────────────────────────────────────────────────────

    @SubscribeEvent
    public void onLivingDeath(LivingDeathEvent event) {
        if (UEEffectExecution.disabled()) {
            return;
        }
        LivingEntity victim = event.getEntity();
        if (!UEEffectExecution.serverSide(victim)) {
            return;
        }
        for (UEEffectLookup.Resolved entry : UEEffectLookup.fromEquipment(victim)) {
            if (!(entry.effect() instanceof UEEffect.SkipDeath skip)) {
                continue;
            }
            if (!UEEffectGuard.enter(victim)) {
                return;
            }
            try {
                event.setCanceled(true);
                victim.setHealth(1.0f);
                if (skip.clearEffects()) {
                    UEEffectExecution.clearEffects(victim);
                }
                LivingEntity attacker = resolveAttacker(event.getSource());
                UEEffectExecution.applyEffects(skip.effects(), entry.level(), victim, attacker);
            } finally {
                UEEffectGuard.exit(victim);
            }
            return;
        }
    }

    // ── 战利品复制 ──────────────────────────────────────────────────────

    @SubscribeEvent
    public void onLivingDrops(LivingDropsEvent event) {
        if (UEEffectExecution.disabled()) {
            return;
        }
        LivingEntity victim = event.getEntity();
        if (!UEEffectExecution.serverSide(victim)) {
            return;
        }
        LivingEntity attacker = resolveAttacker(event.getSource());
        if (attacker == null) {
            return;
        }
        boolean duplicates = false;
        for (UEEffectLookup.Resolved entry : UEEffectLookup.fromWeapon(attacker)) {
            if (entry.effect() instanceof UEEffect.LootDuplication) {
                duplicates = true;
                break;
            }
        }
        if (!duplicates || event.getDrops().isEmpty()) {
            return;
        }
        List<ItemEntity> copies = new ArrayList<>(event.getDrops().size());
        for (ItemEntity drop : event.getDrops()) {
            ItemEntity copy = new ItemEntity(victim.level(), drop.getX(), drop.getY(), drop.getZ(),
                    drop.getItem().copy());
            copy.setDeltaMovement(drop.getDeltaMovement());
            copy.setPickUpDelay(10);
            copies.add(copy);
        }
        event.getDrops().addAll(copies);
    }

    // ── 抢夺 / 经验 ────────────────────────────────────────────────────

    @SubscribeEvent
    public void onLootingLevel(LootingLevelEvent event) {
        if (UEEffectExecution.disabled()) {
            return;
        }
        LivingEntity victim = event.getEntity();
        if (!UEEffectExecution.serverSide(victim)) {
            return;
        }
        LivingEntity attacker = event.getDamageSource() == null ? null : resolveAttacker(event.getDamageSource());
        if (attacker == null) {
            attacker = victim.getKillCredit();
        }
        if (attacker == null) {
            return;
        }
        int best = event.getLootingLevel();
        for (UEEffectLookup.Resolved entry : UEEffectLookup.fromEquipment(attacker)) {
            if (entry.root().getPath().equals("looting")) {
                best = Math.max(best, entry.level());
            }
        }
        event.setLootingLevel(best);
    }

    @SubscribeEvent
    public void onExperienceDrop(LivingExperienceDropEvent event) {
        if (UEEffectExecution.disabled()) {
            return;
        }
        LivingEntity victim = event.getEntity();
        if (!UEEffectExecution.serverSide(victim)) {
            return;
        }
        LivingEntity attacker = event.getAttackingPlayer();
        if (attacker == null) {
            attacker = victim.getKillCredit();
        }
        if (attacker == null) {
            return;
        }
        int modified = com.lyingice.ultraenchantment.logic.StageEffectRuntime.mobExperience(
                attacker, victim, event.getOriginalExperience());
        if (modified != event.getDroppedExperience()) {
            event.setDroppedExperience(modified);
        }
    }

    // ── 攻击者解析 ─────────────────────────────────────────────────────

    public static LivingEntity resolveAttacker(DamageSource source) {
        if (source == null) {
            return null;
        }
        Entity entity = source.getEntity();
        if (entity instanceof LivingEntity living) {
            return living;
        }
        Entity direct = source.getDirectEntity();
        if (direct instanceof LivingEntity living) {
            return living;
        }
        return null;
    }

    static boolean isPlayer(LivingEntity entity) {
        return entity instanceof Player;
    }
}
