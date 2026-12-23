package com.lyingice.ultraenchantment.logic;

import com.lyingice.ultraenchantment.content.AscensionData;
import com.lyingice.ultraenchantment.content.StageDefinition;
import com.lyingice.ultraenchantment.content.StageEffects;
import com.lyingice.ultraenchantment.registry.UEComponents;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraftforge.event.ItemAttributeModifierEvent;

/**
 * 阶段条目 effects 字段的 1.20.1 执行层：把 1.21.1 原版附魔效果组件语义
 * 映射到 Forge 1.20.1 的事件与 Mixin 调用点。
 */
public final class StageEffectRuntime {
    private StageEffectRuntime() {}

    public record StackStage(ResourceLocation rootId, StageDefinition stage, int level, ItemStack stack,
                             @Nullable EquipmentSlot slot) {}

    // ── 物品 / 装备查询 ─────────────────────────────────────────────────

    public static List<StackStage> stagesOf(ItemStack stack, @Nullable EquipmentSlot slot) {
        if (stack == null || stack.isEmpty()) {
            return List.of();
        }
        AscensionData data = UEComponents.ascensionOf(stack);
        if (data.isEmpty()) {
            return List.of();
        }
        List<StackStage> out = new ArrayList<>();
        data.lineages().forEach((rootId, rec) -> {
            StageDefinition stage = StageStore.byId(rec.stage());
            if (stage != null) {
                out.add(new StackStage(rootId, stage, Math.max(1, rec.tierLevel()), stack, slot));
            }
        });
        return out;
    }

    public static List<StackStage> stagesOf(ItemStack stack) {
        return stagesOf(stack, null);
    }

