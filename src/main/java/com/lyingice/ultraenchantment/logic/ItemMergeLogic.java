package com.lyingice.ultraenchantment.logic;

import com.lyingice.ultraenchantment.api.event.UltraEnchantTierUpgradeEvent;
import com.lyingice.ultraenchantment.content.AscensionData;
import com.lyingice.ultraenchantment.content.AscensionTier;
import com.lyingice.ultraenchantment.content.LineageTier;
import com.lyingice.ultraenchantment.content.StageDefinition;
import com.lyingice.ultraenchantment.registry.UEComponents;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

/** 装备层同名合并。 */
public final class ItemMergeLogic {
    private ItemMergeLogic() {}

    public record Merge(ItemStack output, int cost) {}

    public static Optional<Merge> merge(ItemStack left, ItemStack right, String name) {
        if (left.isEmpty() || right.isEmpty()) {
            return Optional.empty();
        }
        if (!left.is(right.getItem()) || !left.isDamageableItem() || left.is(Items.ENCHANTED_BOOK)) {
            return Optional.empty();
        }
        AscensionData leftData = UEComponents.ascensionOf(left);
        AscensionData rightData = UEComponents.ascensionOf(right);
        if (leftData.isEmpty() || rightData.isEmpty()) {
            return Optional.empty();
        }
        ItemStack out = left.copy();
        int i = 0;
        // 耐久
        int remainingLeft = left.getMaxDamage() - left.getDamageValue();
        int remainingRight = right.getMaxDamage() - right.getDamageValue();
        int bonus = remainingRight + left.getMaxDamage() * 12 / 100;
        int repaired = remainingLeft + bonus;
        int newDamage = left.getMaxDamage() - repaired;
        if (newDamage < 0) {
            newDamage = 0;
        }
        if (newDamage < out.getDamageValue()) {
            out.setDamageValue(newDamage);
            i += 2;
        }
        // 附魔合并
        Map<Enchantment, Integer> table = new LinkedHashMap<>(EnchantmentHelper.getEnchantments(out));
        Map<Enchantment, Integer> rightTable = EnchantmentHelper.getEnchantments(right);
        boolean anyApplied = false;
        boolean anyRejected = false;
        for (Map.Entry<Enchantment, Integer> entry : rightTable.entrySet()) {
            Enchantment ench = entry.getKey();
            int rightLevel = entry.getValue();
            int leftLevel = table.getOrDefault(ench, 0);
            int merged = leftLevel == rightLevel ? rightLevel + 1 : Math.max(rightLevel, leftLevel);
            boolean ok = ench.canEnchant(left);
            for (Enchantment other : table.keySet()) {
                if (other != ench && !ench.isCompatibleWith(other)) {
                    ok = false;
                    i++;
                }
            }
            if (!ok) {
                anyRejected = true;
                continue;
            }
            anyApplied = true;
            if (merged > ench.getMaxLevel()) {
                merged = ench.getMaxLevel();
            }
            table.put(ench, merged);
            i += EnchantmentHelperCompat.anvilCost(ench) * merged;
        }
        if (anyRejected && !anyApplied) {
            return Optional.empty();
        }
        UEComponents.setRawEnchantments(out, table);

        // 阶段记录合并
        AscensionData mergedData = leftData;
        for (Map.Entry<ResourceLocation, AscensionData.Record> entry : rightData.lineages().entrySet()) {
            ResourceLocation root = entry.getKey();
            AscensionData.Record fromRight = entry.getValue();
            AscensionData.Record current = leftData.lineages().get(root);
            if (current == null) {
                continue;
            }
            AscensionTier leftTier = ProtectionLogic.tierOfStageId(current.stage());
            AscensionTier rightTier = ProtectionLogic.tierOfStageId(fromRight.stage());
            if (leftTier != rightTier) {
                continue;
            }
            LineageTier tier = leftTier.asLineageTier();
            int cap = StageLookup.maxLevelOf(tier, root, Math.max(current.tierLevel(), fromRight.tierLevel()));
            int target = current.tierLevel() == fromRight.tierLevel()
                    ? Math.min(current.tierLevel() + 1, Math.max(1, cap))
                    : Math.max(current.tierLevel(), fromRight.tierLevel());
            if (target == current.tierLevel()) {
                continue;
            }
            if (!UEEvents.fireTierUpgrade(out, root, null, tier.ordinal() + 1, tier.ordinal() + 1,
                    current.tierLevel(), target, UltraEnchantTierUpgradeEvent.Source.MERGE)) {
                continue;
            }
            mergedData = mergedData.withTierLevel(root, target);
            ResourceLocation stageId = StageLookup.stageIdOf(root, tier).orElse(null);
            StageDefinition stage = stageId == null ? null : StageStore.byId(stageId);
            if (stage != null) {
                i += stage.definition().anvilCost() * target;
            }
        }
        // 重命名
        if (name != null && !name.isBlank()) {
            if (!name.equals(left.getHoverName().getString())) {
                i += 1;
                out.setHoverName(net.minecraft.network.chat.Component.literal(name));
            }
        } else if (left.hasCustomHoverName()) {
            i += 1;
            out.resetHoverName();
        }
        if (i <= 0) {
            return Optional.empty();
        }
        UEComponents.setAscension(out, mergedData);
        int priorLeft = getRepairCost(left);
        int priorRight = getRepairCost(right);
        setRepairCost(out, increasedRepairCost(Math.max(priorLeft, priorRight)));
        return Optional.of(new Merge(out, Math.max(1, priorLeft + priorRight + i)));
    }

    public static int getRepairCost(ItemStack stack) {
        return stack.getBaseRepairCost();
    }

    public static void setRepairCost(ItemStack stack, int value) {
        stack.setRepairCost(Math.max(0, value));
    }

    public static int increasedRepairCost(int cost) {
        return cost > 0 ? Math.min(cost * 2 + 1, 2147483647) : 0;
    }
}
