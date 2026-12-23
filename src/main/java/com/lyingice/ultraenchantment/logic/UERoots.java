package com.lyingice.ultraenchantment.logic;

import com.lyingice.ultraenchantment.content.LineageTier;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.enchantment.Enchantment;

/** 「这个附魔属于哪条谱系」：1.20.1 中附魔本身就是注册表条目，本源即附魔 id。 */
public final class UERoots {
    private UERoots() {}

    public static Optional<ResourceLocation> rootOf(@Nullable Enchantment enchantment) {
        if (enchantment == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(BuiltInRegistries.ENCHANTMENT.getKey(enchantment));
    }

    public static Optional<ResourceKey<Enchantment>> keyOf(@Nullable Enchantment enchantment) {
        if (enchantment == null) {
            return Optional.empty();
        }
        return BuiltInRegistries.ENCHANTMENT.getResourceKey(enchantment);
    }

    public static int tierOfStage(ResourceLocation stageId) {
        return ProtectionLogic.tierOfStageId(stageId).ordinal() + 1;
    }

    public static Optional<LineageTier> lineageTier(int tier) {
        LineageTier[] values = LineageTier.values();
        return tier >= 0 && tier < values.length ? Optional.of(values[tier]) : Optional.empty();
    }
}
