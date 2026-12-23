package com.lyingice.ultraenchantment.event;

import com.lyingice.ultraenchantment.content.AscensionTier;
import com.lyingice.ultraenchantment.content.BookSpecs;
import com.lyingice.ultraenchantment.content.BookSubject;
import com.lyingice.ultraenchantment.content.LineageTier;
import com.lyingice.ultraenchantment.content.UETier;
import com.lyingice.ultraenchantment.logic.BookFactory;
import com.lyingice.ultraenchantment.registry.UEComponents;
import com.lyingice.ultraenchantment.registry.UEItems;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** 创造栏投放。 */
public final class CreativeTabEvents {
    private CreativeTabEvents() {}

    public static final CreativeTabEvents INSTANCE = new CreativeTabEvents();

    @SubscribeEvent
    public void onBuildTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey().equals(CreativeModeTabs.INGREDIENTS)) {
            this.books(event);
            return;
        }
        if (event.getTabKey().equals(CreativeModeTabs.TOOLS_AND_UTILITIES)) {
            this.curativeStones(event);
            return;
        }
        if (event.getTabKey().equals(CreativeModeTabs.FUNCTIONAL_BLOCKS)) {
            accept(event, new ItemStack(UEItems.ENCHANTMENT_LIBRARY.get()));
            accept(event, new ItemStack(UEItems.ASCENSION_TABLE.get()));
        }
    }

    private void books(BuildCreativeModeTabContentsEvent event) {
        int maxLevel = ReloadEvents.globalMaxLevel();
        accept(event, ascensionBook(LineageTier.NATIVE, LineageTier.ADVANCED, null));
        accept(event, ascensionBook(LineageTier.ADVANCED, LineageTier.SUPER, null));
        accept(event, ascensionBook(LineageTier.SUPER, LineageTier.ULTRA, null));

        for (ResourceLocation root : ReloadEvents.roots()) {
            for (AscensionTier tier : AscensionTier.values()) {
                if (!ReloadEvents.hasTier(root, tier)) {
                    continue;
                }
                LineageTier from = previousTierOf(tier);
                accept(event, ascensionBook(from, tier.asLineageTier(), root));
                int lineageMax = ReloadEvents.maxLevelOf(root, tier, maxLevel);
                for (int level = 1; level <= lineageMax; level++) {
                    acceptSearch(event, inscriptionBook(tier, root, level));
                }
            }
        }
        for (BookSpecs.Inscription payload : mainTabInscriptions()) {
            acceptParent(event, inscriptionBook(payload));
        }
        for (AscensionTier tier : AscensionTier.values()) {
            for (int level = 1; level <= maxLevel; level++) {
                accept(event, upgradeBook(tier, level));
            }
        }
    }

    public static List<BookSpecs.Inscription> mainTabInscriptions() {
        List<BookSpecs.Inscription> plan = new ArrayList<>();
        for (ResourceLocation root : ReloadEvents.roots()) {
            for (AscensionTier tier : AscensionTier.values()) {
                if (!ReloadEvents.hasTier(root, tier)) {
                    continue;
                }
                plan.add(new BookSpecs.Inscription(tier, List.of(new BookSpecs.Inscription.Entry(root,
                        ReloadEvents.maxLevelOf(root, tier, ReloadEvents.globalMaxLevel())))));
            }
        }
        return plan;
    }

    private static ItemStack inscriptionBook(BookSpecs.Inscription payload) {
        return BookFactory.inscription(payload);
    }

    private static LineageTier previousTierOf(AscensionTier tier) {
        return LineageTier.values()[tier.ordinal()];
    }

    private void curativeStones(BuildCreativeModeTabContentsEvent event) {
        for (AscensionTier tier : AscensionTier.values()) {
            accept(event, new ItemStack(UEItems.curativeStoneOf(tier)));
        }
    }

    private static void acceptParent(BuildCreativeModeTabContentsEvent event, ItemStack stack) {
        event.accept(stack, CreativeModeTab.TabVisibility.PARENT_TAB_ONLY);
    }

    private static void acceptSearch(BuildCreativeModeTabContentsEvent event, ItemStack stack) {
        event.accept(stack, CreativeModeTab.TabVisibility.SEARCH_TAB_ONLY);
    }

    private static void accept(BuildCreativeModeTabContentsEvent event, ItemStack stack) {
        event.accept(stack, CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
    }

    private static ItemStack ascensionBook(LineageTier from, LineageTier to, ResourceLocation applicable) {
        ItemStack book = BookFactory.create(BookSubject.ASCENSION, to.asViewTier().orElse(UETier.ADVANCED));
        UEComponents.setAscensionSpec(book, new BookSpecs.Ascension(from, to, Optional.ofNullable(applicable)));
        return book;
    }

    private static ItemStack inscriptionBook(AscensionTier tier, List<BookSpecs.Inscription.Entry> entries) {
        return BookFactory.inscription(new BookSpecs.Inscription(tier, entries));
    }

    private static ItemStack inscriptionBook(AscensionTier tier, ResourceLocation enchantment, int level) {
        return inscriptionBook(tier, List.of(new BookSpecs.Inscription.Entry(enchantment, level)));
    }

    private static ItemStack upgradeBook(AscensionTier tier, int targetLevel) {
        ItemStack book = BookFactory.create(BookSubject.UPGRADE, tier.asViewTier());
        UEComponents.setUpgradeSpec(book, new BookSpecs.Upgrade(tier, targetLevel));
        return book;
    }
}
