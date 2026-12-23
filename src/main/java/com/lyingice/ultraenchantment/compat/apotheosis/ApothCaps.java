package com.lyingice.ultraenchantment.compat.apotheosis;

import net.minecraft.world.item.enchantment.Enchantment;

/** Apotheosis 兼容占位：1.20.1 基础移植版先保持缺席语义（上限不抬高）。 */
public final class ApothCaps {
    private ApothCaps() {}

    public static boolean present() {
        return false;
    }

    public static int vanillaCapOf(Enchantment enchantment, int fallback) {
        return fallback;
    }
}
