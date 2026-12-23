package com.lyingice.ultraenchantment.registry;

import com.lyingice.ultraenchantment.Ultraenchantment;
import com.lyingice.ultraenchantment.logic.loot.ULTBookLootModifier;
import com.mojang.serialization.Codec;
import net.minecraftforge.common.loot.IGlobalLootModifier;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class UELootModifiers {
    private UELootModifiers() {}

    public static final DeferredRegister<Codec<? extends IGlobalLootModifier>> SERIALIZERS =
            DeferredRegister.create(ForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, Ultraenchantment.MODID);

    public static final RegistryObject<Codec<? extends IGlobalLootModifier>> ULTRA_BOOK =
            SERIALIZERS.register("ultra_book", () -> ULTBookLootModifier.CODEC);
}
