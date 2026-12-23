package com.lyingice.ultraenchantment.registry;

import com.lyingice.ultraenchantment.Ultraenchantment;
import com.lyingice.ultraenchantment.content.AscensionTier;
import com.lyingice.ultraenchantment.content.BookSubject;
import com.lyingice.ultraenchantment.content.CurativeStoneItem;
import com.lyingice.ultraenchantment.content.SuperCurativeStoneItem;
import com.lyingice.ultraenchantment.content.TieredItem;
import com.lyingice.ultraenchantment.content.UltraCurativeStoneItem;
import java.util.Optional;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class UEItems {
    private UEItems() {}

    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, Ultraenchantment.MODID);

    public static final RegistryObject<Item> ADVANCED_ENCHANTED_BOOK =
            ITEMS.register("advanced_enchanted_book",
                    () -> new TieredItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));

    public static final RegistryObject<Item> CURATIVE_STONE =
            ITEMS.register("curative_stone",
                    () -> new CurativeStoneItem(AscensionTier.ADVANCED, stoneProperties(Rarity.UNCOMMON)));

    public static final RegistryObject<Item> SUPER_CURATIVE_STONE =
            ITEMS.register("super_curative_stone",
                    () -> new SuperCurativeStoneItem(stoneProperties(Rarity.RARE)));

    public static final RegistryObject<Item> ULTRA_CURATIVE_STONE =
            ITEMS.register("ultra_curative_stone",
                    () -> new UltraCurativeStoneItem(stoneProperties(Rarity.EPIC)));

    private static Item.Properties stoneProperties(Rarity rarity) {
        return new Item.Properties().stacksTo(1).durability(16).rarity(rarity);
    }

    public static Item curativeStoneOf(AscensionTier tier) {
        return switch (tier) {
            case ADVANCED -> CURATIVE_STONE.get();
            case SUPER -> SUPER_CURATIVE_STONE.get();
            case ULTRA -> ULTRA_CURATIVE_STONE.get();
        };
    }

    public static final RegistryObject<BlockItem> ENCHANTMENT_LIBRARY =
            ITEMS.register("advanced_enchantment_library",
                    () -> new BlockItem(UEBlocks.ENCHANTMENT_LIBRARY.get(), new Item.Properties()));

    public static final RegistryObject<BlockItem> ASCENSION_TABLE =
            ITEMS.register("ascension_table",
                    () -> new BlockItem(UEBlocks.ASCENSION_TABLE.get(), new Item.Properties()));

    public static boolean isAdvancedBook(ItemStack stack) {
        return !stack.isEmpty() && stack.is(ADVANCED_ENCHANTED_BOOK.get());
    }

    public static Optional<BookSubject> subjectOf(ItemStack stack) {
        if (!isAdvancedBook(stack)) {
            return Optional.empty();
        }
        if (UEComponents.ascensionSpecOf(stack) != null) {
            return Optional.of(BookSubject.ASCENSION);
        }
        if (UEComponents.inscriptionSpecOf(stack) != null) {
            return Optional.of(BookSubject.INSCRIPTION);
        }
        if (UEComponents.upgradeSpecOf(stack) != null) {
            return Optional.of(BookSubject.UPGRADE);
        }
        return Optional.empty();
    }

    public static boolean isLoadedBook(ItemStack stack) {
        return subjectOf(stack).isPresent();
    }

    public static boolean isCurativeStone(ItemStack stack) {
        return !stack.isEmpty() && stack.getItem() instanceof CurativeStoneItem;
    }
}
