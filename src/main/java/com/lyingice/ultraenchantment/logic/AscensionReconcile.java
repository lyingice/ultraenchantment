package com.lyingice.ultraenchantment.logic;

import com.lyingice.ultraenchantment.content.AscensionData;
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
import net.minecraft.world.item.enchantment.EnchantmentHelper;

/** 外部编辑台改过附魔之后，让进阶记录与物品现实对齐。 */
public final class AscensionReconcile {
    private AscensionReconcile() {}

    public static boolean reconcile(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        AscensionData data = UEComponents.ascensionOf(stack);
        if (data.lineages().isEmpty()) {
            return false;
        }
        Map<Enchantment, Integer> enchants = EnchantmentHelper.getEnchantments(stack);
        Map<ResourceLocation, AscensionData.Record> keep = new LinkedHashMap<>();
        boolean changed = false;
        for (Map.Entry<ResourceLocation, AscensionData.Record> entry : data.lineages().entrySet()) {
            ResourceLocation root = entry.getKey();
            Enchantment holder = null;
            for (Map.Entry<Enchantment, Integer> e : enchants.entrySet()) {
                ResourceLocation id = BuiltInRegistries.ENCHANTMENT.getKey(e.getKey());
                if (root.equals(id)) {
                    holder = e.getKey();
                    break;
                }
            }
            if (holder == null) {
                changed = true;
                continue;
            }
            Optional<LineageTier> tier = UERoots.lineageTier(UERoots.tierOfStage(entry.getValue().stage()));
            if (tier.isEmpty()) {
                keep.put(root, entry.getValue());
                continue;
            }
            int stageMax = StageLookup.maxLevelOf(tier.get(), root, 0);
            if (stageMax <= 0) {
                keep.put(root, entry.getValue());
                continue;
            }
            if (enchants.getOrDefault(holder, 0) != AscensionLogic.storedLevel(holder, stageMax)) {
                changed = true;
                continue;
            }
            keep.put(root, entry.getValue());
        }
        if (!changed) {
            return false;
        }
        UEComponents.setAscension(stack, new AscensionData(keep));
        return true;
    }
}
