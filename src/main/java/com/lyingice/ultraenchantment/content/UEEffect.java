package com.lyingice.ultraenchantment.content;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.effect.MobEffect;

/**
 * ue:* 扩展效果的数据模型。JSON 形状与原 1.21.1 阶段条目一致，按 type 分派。
 */
public sealed interface UEEffect {

    String id();

    String describe();

    String HEMOPHAGIA = "hemophagia";
    String DOUBLE_PROTECTION = "double_protection";
    String BE_ATTACKED = "be_attacked";
    String REAL_DAMAGE = "real_damage";
    String SKIP_DEATH = "skip_death";
    String PERCENT_DAMAGE = "percent_damage";
    String MULTI_JUMP = "multi_jump";
    String DAMAGE_DODGE = "damage_dodge";
    String DAMAGE_REFLECT = "damage_reflect";
    String PROJECTILE_SPEED = "projectile_speed";
    String BYPASS_IFRAMES = "bypass_iframes";
    String STRIP_BUFFS = "strip_buffs";
    String SELF_VULNERABILITY = "self_vulnerability";
    String ON_BLOCK = "on_block";
    String ON_SHIELD_DISABLED = "on_shield_disabled";
    String SWAP_POSITION = "swap_position";
    String AUTO_PICKUP = "auto_pickup";
    String SCALING_DAMAGE = "scaling_damage";
    String KINETIC_DAMAGE = "kinetic_damage";
    String INFERNO_MIGHT = "inferno_might";
    String LOOT_DUPLICATION = "loot_duplication";
    String SWEEP_DAMAGE = "sweep_damage";

    enum EffectTarget implements StringRepresentable {
        SELF("self"), ATTACKER("attacker");

        private final String id;

        EffectTarget(String id) {
            this.id = id;
        }

        @Override
        public String getSerializedName() {
            return this.id;
        }

        static EffectTarget parse(JsonObject obj, EffectTarget fallback) {
            if (!obj.has("target")) {
                return fallback;
            }
            String raw = obj.get("target").getAsString();
            return "self".equals(raw) ? SELF : ATTACKER;
        }
    }

    record AppliedEffect(MobEffect effect, Growth duration, Growth amplifier, EffectTarget target) {
        static AppliedEffect parse(JsonObject obj) {
            ResourceLocation id = ResourceLocation.tryParse(obj.has("effect") ? obj.get("effect").getAsString() : "");
            MobEffect effect = id == null ? null : BuiltInRegistries.MOB_EFFECT.get(id);
            if (effect == null) {
                return null;
            }
            Growth duration = obj.has("duration") ? Growth.fromJson(obj.get("duration"), Growth.of(100.0f)) : Growth.of(100.0f);
            Growth amplifier = obj.has("amplifier") ? Growth.fromJson(obj.get("amplifier"), Growth.CONSTANT_ZERO) : Growth.CONSTANT_ZERO;
            return new AppliedEffect(effect, duration, amplifier, EffectTarget.parse(obj, EffectTarget.ATTACKER));
        }

        static List<AppliedEffect> parseList(@Nullable JsonElement element) {
            List<AppliedEffect> out = new ArrayList<>();
            if (element == null || !element.isJsonArray()) {
                return out;
            }
            for (JsonElement e : element.getAsJsonArray()) {
                if (e.isJsonObject()) {
                    AppliedEffect a = parse(e.getAsJsonObject());
                    if (a != null) {
                        out.add(a);
                    }
                }
            }
            return out;
        }
    }

    record DamageBack(Growth counterDamage, Growth reflectChance, Growth reflectRatio) {
        static DamageBack parse(@Nullable JsonElement element) {
            if (element == null || !element.isJsonObject()) {
                return new DamageBack(Growth.CONSTANT_ZERO, Growth.CONSTANT_ZERO, Growth.CONSTANT_ZERO);
            }
            JsonObject obj = element.getAsJsonObject();
            return new DamageBack(
                    Growth.fromJson(obj.get("counter_damage"), Growth.CONSTANT_ZERO),
                    Growth.fromJson(obj.get("reflect_chance"), Growth.CONSTANT_ZERO),
                    Growth.fromJson(obj.get("reflect_ratio"), Growth.CONSTANT_ZERO));
        }
    }

    record Hemophagia(Growth ratio) implements UEEffect {
        @Override public String id() { return HEMOPHAGIA; }
        @Override public String describe() { return "命中后按目标已损失生命的 " + pct(ratio) + " 回复自身生命"; }
    }

    record DoubleProtection(Growth reduction) implements UEEffect {
        @Override public String id() { return DOUBLE_PROTECTION; }
        @Override public String describe() { return "原版减伤之后再独立减免 " + pct(reduction) + "（单件上限 50%）"; }
    }

    record BeAttacked(List<AppliedEffect> effects) implements UEEffect {
        @Override public String id() { return BE_ATTACKED; }
        @Override public String describe() { return "被命中后施加状态效果（" + effects.size() + " 条）"; }
    }

