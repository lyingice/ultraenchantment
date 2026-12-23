package com.lyingice.ultraenchantment.event;

import com.lyingice.ultraenchantment.content.AscensionTier;
import com.lyingice.ultraenchantment.logic.ProtectionLogic;
import com.lyingice.ultraenchantment.registry.UEComponents;
import com.lyingice.ultraenchantment.registry.UEItems;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraftforge.event.GrindstoneEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** 砂轮链路：受保护附魔守护 + 祛咒石。 */
public final class GrindstoneEvents {
    private GrindstoneEvents() {}

    public static final GrindstoneEvents INSTANCE = new GrindstoneEvents();

    @SubscribeEvent
    public void onPlaceItem(GrindstoneEvent.OnPlaceItem event) {
        ItemStack top = event.getTopItem();
        ItemStack bottom = event.getBottomItem();
        boolean topProtected = ProtectionLogic.hasProtected(top);
        boolean bottomProtected = ProtectionLogic.hasProtected(bottom);
        boolean topStone = isCurativeStone(top);
        boolean bottomStone = isCurativeStone(bottom);
        if (!topProtected && !bottomProtected && !topStone && !bottomStone) {
            return;
        }
        if (bottomStone && !top.isEmpty()) {
            applyAndReport(event, applyCurative(top, bottom));
            return;
        }
        if (topStone && !bottom.isEmpty()) {
            applyAndReport(event, applyCurative(bottom, top));
            return;
        }
        if (topProtected || bottomProtected) {
            applyAndReport(event, protectiveScrub(top, bottom));
        }
    }

    private static void applyAndReport(GrindstoneEvent.OnPlaceItem event, RemovalResult result) {
        ItemStack out = result.stack();
        if (out.isEmpty()) {
            // 取消事件：Forge 清空输出槽且不走原版逻辑（避免原版把受保护附魔剥掉）。
            event.setOutput(ItemStack.EMPTY);
            event.setCanceled(true);
            return;
        }
        event.setOutput(out);
        int total = ProtectionLogic.removedEnchantmentCost(result.removedRoots());
        event.setXp(ProtectionLogic.experienceFromCost(total));
    }

    private record RemovalResult(ItemStack stack, Set<ResourceLocation> removedRoots) {
        static RemovalResult invalid() {
            return new RemovalResult(ItemStack.EMPTY, Set.of());
        }
    }

    @SubscribeEvent
    public void onTakeItem(GrindstoneEvent.OnTakeItem event) {
        ItemStack top = event.getTopItem();
        ItemStack bottom = event.getBottomItem();
        boolean topStone = isCurativeStone(top);
        boolean bottomStone = isCurativeStone(bottom);
        if (!topStone && !bottomStone) {
            return;
        }
        if (!didProduceResult(top, bottom)) {
            return;
        }
        if (topStone) {
            event.setNewTopItem(damageStone(top));
            event.setNewBottomItem(ItemStack.EMPTY);
        } else {
            event.setNewTopItem(ItemStack.EMPTY);
            event.setNewBottomItem(damageStone(bottom));
        }
    }

    private static ItemStack damageStone(ItemStack stone) {
        ItemStack out = stone.copy();
        int next = out.getDamageValue() + 1;
        if (next >= out.getMaxDamage()) {
            return ItemStack.EMPTY;
        }
        out.setDamageValue(next);
        return out;
    }

    private static boolean didProduceResult(ItemStack top, ItemStack bottom) {
        boolean topStone = isCurativeStone(top);
        ItemStack item = topStone ? bottom : top;
        ItemStack stone = topStone ? top : bottom;
        if (item.isEmpty() || stone.isEmpty()) {
            return false;
        }
        AscensionTier stoneTier = UEComponents.curativeTierOf(stone);
        return !ProtectionLogic.removableBy(item, stoneTier).isEmpty();
    }

    private static RemovalResult applyCurative(ItemStack item, ItemStack stone) {
        AscensionTier stoneTier = UEComponents.curativeTierOf(stone);
        Map<ResourceLocation, ResourceLocation> removable = ProtectionLogic.removableBy(item, stoneTier);
        if (removable.isEmpty()) {
            return RemovalResult.invalid();
        }
        return new RemovalResult(ProtectionLogic.disenchant(item, removable), removable.keySet());
    }

    private static RemovalResult protectiveScrub(ItemStack top, ItemStack bottom) {
        if (!top.isEmpty() && !bottom.isEmpty()) {
            return RemovalResult.invalid();
        }
        ItemStack item = top.isEmpty() ? bottom : top;
        if (item.isEmpty()) {
            return RemovalResult.invalid();
        }
        ItemStack out = item.copy();
        Map<Enchantment, Integer> table = new LinkedHashMap<>(EnchantmentHelper.getEnchantments(out));
        Set<ResourceLocation> removed = new LinkedHashSet<>();
        boolean changed = false;
        for (Map.Entry<Enchantment, Integer> entry : new LinkedHashMap<>(table).entrySet()) {
            Enchantment ench = entry.getKey();
            if (ench.isCurse()) {
                continue;
            }
            ResourceLocation id = BuiltInRegistries.ENCHANTMENT.getKey(ench);
            if (id != null && !ProtectionLogic.isProtected(out, id)) {
                table.remove(ench);
                removed.add(id);
                changed = true;
            }
        }
        if (!changed) {
            return RemovalResult.invalid();
        }
        UEComponents.setRawEnchantments(out, table);
        if (UEItems.isAdvancedBook(out)) {
            return RemovalResult.invalid();
        }
        return new RemovalResult(out, removed);
    }

    private static boolean isCurativeStone(ItemStack stack) {
        return UEItems.isCurativeStone(stack);
    }
}
