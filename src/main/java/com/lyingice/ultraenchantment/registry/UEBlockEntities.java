package com.lyingice.ultraenchantment.registry;

import com.lyingice.ultraenchantment.Ultraenchantment;
import com.lyingice.ultraenchantment.block.entity.AscensionTableBlockEntity;
import com.lyingice.ultraenchantment.block.entity.EnchantmentLibraryBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class UEBlockEntities {
    private UEBlockEntities() {}

    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, Ultraenchantment.MODID);

    public static final RegistryObject<BlockEntityType<EnchantmentLibraryBlockEntity>> ENCHANTMENT_LIBRARY =
            BLOCK_ENTITIES.register("advanced_enchantment_library", () -> BlockEntityType.Builder
                    .of(EnchantmentLibraryBlockEntity::new, UEBlocks.ENCHANTMENT_LIBRARY.get())
                    .build(null));

    public static final RegistryObject<BlockEntityType<AscensionTableBlockEntity>> ASCENSION_TABLE =
            BLOCK_ENTITIES.register("ascension_table", () -> BlockEntityType.Builder
                    .of(AscensionTableBlockEntity::new, UEBlocks.ASCENSION_TABLE.get())
                    .build(null));
}
