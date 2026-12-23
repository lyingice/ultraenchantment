package com.lyingice.ultraenchantment.content;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;

/**
 * 阶段条目里 {@code effects} 字段的 1.20.1 侧数据模型。
 *
 * <p>只覆盖本模组阶段数据实际用到的原版附魔效果组件与条件类型。
 * JSON 形状与 1.21.1 阶段条目保持一致，因此现有 data/ 资源不必改写。
 */
public final class StageEffects {
    private StageEffects() {}

    public enum Op { ADD, MULTIPLY, SET }

    public interface LevelValue {
        float calc(int level);

        static LevelValue parse(JsonElement element) {
            if (element == null || element.isJsonNull()) {
                return new Constant(0.0f);
            }
            if (element.isJsonPrimitive()) {
                return new Constant(element.getAsFloat());
            }
            JsonObject obj = element.getAsJsonObject();
            String type = obj.has("type") ? obj.get("type").getAsString() : "";
            if (type.endsWith("linear")) {
                float base = obj.has("base") ? obj.get("base").getAsFloat() : 0.0f;
                float per = obj.has("per_level_above_first") ? obj.get("per_level_above_first").getAsFloat() : 0.0f;
                return new Linear(base, per);
            }
            if (type.endsWith("constant")) {
                return new Constant(obj.has("value") ? obj.get("value").getAsFloat() : 0.0f);
            }
            if (type.endsWith("fraction")) {
                LevelValue num = parse(obj.get("numerator"));
                LevelValue den = parse(obj.get("denominator"));
                return new Fraction(num, den);
            }
            if (type.endsWith("clamped")) {
                float min = obj.has("min") ? obj.get("min").getAsFloat() : Float.NEGATIVE_INFINITY;
                float max = obj.has("max") ? obj.get("max").getAsFloat() : Float.POSITIVE_INFINITY;
                return new Clamped(parse(obj.get("value")), min, max);
            }
            // 未知类型按 0 处理（保持加载不崩）。
            return new Constant(0.0f);
        }
    }

    public record Constant(float value) implements LevelValue {
        @Override
        public float calc(int level) {
            return this.value;
        }
    }

    public record Linear(float base, float perLevel) implements LevelValue {
        @Override
        public float calc(int level) {
            return this.base + this.perLevel * Math.max(0, level - 1);
        }
    }

    public record Fraction(LevelValue numerator, LevelValue denominator) implements LevelValue {
        @Override
        public float calc(int level) {
            float d = this.denominator.calc(level);
            return d == 0.0f ? 0.0f : this.numerator.calc(level) / d;
        }
    }

    public record Clamped(LevelValue value, float min, float max) implements LevelValue {
        @Override
        public float calc(int level) {
            return Math.max(this.min, Math.min(this.max, this.value.calc(level)));
        }
    }

    public record ValueEffect(Op op, LevelValue value) {
        public float apply(int level, RandomSource random, float current) {
            return switch (this.op) {
                case ADD -> current + this.value.calc(level);
                case MULTIPLY -> current * this.value.calc(level);
                case SET -> this.value.calc(level);
            };
        }

        @Nullable
        public static ValueEffect parse(JsonElement element) {
            if (element == null || !element.isJsonObject()) {
                return null;
            }
            JsonObject obj = element.getAsJsonObject();
            String type = obj.has("type") ? obj.get("type").getAsString() : "";
            if (type.endsWith("add")) {
                return new ValueEffect(Op.ADD, LevelValue.parse(obj.get("value")));
            }
            if (type.endsWith("multiply")) {
                return new ValueEffect(Op.MULTIPLY, LevelValue.parse(obj.get("factor")));
            }
            if (type.endsWith("set")) {
                return new ValueEffect(Op.SET, LevelValue.parse(obj.get("value")));
            }
            return null;
        }
    }

    /** 一条带可选条件的值效果条目。 */
    public record ConditionalValue(ValueEffect effect, @Nullable Condition condition) {
        public float apply(int level, RandomSource random, float current, Context ctx) {
            if (this.condition != null && !this.condition.test(ctx, level, random)) {
                return current;
            }
            return this.effect.apply(level, random, current);
        }
    }

