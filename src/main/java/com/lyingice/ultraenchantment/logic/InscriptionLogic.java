package com.lyingice.ultraenchantment.logic;

import com.lyingice.ultraenchantment.content.AscensionData;
import com.lyingice.ultraenchantment.content.AscensionTier;
import com.lyingice.ultraenchantment.content.BookSpecs;
import com.lyingice.ultraenchantment.content.LineageTier;
import com.lyingice.ultraenchantment.content.StageDefinition;
import com.lyingice.ultraenchantment.registry.UEComponents;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

/** 载体书（铭刻型）解析：贴装备、转印、两本合并。纯函数。 */
public final class InscriptionLogic {
    private InscriptionLogic() {}

    public record Resolution(List<BookSpecs.Inscription.Entry> applied,
                             List<BookSpecs.Inscription.Entry> leftovers,
                             ItemStack output, int cost) {}

    public record Transcription(BookSpecs.Inscription payload, int cost) {}

    public record Merged(BookSpecs.Inscription payload, int cost) {}

    public static Optional<Resolution> resolve(ItemStack left, BookSpecs.Inscription spec, boolean bypass) {
        if (left.isEmpty() || spec.isEmpty()) {
            return Optional.empty();
        }
        if (left.is(Items.ENCHANTED_BOOK)) {
            return Optional.empty();
        }
        List<BookSpecs.Inscription.Entry> applied = new ArrayList<>();
        List<BookSpecs.Inscription.Entry> leftovers = new ArrayList<>();
        ItemStack out = left.copy();
        AscensionData data = UEComponents.ascensionOf(out);
        Map<Enchantment, Integer> table = null;
        int cost = 0;
        for (BookSpecs.Inscription.Entry entry : spec.entries()) {
            ResourceLocation root = entry.enchantment();
            Enchantment ench = BuiltInRegistries.ENCHANTMENT.get(root);
            if (ench == null || !ench.canEnchant(out)) {
                leftovers.add(entry);
                continue;
            }
            LineageTier current = AscensionLogic.currentTierOf(out, root);
            if (current == LineageTier.NATIVE) {
                if (!bypass) {
                    leftovers.add(entry);
                    continue;
                }
                LineageTier target = spec.tier().asLineageTier();
                ResourceLocation stageId = StageLookup.stageIdOf(root, target).orElse(null);
                StageDefinition stage = stageId == null ? null : StageStore.byId(stageId);
                if (stage == null) {
                    leftovers.add(entry);
                    continue;
                }
                int cap = Math.max(1, stage.definition().maxLevel());
                int level = clamp(entry.level(), cap);
                data = data.with(root, stageId, level);
                if (table == null) {
                    table = new LinkedHashMap<>(EnchantmentHelper.getEnchantments(out));
                }
                int stored = Math.max(1, Math.min(cap, Math.min(ench.getMaxLevel(), 255)));
                table.put(ench, stored);
                cost += costOf(ench, level);
                applied.add(entry);
                continue;
            }
            if (AscensionTier.of(current).orElse(null) != spec.tier()) {
                leftovers.add(entry);
                continue;
            }
            int cap = StageLookup.maxLevelOf(current, root, entry.level());
            int targetLevel = clamp(entry.level(), cap);
            if (targetLevel <= data.tierLevelOf(root)) {
                leftovers.add(entry);
                continue;
            }
            data = data.withTierLevel(root, targetLevel);
            cost += costOf(ench, targetLevel);
            applied.add(entry);
        }
        if (applied.isEmpty()) {
            return Optional.empty();
        }
        UEComponents.setAscension(out, data);
        if (table != null) {
            UEComponents.setRawEnchantments(out, table);
        }
        return Optional.of(new Resolution(List.copyOf(applied), List.copyOf(leftovers), out, Math.max(1, cost)));
    }

    public static Optional<Transcription> transcribe(ItemStack vanillaBook, AscensionTier toTier, boolean bypass) {
        if (toTier == null || !vanillaBook.is(Items.ENCHANTED_BOOK)) {
            return Optional.empty();
        }
        Map<Enchantment, Integer> stored = EnchantmentHelper.getEnchantments(vanillaBook);
        if (stored.isEmpty()) {
            return Optional.empty();
        }
        List<BookSpecs.Inscription.Entry> entries = new ArrayList<>();
        int cost = 1;
        for (Map.Entry<Enchantment, Integer> entry : stored.entrySet()) {
            Enchantment ench = entry.getKey();
            int level = entry.getValue();
            ResourceLocation root = BuiltInRegistries.ENCHANTMENT.getKey(ench);
            if (root == null || level <= 0) {
                return Optional.empty();
            }
            ResourceLocation stageId = StageLookup.stageIdOf(root, toTier.asLineageTier()).orElse(null);
            StageDefinition stage = stageId == null ? null : StageStore.byId(stageId);
            if (stage == null) {
                return Optional.empty();
            }
            if (!bypass) {
                int gate = Math.min(stage.requiredLevel(), ench.getMaxLevel());
                if (level < gate) {
                    return Optional.empty();
                }
            }
            entries.add(new BookSpecs.Inscription.Entry(root, 1));
            cost = Math.max(cost, stage.definition().anvilCost());
        }
        if (entries.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new Transcription(new BookSpecs.Inscription(toTier, List.copyOf(entries)), Math.max(1, cost)));
    }

