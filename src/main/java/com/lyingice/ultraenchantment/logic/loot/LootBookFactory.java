package com.lyingice.ultraenchantment.logic.loot;

import com.lyingice.ultraenchantment.content.AscensionTier;
import com.lyingice.ultraenchantment.content.BookSpecs;
import com.lyingice.ultraenchantment.content.BookSubject;
import com.lyingice.ultraenchantment.content.LineageTier;
import com.lyingice.ultraenchantment.event.ReloadEvents;
import com.lyingice.ultraenchantment.logic.BookFactory;
import com.lyingice.ultraenchantment.registry.UEComponents;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;

public final class LootBookFactory {
    private LootBookFactory() {}

    public static Optional<ItemStack> roll(RandomSource random, AscensionTier tier) {
        List<ResourceLocation> pool = candidates(tier);
        if (pool.isEmpty()) {
            return Optional.empty();
        }
        ResourceLocation rootId = pool.get(random.nextInt(pool.size()));
        Enchantment ench = BuiltInRegistries.ENCHANTMENT.get(rootId);
        if (ench == null) {
            return Optional.empty();
        }
        int cap = Math.max(1, ReloadEvents.maxLevelOf(rootId, tier, 1));
        int level = 1 + random.nextInt(cap);
        return Optional.of(build(tier, rootId, level));
    }

    public static List<ResourceLocation> candidates(AscensionTier tier) {
        List<ResourceLocation> roots = ReloadEvents.roots();
        if (roots.isEmpty()) {
            return List.of();
        }
        return roots.stream().filter(root -> ReloadEvents.hasTier(root, tier)).toList();
    }

    private static ItemStack build(AscensionTier tier, ResourceLocation rootId, int level) {
        ItemStack book = BookFactory.create(BookSubject.INSCRIPTION, tier.asViewTier());
        UEComponents.setInscriptionSpec(book,
                new BookSpecs.Inscription(tier, List.of(new BookSpecs.Inscription.Entry(rootId, level))));
        return book;
    }

    public static Optional<ItemStack> rollAscension(RandomSource random, AscensionTier toTier) {
        List<ResourceLocation> pool = candidates(toTier);
        if (pool.isEmpty()) {
            return Optional.empty();
        }
        ResourceLocation rootId = pool.get(random.nextInt(pool.size()));
        ItemStack book = BookFactory.create(BookSubject.ASCENSION, toTier.asViewTier());
        UEComponents.setAscensionSpec(book,
                new BookSpecs.Ascension(LineageTier.NATIVE, toTier.asLineageTier(), Optional.of(rootId)));
        return Optional.of(book);
    }
}
