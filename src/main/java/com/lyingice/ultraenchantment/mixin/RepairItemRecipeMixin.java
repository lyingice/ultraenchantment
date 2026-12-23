package com.lyingice.ultraenchantment.mixin;

import com.lyingice.ultraenchantment.content.AscensionData;
import com.lyingice.ultraenchantment.logic.ProtectionLogic;
import com.lyingice.ultraenchantment.registry.UEComponents;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.crafting.RepairItemRecipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 工作台合成修复：保留受保护（已进阶）的附魔与阶段记录。 */
@Mixin(RepairItemRecipe.class)
public abstract class RepairItemRecipeMixin {

    @Inject(method = "assemble", at = @At("RETURN"))
    private void ue$preserve(CraftingContainer input, net.minecraft.core.RegistryAccess registries,
                             CallbackInfoReturnable<ItemStack> cir) {
        ItemStack result = cir.getReturnValue();
        if (result.isEmpty()) {
            return;
        }
        ItemStack[] pair = ue$inputs(input);
        if (pair == null) {
            return;
        }
        ItemStack first = pair[0];
        ItemStack second = pair[1];
        if (!ProtectionLogic.hasProtected(first) && !ProtectionLogic.hasProtected(second)) {
            return;
        }
        Map<Enchantment, Integer> merged = new LinkedHashMap<>(EnchantmentHelper.getEnchantments(result));
        ue$mergeProtected(first, merged);
        ue$mergeProtected(second, merged);
        UEComponents.setRawEnchantments(result, merged);

        AscensionData data = AscensionData.EMPTY;
        data = ue$mergeAscension(data, first);
        data = ue$mergeAscension(data, second);
        if (!data.isEmpty()) {
            UEComponents.setAscension(result, data);
        }
    }

    @Unique
    private static void ue$mergeProtected(ItemStack source, Map<Enchantment, Integer> target) {
        AscensionData data = UEComponents.ascensionOf(source);
        if (data.isEmpty()) {
            return;
        }
        for (Map.Entry<Enchantment, Integer> entry : EnchantmentHelper.getEnchantments(source).entrySet()) {
            ResourceLocation id = BuiltInRegistries.ENCHANTMENT.getKey(entry.getKey());
            if (id == null || !data.stages().containsKey(id)) {
                continue;
            }
            target.merge(entry.getKey(), entry.getValue(), Math::max);
        }
    }

    @Unique
    private static AscensionData ue$mergeAscension(AscensionData base, ItemStack source) {
        AscensionData sourceData = UEComponents.ascensionOf(source);
        if (sourceData.isEmpty()) {
            return base;
        }
        AscensionData result = base;
        for (Map.Entry<ResourceLocation, AscensionData.Record> entry : sourceData.lineages().entrySet()) {
            ResourceLocation root = entry.getKey();
            ResourceLocation stage = entry.getValue().stage();
            int sourceTierLevel = entry.getValue().tierLevel();
            ResourceLocation existing = result.stages().get(root);
            if (existing == null) {
                result = result.with(root, stage, sourceTierLevel);
                continue;
            }
            int cmp = ProtectionLogic.tierOfStageId(existing).ordinal()
                    - ProtectionLogic.tierOfStageId(stage).ordinal();
            if (cmp > 0) {
                continue;
            }
            if (cmp < 0) {
                result = result.with(root, stage, sourceTierLevel);
                continue;
            }
            result = result.with(root, existing, Math.max(result.tierLevelOf(root), sourceTierLevel));
        }
        return result;
    }

    @Unique
    private static ItemStack[] ue$inputs(CraftingContainer input) {
        ItemStack first = null;
        ItemStack second = null;
        for (int i = 0; i < input.getContainerSize(); i++) {
            ItemStack slot = input.getItem(i);
            if (slot.isEmpty()) {
                continue;
            }
            if (first == null) {
                first = slot;
            } else if (second == null) {
                second = slot;
            } else {
                return null;
            }
        }
        if (first == null || second == null) {
            return null;
        }
        if (!second.is(first.getItem()) || !first.isDamageableItem()) {
            return null;
        }
        return new ItemStack[]{first, second};
    }
}