    /** item_damage 的 remove_binomial 条目：按概率抵消每一点耐久损伤。 */
    public record ConditionalBinomial(LevelValue chance, @Nullable Condition condition) {
        public float apply(int level, RandomSource random, float current, Context ctx) {
            if (this.condition != null && !this.condition.test(ctx, level, random)) {
                return current;
            }
            float p = this.chance.calc(level);
            int removed = 0;
            for (int i = 0; (float) i < current; i++) {
                if (random.nextFloat() < p) {
                    removed++;
                }
            }
            return current - removed;
        }
    }

    public record ConditionalUnit(@Nullable Condition condition) {
        public boolean test(Context ctx, int level, RandomSource random) {
            return this.condition == null || this.condition.test(ctx, level, random);
        }
    }

    public record AttributeEntry(ResourceLocation id, ResourceLocation attribute, LevelValue amount,
                                 AttributeOperation op) {
        public float value(int level) {
            return this.amount.calc(level);
        }
    }

    public enum AttributeOperation {
        ADD_VALUE, ADD_MULTIPLIED_BASE, ADD_MULTIPLIED_TOTAL;

        public static AttributeOperation parse(String raw) {
            return switch (raw) {
                case "add_multiplied_base" -> ADD_MULTIPLIED_BASE;
                case "add_multiplied_total" -> ADD_MULTIPLIED_TOTAL;
                default -> ADD_VALUE;
            };
        }
    }

    public enum EnchantmentTarget {
        ATTACKER, VICTIM, DAMAGING_ENTITY;

        public static EnchantmentTarget parse(String raw, EnchantmentTarget fallback) {
            if (raw == null) {
                return fallback;
            }
            return switch (raw) {
                case "attacker" -> ATTACKER;
                case "victim" -> VICTIM;
                case "damaging_entity" -> DAMAGING_ENTITY;
                default -> fallback;
            };
        }
    }

    public sealed interface EntityEffect permits Ignite, ApplyMobEffect, AllOfEntity, DamageEntity, DamageItem {
        void apply(int level, Context ctx, Entity target);
    }

    public record Ignite(LevelValue duration) implements EntityEffect {
        @Override
        public void apply(int level, Context ctx, Entity target) {
            int seconds = (int) Math.floor(this.duration.calc(level));
            if (seconds > 0) {
                target.setSecondsOnFire(seconds);
            }
        }
    }

    public record ApplyMobEffect(MobEffect effect, LevelValue minDuration, LevelValue maxDuration,
                                 LevelValue minAmplifier, LevelValue maxAmplifier) implements EntityEffect {
        @Override
        public void apply(int level, Context ctx, Entity target) {
            if (!(target instanceof LivingEntity living)) {
                return;
            }
            RandomSource random = living.getRandom();
            float minD = this.minDuration.calc(level);
            float maxD = this.maxDuration.calc(level);
            float minA = this.minAmplifier.calc(level);
            float maxA = this.maxAmplifier.calc(level);
            float d = minD + random.nextFloat() * (maxD - minD);
            int duration = Math.round(d * 20.0f);
            int amp = Math.max(0, Math.round(minA + random.nextFloat() * (maxA - minA)));
            living.addEffect(new net.minecraft.world.effect.MobEffectInstance(this.effect, duration, amp));
        }
    }

    public record AllOfEntity(List<EntityEffect> effects) implements EntityEffect {
        @Override
        public void apply(int level, Context ctx, Entity target) {
            for (EntityEffect effect : this.effects) {
                effect.apply(level, ctx, target);
            }
        }
    }

    public record DamageEntity(LevelValue minDamage, LevelValue maxDamage, ResourceLocation damageType) implements EntityEffect {
        @Override
        public void apply(int level, Context ctx, Entity target) {
            float min = this.minDamage.calc(level);
            float max = this.maxDamage.calc(level);
            float amount = min + target.level().getRandom().nextFloat() * (max - min);
            net.minecraft.core.Holder<net.minecraft.world.damagesource.DamageType> type =
                    target.level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
                            .getHolderOrThrow(net.minecraft.resources.ResourceKey.create(Registries.DAMAGE_TYPE, this.damageType));
            Entity owner = ctx.itemOwner != null ? ctx.itemOwner : ctx.attacker;
            DamageSource source = new DamageSource(type, owner);
            target.hurt(source, amount);
        }
    }

