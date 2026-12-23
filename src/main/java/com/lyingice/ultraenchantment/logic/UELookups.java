package com.lyingice.ultraenchantment.logic;

import javax.annotation.Nullable;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.enchantment.Enchantment;

/** 附魔注册表查询（1.20.1 为内置注册表，两端同一份）。 */
public final class UELookups {
    private UELookups() {}

    @Nullable
    public static Enchantment enchantment(ResourceLocation id) {
        return BuiltInRegistries.ENCHANTMENT.get(id);
    }

    @Nullable
    public static ResourceLocation keyOf(Enchantment enchantment) {
        return BuiltInRegistries.ENCHANTMENT.getKey(enchantment);
    }

    @Nullable
    public static Holder<Enchantment> holder(@Nullable Enchantment enchantment) {
        if (enchantment == null) {
            return null;
        }
        var key = BuiltInRegistries.ENCHANTMENT.getResourceKey(enchantment);
        if (key.isEmpty()) {
            return null;
        }
        return BuiltInRegistries.ENCHANTMENT.getHolder(key.get()).map(h -> (Holder<Enchantment>) h).orElse(null);
    }
}
