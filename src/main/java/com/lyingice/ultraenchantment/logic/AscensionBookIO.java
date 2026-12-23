package com.lyingice.ultraenchantment.logic;

import com.lyingice.ultraenchantment.content.AscensionData;
import com.lyingice.ultraenchantment.content.AscensionTier;
import com.lyingice.ultraenchantment.content.BookSpecs;
import com.lyingice.ultraenchantment.content.LineageTier;
import com.lyingice.ultraenchantment.registry.UEComponents;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentInstance;

/** 载体书与第三方附魔编辑台之间的翻译层。 */
public final class AscensionBookIO {
    private AscensionBookIO() {}

    public static boolean isInscriptionBook(ItemStack stack) {
        BookSpecs.Inscription spec = UEComponents.inscriptionSpecOf(stack);
        return spec != null && !spec.isEmpty();
    }

    public static List<EnchantmentInstance> instancesOf(ItemStack book) {
        List<EnchantmentInstance> out = new ArrayList<>();
        BookSpecs.Inscription spec = UEComponents.inscriptionSpecOf(book);
        if (spec == null || spec.isEmpty()) {
            return out;
        }
        for (BookSpecs.Inscription.Entry entry : spec.entries()) {
            Enchantment ench = BuiltInRegistries.ENCHANTMENT.get(entry.enchantment());
            if (ench != null) {
                out.add(new EnchantmentInstance(ench, Math.max(1, entry.level())));
            }
        }
        return out;
    }

    public static int applyTo(ItemStack item, ItemStack book) {
        if (item.isEmpty()) {
            return 0;
        }
        BookSpecs.Inscription spec = UEComponents.inscriptionSpecOf(book);
        if (spec == null || spec.isEmpty()) {
            return 0;
        }
        Map<Enchantment, Integer> present = EnchantmentHelperCompat.get(item);
        LineageTier tier = spec.tier().asLineageTier();
        int written = 0;
        for (BookSpecs.Inscription.Entry entry : spec.entries()) {
            Enchantment ench = null;
            for (Enchantment e : present.keySet()) {
                ResourceLocation id = BuiltInRegistries.ENCHANTMENT.getKey(e);
                if (entry.enchantment().equals(id)) {
                    ench = e;
                    break;
                }
            }
            if (ench == null) {
                continue;
            }
            int stageMax = StageLookup.maxLevelOf(tier, entry.enchantment(), 0);
            if (stageMax <= 0) {
                continue;
            }
            ResourceLocation stage = StageLookup.stageIdOf(entry.enchantment(), tier).orElse(null);
            if (stage == null) {
                continue;
            }
            AscensionLogic.writeAscension(item, ench, entry.enchantment(), stage, stageMax, Math.max(1, entry.level()));
            written++;
        }
        return written;
    }

    public static List<ItemStack> exportAll(ItemStack item) {
        return BookSplit.splitEquipment(item);
    }

    @Deprecated
    public static ItemStack exportFrom(ItemStack item) {
        if (item.isEmpty()) {
            return ItemStack.EMPTY;
        }
        AscensionData data = UEComponents.ascensionOf(item);
        if (data.lineages().isEmpty()) {
            return ItemStack.EMPTY;
        }
        Map<Enchantment, Integer> present = EnchantmentHelperCompat.get(item);
        AscensionTier shared = null;
        List<BookSpecs.Inscription.Entry> entries = new ArrayList<>();
        for (Map.Entry<ResourceLocation, AscensionData.Record> record : data.lineages().entrySet()) {
            boolean has = false;
            for (Enchantment e : present.keySet()) {
                if (record.getKey().equals(BuiltInRegistries.ENCHANTMENT.getKey(e))) {
                    has = true;
                    break;
                }
            }
            if (!has) {
                continue;
            }
            var tier = UERoots.lineageTier(UERoots.tierOfStage(record.getValue().stage()));
            if (tier.isEmpty() || tier.get() == LineageTier.NATIVE) {
                continue;
            }
            AscensionTier ascensionTier = AscensionTier.values()[tier.get().ordinal() - 1];
            if (shared == null) {
                shared = ascensionTier;
            } else if (shared != ascensionTier) {
                return ItemStack.EMPTY;
            }
            entries.add(new BookSpecs.Inscription.Entry(record.getKey(), Math.max(1, record.getValue().tierLevel())));
        }
        if (shared == null || entries.isEmpty()) {
            return ItemStack.EMPTY;
        }
        return BookFactory.inscription(new BookSpecs.Inscription(shared, entries));
    }

    public static ItemStack inscriptionFor(ItemStack item, ItemStack vanillaBook) {
        if (item.isEmpty() || vanillaBook.isEmpty() || isInscriptionBook(vanillaBook)) {
            return ItemStack.EMPTY;
        }
        AscensionData data = UEComponents.ascensionOf(item);
        if (data.lineages().isEmpty()) {
            return ItemStack.EMPTY;
        }
        Map<Enchantment, Integer> enchantments = EnchantmentHelperCompat.get(vanillaBook);
        for (Enchantment ench : enchantments.keySet()) {
            ResourceLocation rootId = BuiltInRegistries.ENCHANTMENT.getKey(ench);
            if (rootId == null) {
                continue;
            }
            AscensionData.Record record = data.lineages().get(rootId);
            if (record == null) {
                continue;
            }
            var tier = UERoots.lineageTier(UERoots.tierOfStage(record.stage()));
            if (tier.isEmpty() || tier.get() == LineageTier.NATIVE) {
                continue;
            }
            AscensionTier ascensionTier = AscensionTier.values()[tier.get().ordinal() - 1];
            return BookFactory.inscription(new BookSpecs.Inscription(ascensionTier,
                    List.of(new BookSpecs.Inscription.Entry(rootId, Math.max(1, record.tierLevel())))));
        }
        return ItemStack.EMPTY;
    }

    @Deprecated
    public static ItemStack plainExport(ItemStack item) {
        if (item.isEmpty() || UEComponents.ascensionOf(item).lineages().isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemStack book = new ItemStack(Items.ENCHANTED_BOOK);
        UEComponents.setRawEnchantments(book, EnchantmentHelperCompat.get(item));
        UEComponents.setAscension(book, UEComponents.ascensionOf(item));
        return book;
    }
}