    record RealDamage(Growth ratio, Growth chance, Growth bonus, Growth cap) implements UEEffect {
        @Override public String id() { return REAL_DAMAGE; }
        @Override public String describe() { return "额外造成相当于本次伤害 " + pct(ratio) + " 的真实伤害（无视护甲/保护/无敌帧）"; }
    }

    record SkipDeath(boolean clearEffects, List<AppliedEffect> effects) implements UEEffect {
        @Override public String id() { return SKIP_DEATH; }
        @Override public String describe() { return "濒死时免疫本次死亡、血量设为 1"; }
    }

    record PercentDamage(Growth ratio) implements UEEffect {
        @Override public String id() { return PERCENT_DAMAGE; }
        @Override public String describe() { return "造成伤害 +" + pct(ratio); }
    }

    record MultiJump(Growth jumps) implements UEEffect {
        @Override public String id() { return MULTI_JUMP; }
        @Override public String describe() { return "额外空中跳跃 " + describeInt(jumps) + " 段"; }
    }

    record DamageDodge(Growth chance) implements UEEffect {
        @Override public String id() { return DAMAGE_DODGE; }
        @Override public String describe() { return "被攻击时 " + pct(chance) + " 概率完全免疫本次伤害"; }
    }

    record DamageReflect(Growth chance) implements UEEffect {
        @Override public String id() { return DAMAGE_REFLECT; }
        @Override public String describe() { return "受击时 " + pct(chance) + " 概率把伤害完全反弹给攻击者"; }
    }

    record ProjectileSpeed(Growth multiplier) implements UEEffect {
        @Override public String id() { return PROJECTILE_SPEED; }
        @Override public String describe() { return "弹射物飞行速度 ×" + describeFloat(multiplier); }
    }

    record BypassIframes(Growth chance) implements UEEffect {
        @Override public String id() { return BYPASS_IFRAMES; }
        @Override public String describe() { return "命中时 " + pct(chance) + " 概率跳过目标无敌帧"; }
    }

    record StripBuffs(Growth count) implements UEEffect {
        @Override public String id() { return STRIP_BUFFS; }
        @Override public String describe() { return "命中时驱散目标 " + describeInt(count) + " 个正面状态效果"; }
    }

    record SelfVulnerability(Growth multiplier) implements UEEffect {
        @Override public String id() { return SELF_VULNERABILITY; }
        @Override public String describe() { return "自身所受伤害 +" + pct(multiplier); }
    }

    record OnBlock(DamageBack back, List<AppliedEffect> effects) implements UEEffect {
        @Override public String id() { return ON_BLOCK; }
        @Override public String describe() { return "格挡成功后触发反击 / 反伤 / 施加效果"; }
    }

    record OnShieldDisabled(DamageBack back, List<AppliedEffect> effects) implements UEEffect {
        @Override public String id() { return ON_SHIELD_DISABLED; }
        @Override public String describe() { return "盾牌被破防时触发反击 / 反伤 / 施加效果"; }
    }

    record SwapPosition(Growth chance, Activation activation) implements UEEffect {
        @Override public String id() { return SWAP_POSITION; }
        @Override public String describe() { return "命中/受击时瞬移换位"; }
    }

    record AutoPickup() implements UEEffect {
        @Override public String id() { return AUTO_PICKUP; }
        @Override public String describe() { return "背包掉出的物品立刻被原主人拾回（需在线且背包有空间）"; }
    }

    record ScalingDamage(Growth base, Growth perEntity, int maxEntities, double radius) implements UEEffect {
        @Override public String id() { return SCALING_DAMAGE; }
        @Override public String describe() { return "周围每有一个实体，伤害提高"; }

        public double multiplierFor(int level, int entities) {
            int capped = Math.min(Math.max(0, entities), this.maxEntities);
            return Math.max(0.0, this.base.at(level) + this.perEntity.at(level) * capped);
        }
    }

    record KineticDamage(Growth ratio) implements UEEffect {
        @Override public String id() { return KINETIC_DAMAGE; }
        @Override public String describe() { return "命中后追加相当于本次伤害 " + pct(ratio) + " 的动能伤害"; }
    }

    record InfernoMight(Growth multiplier) implements UEEffect {
        @Override public String id() { return INFERNO_MIGHT; }
        @Override public String describe() { return "在下界 / 火中 / 岩浆中时，攻击伤害 +" + pct(multiplier); }
    }

    record LootDuplication() implements UEEffect {
        @Override public String id() { return LOOT_DUPLICATION; }
        @Override public String describe() { return "击杀时所有战利品额外复制一份"; }
    }

    record SweepDamage(Growth perTarget, int baseTargets) implements UEEffect {
        @Override public String id() { return SWEEP_DAMAGE; }
        @Override public String describe() { return "横扫命中超过 " + baseTargets + " 个目标时，每多一个目标横扫伤害 +" + pct(perTarget); }

        public double multiplierFor(int level, int targets) {
            int extra = Math.max(0, targets - this.baseTargets);
            return 1.0 + Math.max(0.0f, this.perTarget.at(level)) * extra;
        }
    }

