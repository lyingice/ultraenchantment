package com.lyingice.ultraenchantment.logic;

import com.lyingice.ultraenchantment.content.LineageTier;
import com.lyingice.ultraenchantment.content.StageDefinition;
import com.lyingice.ultraenchantment.registry.UEComponents;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;

/** 阶段条目查找（1.20.1：直接读 StageStore，不依赖数据包注册表）。 */
public final class StageLookup {
    private StageLookup() {}

    public static Map<ResourceLocation, StageDefinition> all() {
        return StageStore.all();
    }

    public static Optional<StageDefinition> byId(ResourceLocation stageId) {
        return Optional.ofNullable(StageStore.byId(stageId));
    }

    public static Optional<StageDefinition> currentStage(ItemStack stack, ResourceLocation root) {
        ResourceLocation stageId = UEComponents.ascensionOf(stack).stages().get(root);
        return stageId == null ? Optional.empty() : byId(stageId);
    }

    public static Map<ResourceLocation, StageDefinition> allStages(ItemStack stack) {
        Map<ResourceLocation, ResourceLocation> recorded = UEComponents.ascensionOf(stack).stages();
        if (recorded.isEmpty()) {
            return Map.of();
        }
        Map<ResourceLocation, StageDefinition> result = new LinkedHashMap<>();
        recorded.forEach((root, stageId) -> byId(stageId).ifPresent(stage -> result.put(root, stage)));
        return result;
    }

    public static Optional<ResourceLocation> stageIdOf(ResourceLocation root, LineageTier tier) {
        for (Map.Entry<ResourceLocation, StageDefinition> e : StageStore.all().entrySet()) {
            StageDefinition stage = e.getValue();
            if (stage.tier() == tier && stage.root().equals(root)) {
                return Optional.of(e.getKey());
            }
        }
        return Optional.empty();
    }

    public static Optional<StageDefinition> stageOf(ResourceLocation root, LineageTier tier) {
        return stageIdOf(root, tier).flatMap(StageLookup::byId);
    }

    public static int maxLevelOf(LineageTier tier, ResourceLocation root, int fallback) {
        for (StageDefinition stage : StageStore.list()) {
            if (stage.tier() == tier && stage.root().equals(root)) {
                return stage.definition().maxLevel();
            }
        }
        return fallback;
    }

    public static int displayLevelCap(LineageTier tier, ResourceLocation root, int vanillaMaxLevel) {
        return maxLevelOf(tier, root, Math.max(1, vanillaMaxLevel));
    }

    public static int levelLockOf(LineageTier tier, ResourceLocation root) {
        for (StageDefinition stage : StageStore.list()) {
            if (stage.tier() == tier && stage.root().equals(root)) {
                return stage.levelLock().orElse(0);
            }
        }
        return 0;
    }

    public static int effectiveCap(Enchantment ench, LineageTier tier, ResourceLocation root, int datapackMax) {
        int cap = com.lyingice.ultraenchantment.compat.apotheosis.ApothCaps.vanillaCapOf(ench, datapackMax);
        int lock = levelLockOf(tier, root);
        return lock > 0 ? Math.min(cap, lock) : cap;
    }

    public static boolean isAboveDataPackCap(LineageTier tier, ResourceLocation root, int tierLevel) {
        for (StageDefinition stage : StageStore.list()) {
            if (stage.tier() == tier && stage.root().equals(root)) {
                return tierLevel > stage.definition().maxLevel();
            }
        }
        return false;
    }

    public static Enchantment enchantment(ResourceLocation rootId) {
        return BuiltInRegistries.ENCHANTMENT.get(rootId);
    }
}
