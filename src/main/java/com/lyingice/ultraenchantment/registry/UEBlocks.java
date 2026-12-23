package com.lyingice.ultraenchantment.registry;

import com.lyingice.ultraenchantment.Ultraenchantment;
import com.lyingice.ultraenchantment.block.AscensionTableBlock;
import com.lyingice.ultraenchantment.block.EnchantmentLibraryBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class UEBlocks {
    private UEBlocks() {}

    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, Ultraenchantment.MODID);

    public static final RegistryObject<Block> ENCHANTMENT_LIBRARY =
            BLOCKS.register("advanced_enchantment_library", EnchantmentLibraryBlock::new);

    public static final RegistryObject<Block> ASCENSION_TABLE =
            BLOCKS.register("ascension_table", AscensionTableBlock::new);

    public static BlockBehaviour.Properties tableProperties() {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_RED)
                .strength(5.0F, 1200.0F)
                .sound(SoundType.STONE)
                .lightLevel(state -> 7);
    }
}
