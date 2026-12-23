package com.lyingice.ultraenchantment.logic.trade;

import com.lyingice.ultraenchantment.content.AscensionTier;
import com.lyingice.ultraenchantment.event.ReloadEvents;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.enchantment.Enchantment;

/** 交易用的谱系随机池。 */
public final class LineageTradePool {
    private LineageTradePool() {}

    public static List<ResourceLocation> candidates() {
        List<ResourceLocation> roots = ReloadEvents.roots();
        if (roots.isEmpty()) {
            return List.of();
        }
        return roots.stream().filter(root -> ReloadEvents.hasTier(root, AscensionTier.ADVANCED)).toList();
    }

    public static Optional<ResourceLocation> pick(RandomSource random) {
        List<ResourceLocation> pool = candidates();
        if (pool.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(pool.get(random.nextInt(pool.size())));
    }

    public static int advancedMaxLevel(ResourceLocation root, int fallback) {
        return ReloadEvents.maxLevelOf(root, AscensionTier.ADVANCED, fallback);
    }

    public static Optional<Enchantment> enchantment(ResourceLocation id) {
        return Optional.ofNullable(BuiltInRegistries.ENCHANTMENT.get(id));
    }
}
