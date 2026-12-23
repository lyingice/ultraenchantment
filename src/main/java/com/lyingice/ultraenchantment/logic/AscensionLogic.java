package com.lyingice.ultraenchantment.logic;

import com.lyingice.ultraenchantment.content.AscensionData;
import com.lyingice.ultraenchantment.content.BookSpecs;
import com.lyingice.ultraenchantment.content.LineageTier;
import com.lyingice.ultraenchantment.content.StageDefinition;
import com.lyingice.ultraenchantment.registry.UEComponents;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

/** 铁砧进阶的判定逻辑（纯函数）。 */
public final class AscensionLogic {
    private AscensionLogic() {}

    public record Ascension(Enchantment root, ResourceLocation stageId, StageDefinition stage,
                            int level, int cost) {}

    public static void writeAscension(ItemStack stack, Enchantment root, ResourceLocation rootId,
                                      ResourceLocation stageId, int stageMaxLevel, int tierLevel) {
        AscensionData data = UEComponents.ascensionOf(stack).with(rootId, stageId, tierLevel);
        UEComponents.setAscension(stack, data);

        var table = new java.util.LinkedHashMap<>(EnchantmentHelper.getEnchantments(stack));
        EnchantmentHelperCompat.set(root, table, storedLevel(root, stageMaxLevel));
        UEComponents.setRawEnchantments(stack, table);
    }

    public static int storedLevel(Enchantment root, int stageMaxLevel) {
        return Math.max(1, Math.min(stageMaxLevel, Math.min(root.getMaxLevel(), 255)));
    }

    public static Optional<Ascension> resolveAscension(ItemStack left, BookSpecs.Ascension spec, boolean bypassGate) {
        var present = EnchantmentHelper.getEnchantments(left);
        if (present.isEmpty()) {
            return Optional.empty();
        }
        for (var entry : present.entrySet()) {
            Enchantment ench = entry.getKey();
            if (entry.getValue() <= 0) {
                continue;
            }
            ResourceLocation rootId = BuiltInRegistries.ENCHANTMENT.getKey(ench);
            if (rootId == null) {
                continue;
            }
            if (spec.isTargeted() && !spec.applicable().orElseThrow().equals(rootId)) {
                continue;
            }
            LineageTier currentTier = currentTierOf(left, rootId);
            if (currentTier != spec.fromTier()) {
                continue;
            }
            Optional<ResourceLocation> targetId = findTargetStageId(left, rootId, spec);
            if (targetId.isEmpty()) {
                continue;
            }
            StageDefinition stage = StageStore.byId(targetId.get());
            if (stage == null) {
                continue;
            }
            if (!bypassGate) {
                int tierLevel = UEComponents.ascensionOf(left).tierLevelOf(rootId);
                int gauge = currentTier == LineageTier.NATIVE ? entry.getValue() : tierLevel;
                int sourceMax = sourceMaxLevel(left, rootId, currentTier);
                if (gauge < Math.min(stage.requiredLevel(), sourceMax)) {
                    continue;
                }
            }
            return Optional.of(new Ascension(ench, targetId.get(), stage, entry.getValue(),
                    Math.max(1, stage.definition().anvilCost())));
        }
        return Optional.empty();
    }

    public static LineageTier currentTierOf(ItemStack stack, ResourceLocation rootId) {
        ResourceLocation stageId = UEComponents.ascensionOf(stack).stages().get(rootId);
        if (stageId == null) {
            return LineageTier.NATIVE;
        }
        StageDefinition stage = StageStore.byId(stageId);
        return stage == null ? LineageTier.NATIVE : stage.tier();
    }

    private static Optional<ResourceLocation> findTargetStageId(ItemStack left, ResourceLocation rootId,
                                                                 BookSpecs.Ascension spec) {
        ResourceLocation currentId = UEComponents.ascensionOf(left).stages().get(rootId);
        if (currentId != null) {
            StageDefinition current = StageStore.byId(currentId);
            if (current == null) {
                return Optional.empty();
            }
            return current.next().filter(nextId -> {
                StageDefinition next = StageStore.byId(nextId);
                return next != null && next.tier() == spec.toTier();
            });
        }
        Set<ResourceLocation> referenced = StageStore.list().stream()
                .flatMap(s -> s.next().stream())
                .collect(Collectors.toSet());
        for (var entry : StageStore.all().entrySet()) {
            StageDefinition stage = entry.getValue();
            if (stage.root().equals(rootId) && stage.tier() == spec.toTier()
                    && !referenced.contains(entry.getKey())) {
                return Optional.of(entry.getKey());
            }
        }
        return Optional.empty();
    }

    private static int sourceMaxLevel(ItemStack left, ResourceLocation rootId, LineageTier fromTier) {
        if (fromTier == LineageTier.NATIVE) {
            Enchantment ench = BuiltInRegistries.ENCHANTMENT.get(rootId);
            return ench == null ? 1 : ench.getMaxLevel();
        }
        ResourceLocation currentId = UEComponents.ascensionOf(left).stages().get(rootId);
        if (currentId == null) {
            return 1;
        }
        StageDefinition current = StageStore.byId(currentId);
        return current == null ? 1 : current.definition().maxLevel();
    }
}