    public static Optional<Merged> mergeBooks(BookSpecs.Inscription left, BookSpecs.Inscription right) {
        if (left.tier() != right.tier() || right.isEmpty()) {
            return Optional.empty();
        }
        LinkedHashMap<ResourceLocation, Integer> base = new LinkedHashMap<>();
        for (BookSpecs.Inscription.Entry entry : left.entries()) {
            base.merge(entry.enchantment(), entry.level(), Math::max);
        }
        LinkedHashMap<ResourceLocation, Integer> result = new LinkedHashMap<>(base);
        for (BookSpecs.Inscription.Entry entry : right.entries()) {
            Integer have = result.get(entry.enchantment());
            if (have == null) {
                result.put(entry.enchantment(), entry.level());
                continue;
            }
            if (have.intValue() == entry.level()) {
                int cap = StageLookup.maxLevelOf(left.tier().asLineageTier(), entry.enchantment(), have);
                result.put(entry.enchantment(), Math.min(have + 1, Math.max(1, cap)));
            } else {
                result.put(entry.enchantment(), Math.max(have, entry.level()));
            }
        }
        if (result.equals(base)) {
            return Optional.empty();
        }
        int cost = 0;
        for (BookSpecs.Inscription.Entry entry : right.entries()) {
            Integer level = result.get(entry.enchantment());
            if (level == null) {
                continue;
            }
            Enchantment ench = BuiltInRegistries.ENCHANTMENT.get(entry.enchantment());
            if (ench != null) {
                cost += costOf(ench, level);
            }
        }
        List<BookSpecs.Inscription.Entry> entries = new ArrayList<>();
        result.forEach((id, level) -> entries.add(new BookSpecs.Inscription.Entry(id, level)));
        return Optional.of(new Merged(new BookSpecs.Inscription(left.tier(), entries), Math.max(1, cost)));
    }

    public static Optional<BookSpecs.Inscription> advanceTier(BookSpecs.Inscription book, LineageTier fromTier,
                                                              AscensionTier toTier, boolean bypass) {
        if (book == null || book.isEmpty() || toTier == null) {
            return Optional.empty();
        }
        if (fromTier != book.tier().asLineageTier()) {
            return Optional.empty();
        }
        List<BookSpecs.Inscription.Entry> advanced = new ArrayList<>();
        for (BookSpecs.Inscription.Entry entry : book.entries()) {
            StageDefinition target = StageLookup.stageOf(entry.enchantment(), toTier.asLineageTier()).orElse(null);
            if (target == null) {
                return Optional.empty();
            }
            if (!bypass) {
                StageDefinition source = StageLookup.stageOf(entry.enchantment(), fromTier).orElse(null);
                int sourceMax = source == null ? 1 : Math.max(1, source.definition().maxLevel());
                int gate = Math.min(target.requiredLevel(), sourceMax);
                if (entry.level() < gate) {
                    return Optional.empty();
                }
            }
            advanced.add(new BookSpecs.Inscription.Entry(entry.enchantment(), 1));
        }
        return Optional.of(new BookSpecs.Inscription(toTier, advanced));
    }

    public static Optional<BookSpecs.Inscription> upgradeEntries(BookSpecs.Inscription book, AscensionTier tier,
                                                                 int targetLevel) {
        if (book == null || book.isEmpty() || tier != book.tier()) {
            return Optional.empty();
        }
        List<BookSpecs.Inscription.Entry> raised = new ArrayList<>();
        boolean changed = false;
        for (BookSpecs.Inscription.Entry entry : book.entries()) {
            int cap = Math.max(1, StageLookup.maxLevelOf(tier.asLineageTier(), entry.enchantment(), entry.level()));
            int target = Math.max(1, Math.min(targetLevel, cap));
            if (target > entry.level()) {
                changed = true;
                raised.add(new BookSpecs.Inscription.Entry(entry.enchantment(), target));
            } else {
                raised.add(entry);
            }
        }
        return changed ? Optional.of(new BookSpecs.Inscription(book.tier(), raised)) : Optional.empty();
    }

    private static int costOf(Enchantment ench, int level) {
        return Math.max(1, EnchantmentHelperCompat.anvilCost(ench) / 2) * Math.max(1, level);
    }

    private static int clamp(int level, int cap) {
        return Math.max(1, Math.min(level, Math.max(1, cap)));
    }
}
