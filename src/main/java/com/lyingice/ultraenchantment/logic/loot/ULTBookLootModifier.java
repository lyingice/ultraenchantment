package com.lyingice.ultraenchantment.logic.loot;

import com.lyingice.ultraenchantment.content.AscensionTier;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.util.Optional;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraftforge.common.loot.IGlobalLootModifier;
import net.minecraftforge.common.loot.LootModifier;

/** 往战利品里追加一本进阶附魔书（Forge Global Loot Modifier）。 */
public class ULTBookLootModifier extends LootModifier {

    public static final Codec<ULTBookLootModifier> CODEC = RecordCodecBuilder.create(inst -> codecStart(inst)
            .and(Codec.STRING.fieldOf("source").forGetter(m -> m.source.name()))
            .and(Codec.DOUBLE.optionalFieldOf("chance", 1.0D).forGetter(m -> m.chance))
            .apply(inst, (conditions, sourceName, chance) ->
                    new ULTBookLootModifier(conditions, parseSource(sourceName), chance)));

    private final LootTierWeights.LootSource source;
    private final double chance;

    public ULTBookLootModifier(LootItemCondition[] conditions, LootTierWeights.LootSource source, double chance) {
        super(conditions);
        this.source = source;
        this.chance = chance;
    }

    private static LootTierWeights.LootSource parseSource(String name) {
        try {
            return LootTierWeights.LootSource.valueOf(name);
        } catch (IllegalArgumentException e) {
            return LootTierWeights.LootSource.COMMON;
        }
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> generatedLoot, LootContext context) {
        try {
            RandomSource random = context.getRandom();
            if (this.chance < 1.0D && random.nextDouble() >= this.chance) {
                return generatedLoot;
            }
            Optional<AscensionTier> tier = LootTierWeights.roll(random, this.source);
            if (tier.isEmpty()) {
                return generatedLoot;
            }
            LootBookFactory.roll(random, tier.get()).ifPresent(generatedLoot::add);
        } catch (Throwable t) {
            com.lyingice.ultraenchantment.Ultraenchantment.LOGGER.debug(
                    "[loot] 进阶附魔书掉落失败，已跳过：{}", t.toString());
        }
        return generatedLoot;
    }

    @Override
    public Codec<? extends IGlobalLootModifier> codec() {
        return CODEC;
    }

    public LootTierWeights.LootSource source() {
        return this.source;
    }

    public double chance() {
        return this.chance;
    }

    public static ULTBookLootModifier of(LootTierWeights.LootSource source, double chance, LootItemCondition... conditions) {
        return new ULTBookLootModifier(conditions, source, chance);
    }
}