    public record DamageItem(LevelValue amount) implements EntityEffect {
        @Override
        public void apply(int level, Context ctx, Entity target) {
            int damage = (int) this.amount.calc(level);
            if (damage <= 0 || ctx.tool == null || ctx.tool.isEmpty()) {
                return;
            }
            LivingEntity owner = ctx.itemOwner != null ? ctx.itemOwner : ctx.attacker;
            net.minecraft.world.entity.EquipmentSlot slot = ctx.toolSlot;
            ctx.tool.hurtAndBreak(damage, owner, e -> {
                if (slot != null) {
                    e.broadcastBreakEvent(slot);
                }
            });
        }
    }

    public record PostAttack(EnchantmentTarget enchanted, EnchantmentTarget affected,
                             EntityEffect effect, @Nullable Condition condition) {
        public boolean matches(Context ctx, int level, RandomSource random) {
            return this.condition == null || this.condition.test(ctx, level, random);
        }
    }

    public interface Condition {
        boolean test(Context ctx, int level, RandomSource random);

        static Condition parse(@Nullable JsonElement element) {
            if (element == null || element.isJsonNull()) {
                return null;
            }
            if (!element.isJsonObject()) {
                return (ctx, level, random) -> false;
            }
            JsonObject obj = element.getAsJsonObject();
            String type = obj.has("condition") ? obj.get("condition").getAsString() : "";
            return switch (type) {
                case "minecraft:all_of", "all_of" -> new AllOf(parseList(obj.getAsJsonArray("terms")));
                case "minecraft:inverted", "inverted" -> new Inverted(parse(obj.get("term")));
                case "minecraft:random_chance", "random_chance" -> new RandomChance(parseChance(obj.get("chance")));
                case "minecraft:entity_properties", "entity_properties" -> new EntityProperties(
                        obj.has("entity") ? obj.get("entity").getAsString() : "this",
                        parseEntityPredicate(obj.getAsJsonObject("predicate")));
                case "minecraft:match_tool", "match_tool" -> new MatchTool(parseToolItems(obj.getAsJsonObject("predicate")));
                case "minecraft:damage_source_properties", "damage_source_properties" ->
                        DamageSourceProperties.parse(obj.getAsJsonObject("predicate"));
                default -> (ctx, level, random) -> false;
            };
        }

        private static List<Condition> parseList(@Nullable JsonArray array) {
            List<Condition> out = new ArrayList<>();
            if (array != null) {
                for (JsonElement e : array) {
                    Condition c = parse(e);
                    if (c != null) {
                        out.add(c);
                    }
                }
            }
            return out;
        }

        private static EntityPredicate parseEntityPredicate(@Nullable JsonObject obj) {
            if (obj == null || !obj.has("type")) {
                return new EntityPredicate(null);
            }
            JsonElement type = obj.get("type");
            if (type.isJsonPrimitive()) {
                return new EntityPredicate(type.getAsString());
            }
            return new EntityPredicate(null);
        }

        private static List<String> parseToolItems(@Nullable JsonObject obj) {
            if (obj == null || !obj.has("items")) {
                return List.of();
            }
            JsonElement items = obj.get("items");
            List<String> out = new ArrayList<>();
            if (items.isJsonPrimitive()) {
                out.add(items.getAsString());
            } else if (items.isJsonArray()) {
                for (JsonElement e : items.getAsJsonArray()) {
                    if (e.isJsonPrimitive()) {
                        out.add(e.getAsString());
                    }
                }
            }
            return out;
        }

        private static Chance parseChance(@Nullable JsonElement element) {
            if (element == null || element.isJsonNull()) {
                return new Chance.Fixed(0.0f);
            }
            if (element.isJsonPrimitive()) {
                return new Chance.Fixed(element.getAsFloat());
            }
            JsonObject obj = element.getAsJsonObject();
            String type = obj.has("type") ? obj.get("type").getAsString() : "";
            if (type.endsWith("enchantment_level")) {
                return new Chance.Enchanted(LevelValue.parse(obj.get("amount")));
            }
            if (obj.has("value")) {
                return new Chance.Fixed(obj.get("value").getAsFloat());
            }
            return new Chance.Fixed(0.0f);
        }
    }

    public sealed interface Chance permits Chance.Fixed, Chance.Enchanted {
        float chance(int level);

        record Fixed(float value) implements Chance {
            @Override
            public float chance(int level) {
                return this.value;
            }
        }

        record Enchanted(LevelValue amount) implements Chance {
            @Override
            public float chance(int level) {
                return this.amount.calc(level);
            }
        }
    }

    public record AllOf(List<Condition> terms) implements Condition {
        @Override
        public boolean test(Context ctx, int level, RandomSource random) {
            for (Condition c : this.terms) {
                if (!c.test(ctx, level, random)) {
                    return false;
                }
            }
            return true;
        }
    }

