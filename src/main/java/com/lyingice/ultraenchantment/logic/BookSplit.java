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
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

/** 普通附魔书 / 进阶附魔书的拆分。 */
public final class BookSplit {
    private BookSplit() {}

    public record Split(ItemStack vanilla, List<ItemStack> advanced) {
        public Split {
            advanced = List.copyOf(advanced);
        }

        public boolean hasAdvanced() {
            return !this.advanced.isEmpty();
        }

        public boolean isEmpty() {
            return this.vanilla.isEmpty() && this.advanced.isEmpty();
        }

        public List<ItemStack> all() {
            List<ItemStack> out = new ArrayList<>(1 + this.advanced.size());
            if (!this.vanilla.isEmpty()) {
                out.add(this.vanilla);
            }
            out.addAll(this.advanced);
            return List.copyOf(out);
        }
    }

    public static Split of(ItemStack book) {
        if (book.isEmpty() || !book.is(Items.ENCHANTED_BOOK)) {
            return new Split(ItemStack.EMPTY, List.of());
        }
        Map<Enchantment, Integer> stored = new LinkedHashMap<>(EnchantmentHelper.getEnchantments(book));
        AscensionData data = UEComponents.ascensionOf(book);
        if (data.stages().isEmpty()) {
            return new Split(book.copy(), List.of());
        }
        Map<Enchantment, Integer> base = new LinkedHashMap<>();
        boolean anyBase = false;
        Map<AscensionTier, List<BookSpecs.Inscription.Entry>> groups = new LinkedHashMap<>();
        for (Map.Entry<Enchantment, Integer> entry : stored.entrySet()) {
            ResourceLocation root = BuiltInRegistries.ENCHANTMENT.getKey(entry.getKey());
            ResourceLocation stageId = root == null ? null : data.stages().get(root);
            AscensionTier tier = tierOf(stageId);
            if (root == null || tier == null) {
                base.put(entry.getKey(), entry.getValue());
                anyBase = true;
                continue;
            }
            int level = Math.max(1, data.tierLevelOf(root));
            int cap = StageLookup.maxLevelOf(tier.asLineageTier(), root, level);
            groups.computeIfAbsent(tier, key -> new ArrayList<>())
                    .add(new BookSpecs.Inscription.Entry(root, Math.min(level, Math.max(1, cap))));
        }
        List<ItemStack> advanced = new ArrayList<>(3);
        for (AscensionTier tier : AscensionTier.values()) {
            List<BookSpecs.Inscription.Entry> entries = groups.get(tier);
            if (entries != null && !entries.isEmpty()) {
                advanced.add(BookFactory.inscription(new BookSpecs.Inscription(tier, entries)));
            }
        }
        ItemStack vanilla = ItemStack.EMPTY;
        if (anyBase) {
            vanilla = book.copy();
            UEComponents.setRawEnchantments(vanilla, base);
            vanilla.removeTagKey(UEComponents.ASCENSION);
        }
        return new Split(vanilla, advanced);
    }

    public static ItemStack baseOnly(ItemStack book) {
        return of(book).vanilla();
    }

    public static List<ItemStack> advancedOnly(ItemStack book) {
        return of(book).advanced();
    }

    public static List<ItemStack> splitEquipment(ItemStack item) {
        if (item.isEmpty()) {
            return List.of();
        }
        AscensionData data = UEComponents.ascensionOf(item);
        if (data.stages().isEmpty()) {
            return List.of();
        }
        ItemStack temp = new ItemStack(Items.ENCHANTED_BOOK);
        EnchantmentHelper.setEnchantments(EnchantmentHelper.getEnchantments(item), temp);
        UEComponents.setAscension(temp, data);
        return of(temp).all();
    }

    public static void give(Player player, List<ItemStack> books) {
        for (ItemStack book : books) {
            if (book.isEmpty()) {
                continue;
            }
            if (!player.getInventory().add(book)) {
                player.drop(book, false);
            }
        }
    }

    private static AscensionTier tierOf(ResourceLocation stageId) {
        if (stageId == null) {
            return null;
        }
        LineageTier lineage = UERoots.lineageTier(UERoots.tierOfStage(stageId)).orElse(null);
        if (lineage == null || lineage == LineageTier.NATIVE) {
            return null;
        }
        return AscensionTier.values()[lineage.ordinal() - 1];
    }
}
