package com.lyingice.ultraenchantment.logic;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

/** 原版附魔表读写的小工具（1.20.1 的 Map 模型）。 */
public final class EnchantmentHelperCompat {
    private EnchantmentHelperCompat() {}

    public static Map<Enchantment, Integer> get(ItemStack stack) {
        return EnchantmentHelper.getEnchantments(stack);
    }

    public static Map<Enchantment, Integer> copy(ItemStack stack) {
        return new LinkedHashMap<>(EnchantmentHelper.getEnchantments(stack));
    }

    public static int levelOf(Map<Enchantment, Integer> table, Enchantment ench) {
        return table.getOrDefault(ench, 0);
    }

    public static int anvilCost(Enchantment ench) {
        return switch (ench.getRarity()) {
            case COMMON -> 1;
            case UNCOMMON -> 2;
            case RARE -> 4;
            case VERY_RARE -> 8;
        };
    }

    public static void set(Enchantment target, Map<Enchantment, Integer> table, int level) {
        if (level <= 0) {
            table.remove(target);
        } else {
            table.put(target, level);
        }
    }
}