    public record Inverted(Condition term) implements Condition {
        @Override
        public boolean test(Context ctx, int level, RandomSource random) {
            return !this.term.test(ctx, level, random);
        }
    }

    public record RandomChance(Chance chance) implements Condition {
        @Override
        public boolean test(Context ctx, int level, RandomSource random) {
            return random.nextFloat() < this.chance.chance(level);
        }
    }

    public record EntityPredicate(@Nullable String type) {}

    public record EntityProperties(String target, EntityPredicate predicate) implements Condition {
        @Override
        public boolean test(Context ctx, int level, RandomSource random) {
            Entity entity = ctx.resolveEntity(this.target);
            String type = this.predicate.type();
            if (type == null || type.isEmpty()) {
                return entity != null;
            }
            if (type.startsWith("#")) {
                ResourceLocation id = ResourceLocation.tryParse(type.substring(1));
                if (id == null) {
                    return false;
                }
                MobType mobType = ctx.mobType;
                if (mobType == null && entity instanceof LivingEntity livingForType) {
                    mobType = livingForType.getMobType();
                }
                if (mobType != null) {
                    if (id.getPath().equals("sensitive_to_bane_of_arthropods")) {
                        return mobType == MobType.ARTHROPOD;
                    }
                    if (id.getPath().equals("sensitive_to_smite") || id.getPath().equals("undead")) {
                        return mobType == MobType.UNDEAD;
                    }
                    if (id.getPath().equals("sensitive_to_impaling")) {
                        return mobType == MobType.WATER;
                    }
                }
                if (id.getPath().equals("arrows")) {
                    return entity instanceof AbstractArrow;
                }
                return entity != null && entity.getType().is(TagKey.create(Registries.ENTITY_TYPE, id));
            }
            ResourceLocation id = ResourceLocation.tryParse(type);
            if (id == null || entity == null) {
                return false;
            }
            if (id.getPath().equals("player")) {
                return entity instanceof Player;
            }
            ResourceLocation actual = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
            return id.equals(actual);
        }
    }

    public record MatchTool(List<String> items) implements Condition {
        @Override
        public boolean test(Context ctx, int level, RandomSource random) {
            if (ctx.tool == null || ctx.tool.isEmpty()) {
                return false;
            }
            for (String raw : this.items) {
                if (raw.startsWith("#")) {
                    ResourceLocation id = ResourceLocation.tryParse(raw.substring(1));
                    if (id != null) {
                        if (id.getNamespace().equals("minecraft") && id.getPath().equals("enchantable/armor")
                                && ctx.tool.getItem() instanceof net.minecraft.world.item.ArmorItem) {
                            return true;
                        }
                        if (ctx.tool.is(TagKey.create(Registries.ITEM, id))) {
                            return true;
                        }
                    }
                } else {
                    ResourceLocation id = ResourceLocation.tryParse(raw);
                    if (id != null && id.equals(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(ctx.tool.getItem()))) {
                        return true;
                    }
                }
            }
            return false;
        }
    }

    public record TagExpectation(ResourceLocation id, boolean expected) {}

    public record DamageSourceProperties(@Nullable Boolean isDirect, List<TagExpectation> tags) implements Condition {
        @Nullable
        public static DamageSourceProperties parse(@Nullable JsonObject obj) {
            if (obj == null) {
                return null;
            }
            Boolean isDirect = obj.has("is_direct") ? obj.get("is_direct").getAsBoolean() : null;
            List<TagExpectation> tags = new ArrayList<>();
            if (obj.has("tags") && obj.get("tags").isJsonArray()) {
                for (JsonElement e : obj.getAsJsonArray("tags")) {
                    if (!e.isJsonObject()) {
                        continue;
                    }
                    JsonObject o = e.getAsJsonObject();
                    ResourceLocation id = ResourceLocation.tryParse(o.has("id") ? o.get("id").getAsString() : "");
                    boolean expected = !o.has("expected") || o.get("expected").getAsBoolean();
                    if (id != null) {
                        tags.add(new TagExpectation(id, expected));
                    }
                }
            }
            return new DamageSourceProperties(isDirect, tags);
        }

