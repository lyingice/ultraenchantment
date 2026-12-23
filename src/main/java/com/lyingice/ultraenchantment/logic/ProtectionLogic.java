package com.lyingice.ultraenchantment.logic;

import com.lyingice.ultraenchantment.api.event.UltraEnchantLockChangeEvent;
import com.lyingice.ultraenchantment.content.AscensionData;
import com.lyingice.ultraenchantment.content.AscensionTier;
import com.lyingice.ultraenchantment.content.LineageTier;
import com.lyingice.ultraenchantment.registry.UEComponents;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;

/** 保护与祛咒判定（纯函数）。 */
public final class ProtectionLogic {
    private ProtectionLogic() {}

    public static boolean hasProtected(ItemStack stack) {
        return !UEComponents.ascensionOf(stack).stages().isEmpty();
    }

    public static boolean isProtected(ItemStack stack, ResourceLocation root) {
        return UEComponents.ascensionOf(stack).stages().containsKey(root);
    }

    public static Map<ResourceLocation, ResourceLocation> removableBy(ItemStack stack, AscensionTier stoneTier) {
        Map<ResourceLocation, ResourceLocation> recorded = UEComponents.ascensionOf(stack).stages();
        if (recorded.isEmpty()) {
            return Map.of();
        }
        Map<ResourceLocation, ResourceLocation> result = new LinkedHashMap<>();
        recorded.forEach((root, stageId) -> {
            if (tierOfStageId(stageId) == stoneTier) {
                result.put(root, stageId);
            }
        });
        return result;
    }

    public static AscensionTier tierOfStageId(ResourceLocation stageId) {
        String path = stageId.getPath();
        int slash = path.indexOf('/');
        String segment = slash < 0 ? path : path.substring(0, slash);
        AscensionTier tier = AscensionTier.byId(segment);
        return tier == null ? AscensionTier.ADVANCED : tier;
    }

    /** 祛咒：移除这些谱系的附魔与阶段记录。 */
    public static ItemStack disenchant(ItemStack stack, Map<ResourceLocation, ResourceLocation> toRemove) {
        if (toRemove.isEmpty()) {
            return stack;
        }
        ItemStack out = stack.copy();
        Map<Enchantment, Integer> table = new LinkedHashMap<>(EnchantmentHelperCompat.get(out));
        table.keySet().removeIf(ench -> {
            ResourceLocation id = BuiltInRegistries.ENCHANTMENT.getKey(ench);
            return id != null && toRemove.containsKey(id);
        });
        UEComponents.setRawEnchantments(out, table);

        AscensionData data = UEComponents.ascensionOf(out);
        for (ResourceLocation root : toRemove.keySet()) {
            data = data.without(root);
            UEEvents.fireLockChange(out, root, null, false, UltraEnchantLockChangeEvent.Cause.CURSE_STONE);
        }
        UEComponents.setAscension(out, data);
        return out;
    }

    public static boolean isProtectedTier(LineageTier tier) {
        return tier.isAscended();
    }

    public static int removedEnchantmentCost(Iterable<ResourceLocation> removedRoots) {
        int total = 0;
        for (ResourceLocation root : removedRoots) {
            Enchantment ench = BuiltInRegistries.ENCHANTMENT.get(root);
            if (ench == null || ench.isCurse()) {
                continue;
            }
            total += ench.getMinCost(1);
        }
        return total;
    }

    public static int experienceFromCost(int total) {
        return total <= 0 ? 0 : (int) Math.ceil(total / 2.0);
    }
}