    enum Activation implements StringRepresentable {
        HIT("hit"), HURT("hurt"), BOTH("both");

        private final String id;

        Activation(String id) {
            this.id = id;
        }

        @Override
        public String getSerializedName() {
            return this.id;
        }

        public boolean onHit() {
            return this != HURT;
        }

        public boolean onHurt() {
            return this != HIT;
        }

        static Activation parse(@Nullable JsonElement element) {
            if (element == null) {
                return BOTH;
            }
            return switch (element.getAsString()) {
                case "hit" -> HIT;
                case "hurt" -> HURT;
                default -> BOTH;
            };
        }
    }

    @Nullable
    static UEEffect parse(JsonObject obj) {
        String type = obj.has("type") ? obj.get("type").getAsString() : "";
        return switch (type) {
            case HEMOPHAGIA -> new Hemophagia(growth(obj, "ratio", Growth.of(0.2f)));
            case DOUBLE_PROTECTION -> new DoubleProtection(growth(obj, "reduction", Growth.of(0.1f)));
            case BE_ATTACKED -> new BeAttacked(AppliedEffect.parseList(obj.get("effects")));
            case REAL_DAMAGE -> new RealDamage(
                    growth(obj, "ratio", Growth.of(0.3f)),
                    growth(obj, "chance", Growth.of(1.0f)),
                    growth(obj, "bonus", Growth.CONSTANT_ZERO),
                    growth(obj, "cap", Growth.of(1.0f)));
            case SKIP_DEATH -> {
                boolean clear = !obj.has("clear_effects") || obj.get("clear_effects").getAsBoolean();
                yield new SkipDeath(clear, AppliedEffect.parseList(obj.get("effects")));
            }
            case PERCENT_DAMAGE -> new PercentDamage(growth(obj, "ratio", Growth.of(0.2f)));
            case MULTI_JUMP -> new MultiJump(growth(obj, "jumps", Growth.of(1.0f)));
            case DAMAGE_DODGE -> new DamageDodge(growth(obj, "chance", Growth.of(0.1f)));
            case DAMAGE_REFLECT -> new DamageReflect(growth(obj, "chance", Growth.of(0.2f)));
            case PROJECTILE_SPEED -> new ProjectileSpeed(growth(obj, "multiplier", Growth.of(1.5f)));
            case BYPASS_IFRAMES -> new BypassIframes(growth(obj, "chance", Growth.of(0.5f)));
            case STRIP_BUFFS -> new StripBuffs(growth(obj, "count", Growth.of(1.0f)));
            case SELF_VULNERABILITY -> new SelfVulnerability(growth(obj, "multiplier", Growth.of(0.1f)));
            case ON_BLOCK -> new OnBlock(DamageBack.parse(obj.get("back")), AppliedEffect.parseList(obj.get("effects")));
            case ON_SHIELD_DISABLED -> new OnShieldDisabled(DamageBack.parse(obj.get("back")), AppliedEffect.parseList(obj.get("effects")));
            case SWAP_POSITION -> new SwapPosition(growth(obj, "chance", Growth.of(1.0f)), Activation.parse(obj.get("activation")));
            case AUTO_PICKUP -> new AutoPickup();
            case SCALING_DAMAGE -> new ScalingDamage(
                    growth(obj, "base", Growth.of(1.0f)),
                    growth(obj, "per_entity", Growth.of(0.1f)),
                    obj.has("max_entities") ? obj.get("max_entities").getAsInt() : 8,
                    obj.has("radius") ? obj.get("radius").getAsDouble() : 8.0);
            case KINETIC_DAMAGE -> new KineticDamage(growth(obj, "ratio", Growth.of(0.1f)));
            case INFERNO_MIGHT -> new InfernoMight(growth(obj, "multiplier", Growth.of(0.5f)));
            case LOOT_DUPLICATION -> new LootDuplication();
            case SWEEP_DAMAGE -> new SweepDamage(
                    growth(obj, "per_target", Growth.of(0.05f)),
                    obj.has("base_targets") ? obj.get("base_targets").getAsInt() : 2);
            default -> null;
        };
    }

    private static Growth growth(JsonObject obj, String key, Growth fallback) {
        return obj.has(key) ? Growth.fromJson(obj.get(key), fallback) : fallback;
    }

    static String pct(Growth growth) {
        return fmt(growth.base() * 100.0f) + "%"
                + (growth.perLevel() == 0.0f ? "" : " +" + fmt(growth.perLevel() * 100.0f) + "%/级");
    }

    static String describeInt(Growth growth) {
        return fmt(growth.base()) + (growth.perLevel() == 0.0f ? "" : " + " + fmt(growth.perLevel()) + "×(等级-1)");
    }

    static String describeFloat(Growth growth) {
        return fmt(growth.base()) + (growth.perLevel() == 0.0f ? "" : " + " + fmt(growth.perLevel()) + "×(等级-1)");
    }

    static String fmt(float value) {
        return value == Math.round(value) ? String.valueOf((long) value) : String.valueOf(value);
    }
}