        @Override
        public boolean test(Context ctx, int level, RandomSource random) {
            DamageSource source = ctx.source;
            if (source == null) {
                return false;
            }
            if (this.isDirect != null) {
                boolean direct = source.getEntity() != null && source.getEntity() == source.getDirectEntity();
                if (direct != this.isDirect) {
                    return false;
                }
            }
            for (TagExpectation tag : this.tags) {
                boolean present = source.is(TagKey.create(Registries.DAMAGE_TYPE, tag.id()));
                if (present != tag.expected()) {
                    return false;
                }
            }
            return true;
        }
    }

    /** 条件求值上下文。 */
    public static final class Context {
        public LivingEntity thisEntity;
        public LivingEntity attacker;
        public Entity directAttacker;
        public DamageSource source;
        public ItemStack tool = ItemStack.EMPTY;
        public net.minecraft.world.entity.EquipmentSlot toolSlot;
        public LivingEntity itemOwner;
        public MobType mobType;

        public Entity resolveEntity(String target) {
            return switch (target) {
                case "this", "victim" -> this.thisEntity;
                case "attacker", "killer" -> this.attacker != null ? this.attacker : this.directAttacker;
                case "direct_attacker", "direct_killer" -> this.directAttacker;
                default -> null;
            };
        }

        public static Context empty() {
            return new Context();
        }
    }

    // ── 具体效果容器 ────────────────────────────────────────────────────

    public record Data(
            List<ConditionalValue> damage,
            List<ConditionalValue> knockback,
            List<ConditionalValue> armorEffectiveness,
            List<ConditionalValue> damageProtection,
            List<ConditionalValue> mobExperience,
            List<ConditionalValue> blockExperience,
            List<ConditionalValue> projectileCount,
            List<ConditionalValue> projectileSpread,
            List<ConditionalValue> projectilePiercing,
            List<ConditionalValue> fishingLuckBonus,
            List<ConditionalValue> fishingTimeReduction,
            List<ConditionalValue> repairWithXp,
            List<ConditionalValue> ammoUse,
            List<ConditionalBinomial> itemDamage,
            List<ConditionalValue> equipmentDrops,
            List<ConditionalUnit> damageImmunity,
            List<AttributeEntry> attributes,
            List<PostAttack> postAttack,
            List<ConditionalIgnite> projectileSpawned,
            @Nullable ValueEffect tridentSpinAttackStrength) {

        public static final Data EMPTY = new Data(List.of(), List.of(), List.of(), List.of(), List.of(),
                List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(),
                List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), null);

