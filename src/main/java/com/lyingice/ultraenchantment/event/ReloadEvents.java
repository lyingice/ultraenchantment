package com.lyingice.ultraenchantment.event;

import com.lyingice.ultraenchantment.compat.apotheosis.ApothCaps;
import com.lyingice.ultraenchantment.content.AscensionTier;
import com.lyingice.ultraenchantment.content.StageDefinition;
import com.lyingice.ultraenchantment.logic.StageStore;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;

/** 数据包派生缓存（1.20.1：由 StageStore 在加载后调用 refresh）。 */
public final class ReloadEvents {
    private ReloadEvents() {}

    public static final ReloadEvents INSTANCE = new ReloadEvents();
    public static final int DEFAULT_MAX_LEVEL = 5;

    private static volatile int globalMaxLevel = DEFAULT_MAX_LEVEL;
    private static volatile int apothMaxLevel = 0;
    private static volatile Map<ResourceLocation, Map<AscensionTier, Integer>> matrix = Map.of();

    public static void refresh() {
        int maxLevel = 0;
        Map<ResourceLocation, Map<AscensionTier, Integer>> found = new LinkedHashMap<>();
        for (StageDefinition stage : StageStore.list()) {
            maxLevel = Math.max(maxLevel, stage.definition().maxLevel());
            AscensionTier tier = AscensionTier.of(stage.tier()).orElse(null);
            if (tier == null) {
                continue;
            }
            found.computeIfAbsent(stage.root(), k -> new EnumMap<>(AscensionTier.class))
                    .merge(tier, stage.definition().maxLevel(), Math::max);
        }
        apothMaxLevel = ApothCaps.present() ? 0 : 0;
        globalMaxLevel = maxLevel > 0 ? maxLevel : DEFAULT_MAX_LEVEL;
        Map<ResourceLocation, Map<AscensionTier, Integer>> frozen = new LinkedHashMap<>();
        found.forEach((root, tiers) -> frozen.put(root, Map.copyOf(tiers)));
        matrix = Map.copyOf(frozen);
    }

    public static int globalMaxLevel() {
        return Math.max(1, Math.max(globalMaxLevel, apothMaxLevel));
    }

    public static Map<ResourceLocation, Map<AscensionTier, Integer>> matrix() {
        return matrix;
    }

    public static List<ResourceLocation> roots() {
        return matrix.keySet().stream().sorted().toList();
    }

    public static boolean hasTier(ResourceLocation root, AscensionTier tier) {
        Map<AscensionTier, Integer> tiers = matrix.get(root);
        return tiers != null && tiers.containsKey(tier);
    }

    public static int maxLevelOf(ResourceLocation root, AscensionTier tier, int fallback) {
        Map<AscensionTier, Integer> tiers = matrix.get(root);
        if (tiers == null) {
            return fallback;
        }
        Integer max = tiers.get(tier);
        return max == null ? fallback : max;
    }
}