    public static List<StackStage> equipmentStages(LivingEntity entity) {
        List<StackStage> out = new ArrayList<>();
        if (entity == null) {
            return out;
        }
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            out.addAll(stagesOf(entity.getItemBySlot(slot), slot));
        }
        return out;
    }

    public static boolean isAscended(ItemStack stack, ResourceLocation root) {
        return stack != null && !stack.isEmpty() && UEComponents.ascensionOf(stack).stages().containsKey(root);
    }

    /** 供 EnchantmentHelper 效果遍历用：把已进阶的附魔从原版行为里移除。 */
    public static Map<Enchantment, Integer> filteredEnchantments(ItemStack stack) {
        Map<Enchantment, Integer> all = EnchantmentHelper.getEnchantments(stack);
        if (all.isEmpty()) {
            return all;
        }
        AscensionData data = UEComponents.ascensionOf(stack);
        if (data.isEmpty()) {
            return all;
        }
        Map<Enchantment, Integer> out = new LinkedHashMap<>();
        all.forEach((ench, level) -> {
            ResourceLocation id = BuiltInRegistries.ENCHANTMENT.getKey(ench);
            if (id == null || !data.stages().containsKey(id)) {
                out.put(ench, level);
            }
        });
        return out;
    }

    public static StageEffects.Context context(@Nullable LivingEntity victim, @Nullable DamageSource source,
                                               @Nullable LivingEntity attacker, ItemStack tool) {
        StageEffects.Context ctx = new StageEffects.Context();
        ctx.thisEntity = victim;
        ctx.source = source;
        ctx.attacker = attacker;
        ctx.directAttacker = source == null ? null : source.getDirectEntity();
        ctx.tool = tool == null ? ItemStack.EMPTY : tool;
        return ctx;
    }

    private static RandomSource randomOf(@Nullable LivingEntity entity) {
        return entity == null ? RandomSource.create() : entity.getRandom();
    }

    // ── 通用值效果 ──────────────────────────────────────────────────────

    public static float applyValueList(List<StageEffects.ConditionalValue> entries, int level,
                                       float current, StageEffects.Context ctx, RandomSource random) {
        float value = current;
        for (StageEffects.ConditionalValue entry : entries) {
            value = entry.apply(level, random, value, ctx);
        }
        return value;
    }

    // ── damage ──────────────────────────────────────────────────────────

    /** 近战/三叉戟伤害加成（等价于 1.21 的 Enchantment.modifyDamage）。 */
    public static float damageBonus(ItemStack weapon, MobType mobType) {
        if (weapon == null || weapon.isEmpty()) {
            return 0.0f;
        }
        List<StackStage> stages = stagesOf(weapon);
        if (stages.isEmpty()) {
            return 0.0f;
        }
        float total = 0.0f;
        for (StackStage s : stages) {
            if (s.stage().effects().damage().isEmpty()) {
                continue;
            }
            StageEffects.Context ctx = new StageEffects.Context();
            ctx.tool = weapon;
            ctx.mobType = mobType;
            total = applyValueList(s.stage().effects().damage(), s.level(), total, ctx, RandomSource.create());
        }
        return total;
    }

    /** 弹射物伤害加成（power 等，命中前加到 arrow baseDamage）。 */
    public static float projectileDamage(ItemStack weapon, Entity projectile, @Nullable LivingEntity victim,
                                         DamageSource source) {
        if (weapon == null || weapon.isEmpty()) {
            return 0.0f;
        }
        List<StackStage> stages = stagesOf(weapon);
        if (stages.isEmpty()) {
            return 0.0f;
        }
        float total = 0.0f;
        StageEffects.Context ctx = context(victim, source, null, weapon);
        ctx.directAttacker = projectile;
        for (StackStage s : stages) {
            if (s.stage().effects().damage().isEmpty()) {
                continue;
            }
            total = applyValueList(s.stage().effects().damage(), s.level(), total, ctx, randomOf(victim));
        }
        return total;
    }

    // ── knockback ───────────────────────────────────────────────────────

    public static float knockback(ItemStack weapon, LivingEntity attacker, @Nullable LivingEntity victim,
                                  @Nullable DamageSource source, Entity directAttacker, float current) {
        if (weapon == null || weapon.isEmpty()) {
            return current;
        }
        float value = current;
        StageEffects.Context ctx = context(victim, source, attacker, weapon);
        ctx.directAttacker = directAttacker;
        for (StackStage s : stagesOf(weapon)) {
            if (s.stage().effects().knockback().isEmpty()) {
                continue;
            }
            value = applyValueList(s.stage().effects().knockback(), s.level(), value, ctx, randomOf(attacker));
        }
        return value;
    }

    // ── damage_protection / immunity ────────────────────────────────────

    public static float damageProtection(Iterable<ItemStack> stacks, DamageSource source) {
        if (source == null) {
            return 0.0f;
        }
        float total = 0.0f;
        for (ItemStack stack : stacks) {
            if (stack == null || stack.isEmpty()) {
                continue;
            }
            for (StackStage s : stagesOf(stack)) {
                if (s.stage().effects().damageProtection().isEmpty()) {
                    continue;
                }
                StageEffects.Context ctx = context(null, source, null, stack);
                total = applyValueList(s.stage().effects().damageProtection(), s.level(), total, ctx,
                        RandomSource.create());
            }
        }
        return total;
    }

    public static boolean isImmune(LivingEntity victim, DamageSource source) {
        if (victim == null || source == null) {
            return false;
        }
        for (StackStage s : equipmentStages(victim)) {
            if (s.stage().effects().damageImmunity().isEmpty()) {
                continue;
            }
            StageEffects.Context ctx = context(victim, source, null, s.stack());
            for (StageEffects.ConditionalUnit unit : s.stage().effects().damageImmunity()) {
                if (unit.test(ctx, s.level(), victim.getRandom())) {
                    return true;
                }
            }
        }
        return false;
    }

    // ── armor_effectiveness ─────────────────────────────────────────────

    public static float armorEffectiveness(ItemStack weapon, LivingEntity victim, DamageSource source, float ratio) {
        if (weapon == null || weapon.isEmpty()) {
            return ratio;
        }
        float value = ratio;
        for (StackStage s : stagesOf(weapon)) {
            if (s.stage().effects().armorEffectiveness().isEmpty()) {
                continue;
            }
            StageEffects.Context ctx = context(victim, source, null, weapon);
            value = applyValueList(s.stage().effects().armorEffectiveness(), s.level(), value, ctx,
                    RandomSource.create());
        }
        return value;
    }

    public static boolean hasItemDamageStage(ItemStack stack) {
        for (StackStage s : stagesOf(stack)) {
            if (!s.stage().effects().itemDamage().isEmpty()) {
                return true;
            }
        }
        return false;
    }

    // ── item_damage（耐久减免） ─────────────────────────────────────────

    public static int itemDamage(ItemStack stack, int amount, RandomSource random) {
        if (amount <= 0 || stack == null || stack.isEmpty()) {
            return amount;
        }
        float current = amount;
        for (StackStage s : stagesOf(stack)) {
            if (s.stage().effects().itemDamage().isEmpty()) {
                continue;
            }
            StageEffects.Context ctx = context(null, null, null, stack);
            for (StageEffects.ConditionalBinomial entry : s.stage().effects().itemDamage()) {
                current = entry.apply(s.level(), random, current, ctx);
            }
        }
        return Math.max(0, (int) current);
    }

    // ── attributes ──────────────────────────────────────────────────────

    public static void applyItemAttributes(ItemAttributeModifierEvent event) {
        ItemStack stack = event.getItemStack();
        for (StackStage s : stagesOf(stack)) {
            for (StageEffects.AttributeEntry entry : s.stage().effects().attributes()) {
                Attribute attribute = BuiltInRegistries.ATTRIBUTE.get(entry.attribute());
                if (attribute == null) {
                    continue;
                }
                AttributeModifier.Operation op = switch (entry.op()) {
                    case ADD_VALUE -> AttributeModifier.Operation.ADDITION;
                    case ADD_MULTIPLIED_BASE -> AttributeModifier.Operation.MULTIPLY_BASE;
                    case ADD_MULTIPLIED_TOTAL -> AttributeModifier.Operation.MULTIPLY_TOTAL;
                };
                String idWithSlot = entry.id() + "/" + event.getSlotType().getName();
                java.util.UUID uuid = java.util.UUID.nameUUIDFromBytes(
                        idWithSlot.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                event.addModifier(attribute, new AttributeModifier(uuid, idWithSlot,
                        entry.value(s.level()), op));
            }
        }
    }

    private static float stageAttributeSum(ItemStack stack, String attributePath, StageEffects.AttributeOperation op) {
        float sum = 0.0f;
        for (StackStage s : stagesOf(stack)) {
            for (StageEffects.AttributeEntry entry : s.stage().effects().attributes()) {
                if (entry.op() == op && entry.attribute().getPath().equals(attributePath)) {
                    sum += entry.value(s.level());
                }
            }
        }
        return sum;
    }

    public static float sweepingRatio(ItemStack weapon, float vanilla) {
        if (weapon == null || weapon.isEmpty()) {
            return vanilla;
        }
        float sum = stageAttributeSum(weapon, "player.sweeping_damage_ratio", StageEffects.AttributeOperation.ADD_VALUE);
        return sum != 0.0f ? sum : vanilla;
    }

    public static float burningTimeFactor(LivingEntity entity) {
        float sum = 0.0f;
        for (StackStage s : equipmentStages(entity)) {
            for (StageEffects.AttributeEntry entry : s.stage().effects().attributes()) {
                if (entry.op() == StageEffects.AttributeOperation.ADD_MULTIPLIED_BASE
                        && entry.attribute().getPath().equals("generic.burning_time")) {
                    sum += entry.value(s.level());
                }
            }
        }
        return Math.max(0.0f, 1.0f + sum);
    }

    public static double oxygenBonus(LivingEntity entity) {
        double sum = 0.0;
        for (StackStage s : equipmentStages(entity)) {
            for (StageEffects.AttributeEntry entry : s.stage().effects().attributes()) {
                if (entry.op() == StageEffects.AttributeOperation.ADD_VALUE
                        && entry.attribute().getPath().equals("generic.oxygen_bonus")) {
                    sum += entry.value(s.level());
                }
            }
        }
        return Math.max(0.0, sum);
    }

    // ── repair_with_xp（经验修补倍率） ──────────────────────────────────

    public static boolean hasAscendedRepair(ItemStack stack) {
        for (StackStage s : stagesOf(stack)) {
            if (!s.stage().effects().repairWithXp().isEmpty()) {
                return true;
            }
        }
        return false;
    }

    public static float repairRatio(ItemStack stack, float fallback) {
        if (stack == null || stack.isEmpty()) {
            return fallback;
        }
        float ratio = fallback;
        boolean found = false;
        for (StackStage s : stagesOf(stack)) {
            if (s.stage().effects().repairWithXp().isEmpty()) {
                continue;
            }
            found = true;
            // 1.21: initial = xp * getXpRepairRatio()（1.0），再应用 repair_with_xp 效果
            float value = 1.0f;
            StageEffects.Context ctx = context(null, null, null, stack);
            value = applyValueList(s.stage().effects().repairWithXp(), s.level(), value, ctx, RandomSource.create());
            ratio = Math.max(0.0f, value);
        }
        return found ? ratio : fallback;
    }

    // ── fishing ─────────────────────────────────────────────────────────

    public static int fishingLuck(ItemStack rod, int current) {
        float value = current;
        for (StackStage s : stagesOf(rod)) {
            if (s.stage().effects().fishingLuckBonus().isEmpty()) {
                continue;
            }
            StageEffects.Context ctx = context(null, null, null, rod);
            value = applyValueList(s.stage().effects().fishingLuckBonus(), s.level(), value, ctx, RandomSource.create());
        }
        return Math.max(0, (int) value);
    }

    public static int fishingTimeReduction(ItemStack rod, int current) {
        float value = current;
        for (StackStage s : stagesOf(rod)) {
            if (s.stage().effects().fishingTimeReduction().isEmpty()) {
                continue;
            }
            StageEffects.Context ctx = context(null, null, null, rod);
            value = applyValueList(s.stage().effects().fishingTimeReduction(), s.level(), value, ctx, RandomSource.create());
        }
        return Math.max(0, (int) value);
    }

    // ── projectile ──────────────────────────────────────────────────────

    public static boolean hasInfiniteAmmo(ItemStack weapon) {
        if (weapon == null || weapon.isEmpty()) {
            return false;
        }
        for (StackStage s : stagesOf(weapon)) {
            if (s.stage().effects().ammoUse().isEmpty()) {
                continue;
            }
            StageEffects.Context ctx = context(null, null, null, weapon);
            float v = applyValueList(s.stage().effects().ammoUse(), s.level(), 1.0f, ctx, RandomSource.create());
            if (v <= 0.0f) {
                return true;
            }
        }
        return false;
    }

    public static int projectileCount(ItemStack weapon, LivingEntity shooter, int initial) {
        float value = initial;
        for (StackStage s : stagesOf(weapon)) {
            if (s.stage().effects().projectileCount().isEmpty()) {
                continue;
            }
            StageEffects.Context ctx = context(shooter, null, shooter, weapon);
            value = applyValueList(s.stage().effects().projectileCount(), s.level(), value, ctx, RandomSource.create());
        }
        return Math.max(0, (int) value);
    }

    public static float projectileSpread(ItemStack weapon, LivingEntity shooter, float initial) {
        float value = initial;
        for (StackStage s : stagesOf(weapon)) {
            if (s.stage().effects().projectileSpread().isEmpty()) {
                continue;
            }
            StageEffects.Context ctx = context(shooter, null, shooter, weapon);
            value = applyValueList(s.stage().effects().projectileSpread(), s.level(), value, ctx, RandomSource.create());
        }
        return Math.max(0.0f, value);
    }

    public static int projectilePiercing(ItemStack weapon, LivingEntity shooter, int initial) {
        float value = initial;
        for (StackStage s : stagesOf(weapon)) {
            if (s.stage().effects().projectilePiercing().isEmpty()) {
                continue;
            }
            StageEffects.Context ctx = context(shooter, null, shooter, weapon);
            value = applyValueList(s.stage().effects().projectilePiercing(), s.level(), value, ctx, RandomSource.create());
        }
        return Math.max(0, (int) value);
    }

    public static void applyProjectileSpawned(ItemStack weapon, LivingEntity shooter, Entity projectile,
                                              RandomSource random) {
        if (weapon == null || weapon.isEmpty() || projectile == null) {
            return;
        }
        for (StackStage s : stagesOf(weapon)) {
            if (s.stage().effects().projectileSpawned().isEmpty()) {
                continue;
            }
            StageEffects.Context ctx = context(null, null, shooter, weapon);
            ctx.directAttacker = projectile;
            for (StageEffects.ConditionalIgnite ignite : s.stage().effects().projectileSpawned()) {
                ignite.apply(s.level(), random, ctx, projectile);
            }
        }
    }

    public static float boatNockKnockback(ItemStack weapon, LivingEntity shooter, float current) {
        return knockback(weapon, shooter, null, null, shooter, current);
    }

    /** 1.21 trident_spin_attack_strength：0 表示不是激流形态。 */
    public static float tridentSpinStrength(ItemStack stack, LivingEntity player, float vanilla) {
        for (StackStage s : stagesOf(stack)) {
            if (s.stage().effects().tridentSpinAttackStrength() != null) {
                StageEffects.Context ctx = context(player, null, player, stack);
                return s.stage().effects().tridentSpinAttackStrength().apply(s.level(), player.getRandom(), vanilla);
            }
        }
        return vanilla;
    }

    public static boolean hasAscendedRiptide(ItemStack stack) {
        for (StackStage s : stagesOf(stack)) {
            if (s.stage().effects().tridentSpinAttackStrength() != null) {
                return true;
            }
        }
        return false;
    }

    // ── post_attack ─────────────────────────────────────────────────────

    public static void applyPostAttacks(LivingEntity victim, LivingEntity attacker, DamageSource source,
                                        RandomSource random) {
        if (victim == null || attacker == null || source == null) {
            return;
        }
        // 攻击者武器（enchanted = attacker）
        ItemStack weapon = attacker.getMainHandItem();
        StageEffects.Context weaponCtx = context(victim, source, attacker, weapon);
        weaponCtx.itemOwner = attacker;
        for (StackStage s : stagesOf(weapon, EquipmentSlot.MAINHAND)) {
            for (StageEffects.PostAttack post : s.stage().effects().postAttack()) {
                if (post.enchanted() != StageEffects.EnchantmentTarget.ATTACKER) {
                    continue;
                }
                if (!post.matches(weaponCtx, s.level(), random)) {
                    continue;
                }
                Entity target = resolveAffected(post.affected(), victim, attacker, source);
                if (target != null) {
                    post.effect().apply(s.level(), weaponCtx, target);
                }
            }
        }
        // 受击者装备（enchanted = victim）
        for (StackStage s : equipmentStages(victim)) {
            if (s.stage().effects().postAttack().isEmpty()) {
                continue;
            }
            StageEffects.Context ctx = context(victim, source, attacker, s.stack());
            ctx.itemOwner = victim;
            ctx.toolSlot = s.slot();
            for (StageEffects.PostAttack post : s.stage().effects().postAttack()) {
                if (post.enchanted() != StageEffects.EnchantmentTarget.VICTIM) {
                    continue;
                }
                if (!post.matches(ctx, s.level(), random)) {
                    continue;
                }
                Entity target = resolveAffected(post.affected(), victim, attacker, source);
                if (target != null) {
                    post.effect().apply(s.level(), ctx, target);
                }
            }
        }
    }

    @Nullable
    private static Entity resolveAffected(StageEffects.EnchantmentTarget affected, LivingEntity victim,
                                          LivingEntity attacker, DamageSource source) {
        if (affected == StageEffects.EnchantmentTarget.VICTIM) {
            return victim;
        }
        if (affected == StageEffects.EnchantmentTarget.ATTACKER) {
            Entity e = source.getEntity();
            return e != null ? e : attacker;
        }
        Entity direct = source.getDirectEntity();
        return direct != null ? direct : attacker;
    }

    // ── 经验 / 装备掉落 ─────────────────────────────────────────────────

    public static int mobExperience(LivingEntity attacker, LivingEntity victim, int current) {
        if (attacker == null) {
            return current;
        }
        float value = current;
        for (StackStage s : equipmentStages(attacker)) {
            if (s.stage().effects().mobExperience().isEmpty()) {
                continue;
            }
            StageEffects.Context ctx = context(victim, null, attacker, s.stack());
            value = applyValueList(s.stage().effects().mobExperience(), s.level(), value, ctx, randomOf(victim));
        }
        return (int) value;
    }

    public static float equipmentDropChance(Mob mob, EquipmentSlot slot, float current) {
        LivingEntity attacker = mob.getKillCredit();
        if (attacker == null) {
            return current;
        }
        float value = current;
        for (StackStage s : equipmentStages(attacker)) {
            if (s.stage().effects().equipmentDrops().isEmpty()) {
                continue;
            }
            StageEffects.Context ctx = context(mob, null, attacker, s.stack());
            value = applyValueList(s.stage().effects().equipmentDrops(), s.level(), value, ctx, mob.getRandom());
        }
        return value;
    }
}