        public boolean isEmpty() {
            return this.damage.isEmpty() && this.knockback.isEmpty() && this.armorEffectiveness.isEmpty()
                    && this.damageProtection.isEmpty() && this.mobExperience.isEmpty() && this.blockExperience.isEmpty()
                    && this.projectileCount.isEmpty() && this.projectileSpread.isEmpty()
                    && this.projectilePiercing.isEmpty() && this.fishingLuckBonus.isEmpty()
                    && this.fishingTimeReduction.isEmpty() && this.repairWithXp.isEmpty()
                    && this.ammoUse.isEmpty() && this.itemDamage.isEmpty() && this.damageImmunity.isEmpty()
                    && this.attributes.isEmpty() && this.postAttack.isEmpty() && this.equipmentDrops.isEmpty()
                    && this.projectileSpawned.isEmpty() && this.tridentSpinAttackStrength == null;
        }
    }

    public static Data parse(@Nullable JsonObject effects) {
        if (effects == null || effects.size() == 0) {
            return Data.EMPTY;
        }
        List<ConditionalValue> damage = parseValueList(effects.get("minecraft:damage"));
        List<ConditionalValue> knockback = parseValueList(effects.get("minecraft:knockback"));
        List<ConditionalValue> armor = parseValueList(effects.get("minecraft:armor_effectiveness"));
        List<ConditionalValue> protection = parseValueList(effects.get("minecraft:damage_protection"));
        List<ConditionalValue> mobXp = parseValueList(effects.get("minecraft:mob_experience"));
        List<ConditionalValue> blockXp = parseValueList(effects.get("minecraft:block_experience"));
        List<ConditionalValue> projCount = parseValueList(effects.get("minecraft:projectile_count"));
        List<ConditionalValue> projSpread = parseValueList(effects.get("minecraft:projectile_spread"));
        List<ConditionalValue> projPiercing = parseValueList(effects.get("minecraft:projectile_piercing"));
        List<ConditionalValue> fishingLuck = parseValueList(effects.get("minecraft:fishing_luck_bonus"));
        List<ConditionalValue> fishingTime = parseValueList(effects.get("minecraft:fishing_time_reduction"));
        List<ConditionalValue> repair = parseValueList(effects.get("minecraft:repair_with_xp"));
        List<ConditionalValue> ammo = parseValueList(effects.get("minecraft:ammo_use"));
        List<ConditionalBinomial> itemDamage = parseBinomialList(effects.get("minecraft:item_damage"));
        List<ConditionalUnit> immunity = parseUnitList(effects.get("minecraft:damage_immunity"));
        List<ConditionalValue> equipmentDrops = parseValueList(effects.get("minecraft:equipment_drops"));
        List<AttributeEntry> attrs = parseAttributes(effects.get("minecraft:attributes"));
        List<PostAttack> post = parsePostAttack(effects.get("minecraft:post_attack"));
        List<ConditionalIgnite> projSpawned = parseProjectileSpawned(effects.get("minecraft:projectile_spawned"));
        ValueEffect tridentSpin = null;
        if (effects.has("minecraft:trident_spin_attack_strength")) {
            tridentSpin = ValueEffect.parse(effects.get("minecraft:trident_spin_attack_strength"));
        }
        return new Data(damage, knockback, armor, protection, mobXp, blockXp, projCount, projSpread,
                projPiercing, fishingLuck, fishingTime, repair, ammo, itemDamage, equipmentDrops, immunity, attrs,
                post, projSpawned, tridentSpin);
    }

    public record ConditionalIgnite(LevelValue duration, @Nullable Condition condition) {
        public void apply(int level, RandomSource random, Context ctx, Entity target) {
            if (this.condition != null && !this.condition.test(ctx, level, random)) {
                return;
            }
            int seconds = (int) Math.floor(this.duration.calc(level));
            if (seconds > 0) {
                target.setSecondsOnFire(seconds);
            }
        }
    }

    private static List<ConditionalIgnite> parseProjectileSpawned(@Nullable JsonElement element) {
        List<ConditionalIgnite> out = new ArrayList<>();
        if (element == null || !element.isJsonArray()) {
            return out;
        }
        for (JsonElement e : element.getAsJsonArray()) {
            if (!e.isJsonObject()) {
                continue;
            }
            JsonObject obj = e.getAsJsonObject();
            JsonElement eff = obj.get("effect");
            if (eff == null || !eff.isJsonObject()) {
                continue;
            }
            JsonObject effect = eff.getAsJsonObject();
            String type = effect.has("type") ? effect.get("type").getAsString() : "";
            if (type.endsWith("ignite")) {
                out.add(new ConditionalIgnite(LevelValue.parse(effect.get("duration")),
                        Condition.parse(obj.get("requirements"))));
            }
        }
        return out;
    }

    private static List<ConditionalValue> parseValueList(@Nullable JsonElement element) {
        List<ConditionalValue> out = new ArrayList<>();
        if (element == null || element.isJsonNull()) {
            return out;
        }
        JsonArray array = element.isJsonArray() ? element.getAsJsonArray() : new JsonArray();
        if (!element.isJsonArray()) {
            array.add(element);
        }
        for (JsonElement e : array) {
            if (!e.isJsonObject()) {
                continue;
            }
            JsonObject obj = e.getAsJsonObject();
            ValueEffect effect = ValueEffect.parse(obj.get("effect"));
            if (effect != null) {
                out.add(new ConditionalValue(effect, Condition.parse(obj.get("requirements"))));
            }
        }
        return out;
    }

    private static List<ConditionalBinomial> parseBinomialList(@Nullable JsonElement element) {
        List<ConditionalBinomial> out = new ArrayList<>();
        if (element == null || !element.isJsonArray()) {
            return out;
        }
        for (JsonElement e : element.getAsJsonArray()) {
            if (!e.isJsonObject()) {
                continue;
            }
            JsonObject obj = e.getAsJsonObject();
            JsonObject effect = obj.has("effect") && obj.get("effect").isJsonObject()
                    ? obj.getAsJsonObject("effect") : null;
            if (effect == null) {
                continue;
            }
            String type = effect.has("type") ? effect.get("type").getAsString() : "";
            if (type.endsWith("remove_binomial")) {
                out.add(new ConditionalBinomial(LevelValue.parse(effect.get("chance")),
                        Condition.parse(obj.get("requirements"))));
            }
        }
        return out;
    }

    private static List<ConditionalUnit> parseUnitList(@Nullable JsonElement element) {
        List<ConditionalUnit> out = new ArrayList<>();
        if (element == null || !element.isJsonArray()) {
            return out;
        }
        for (JsonElement e : element.getAsJsonArray()) {
            if (!e.isJsonObject()) {
                continue;
            }
            out.add(new ConditionalUnit(Condition.parse(e.getAsJsonObject().get("requirements"))));
        }
        return out;
    }

    private static List<AttributeEntry> parseAttributes(@Nullable JsonElement element) {
        List<AttributeEntry> out = new ArrayList<>();
        if (element == null || !element.isJsonArray()) {
            return out;
        }
        for (JsonElement e : element.getAsJsonArray()) {
            if (!e.isJsonObject()) {
                continue;
            }
            JsonObject obj = e.getAsJsonObject();
            ResourceLocation id = ResourceLocation.tryParse(stringOr(obj, "id", ""));
            ResourceLocation attr = ResourceLocation.tryParse(stringOr(obj, "attribute", ""));
            if (id == null || attr == null) {
                continue;
            }
            out.add(new AttributeEntry(id, attr, LevelValue.parse(obj.get("amount")),
                    AttributeOperation.parse(stringOr(obj, "operation", "add_value"))));
        }
        return out;
    }

    private static List<PostAttack> parsePostAttack(@Nullable JsonElement element) {
        List<PostAttack> out = new ArrayList<>();
        if (element == null || !element.isJsonArray()) {
            return out;
        }
        for (JsonElement e : element.getAsJsonArray()) {
            if (!e.isJsonObject()) {
                continue;
            }
            JsonObject obj = e.getAsJsonObject();
            EntityEffect effect = parseEntityEffect(obj.get("effect"));
            if (effect == null) {
                continue;
            }
            EnchantmentTarget enchanted = EnchantmentTarget.parse(stringOr(obj, "enchanted", "attacker"),
                    EnchantmentTarget.ATTACKER);
            EnchantmentTarget affected = EnchantmentTarget.parse(stringOr(obj, "affected", "victim"),
                    EnchantmentTarget.VICTIM);
            out.add(new PostAttack(enchanted, affected, effect, Condition.parse(obj.get("requirements"))));
        }
        return out;
    }

    @Nullable
    private static EntityEffect parseEntityEffect(@Nullable JsonElement element) {
        if (element == null || !element.isJsonObject()) {
            return null;
        }
        JsonObject obj = element.getAsJsonObject();
        String type = stringOr(obj, "type", "");
        if (type.endsWith("ignite")) {
            return new Ignite(LevelValue.parse(obj.get("duration")));
        }
        if (type.endsWith("apply_mob_effect")) {
            ResourceLocation id = ResourceLocation.tryParse(stringOr(obj, "to_apply", ""));
            if (id == null) {
                return null;
            }
            MobEffect effect = net.minecraft.core.registries.BuiltInRegistries.MOB_EFFECT.get(id);
            if (effect == null) {
                return null;
            }
            return new ApplyMobEffect(effect,
                    LevelValue.parse(obj.get("min_duration")), LevelValue.parse(obj.get("max_duration")),
                    LevelValue.parse(obj.get("min_amplifier")), LevelValue.parse(obj.get("max_amplifier")));
        }
        if (type.endsWith("all_of")) {
            List<EntityEffect> list = new ArrayList<>();
            if (obj.has("effects") && obj.get("effects").isJsonArray()) {
                for (JsonElement child : obj.getAsJsonArray("effects")) {
                    EntityEffect e = parseEntityEffect(child);
                    if (e != null) {
                        list.add(e);
                    }
                }
            }
            return new AllOfEntity(list);
        }
        if (type.endsWith("damage_entity")) {
            ResourceLocation damageType = ResourceLocation.tryParse(stringOr(obj, "damage_type", "minecraft:thorns"));
            if (damageType == null) {
                return null;
            }
            return new DamageEntity(LevelValue.parse(obj.get("min_damage")),
                    LevelValue.parse(obj.get("max_damage")), damageType);
        }
        if (type.endsWith("damage_item")) {
            return new DamageItem(LevelValue.parse(obj.get("amount")));
        }
        return null;
    }

    private static String stringOr(JsonObject obj, String key, String fallback) {
        return obj.has(key) && obj.get(key).isJsonPrimitive() ? obj.get(key).getAsString() : fallback;
    }
}
