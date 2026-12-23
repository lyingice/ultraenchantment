package com.lyingice.ultraenchantment.event;

import com.lyingice.ultraenchantment.Ultraenchantment;
import com.lyingice.ultraenchantment.block.entity.EnchantmentLibraryBlockEntity;
import com.lyingice.ultraenchantment.content.AscensionTier;
import com.lyingice.ultraenchantment.content.BookSpecs;
import com.lyingice.ultraenchantment.content.BookSubject;
import com.lyingice.ultraenchantment.content.LineageTier;
import com.lyingice.ultraenchantment.logic.StageLookup;
import com.lyingice.ultraenchantment.registry.UEComponents;
import com.lyingice.ultraenchantment.registry.UEItems;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** 附魔书 / 祛咒石 / 图书馆物品的 tooltip。 */
public final class BookTooltipEvents {
    private BookTooltipEvents() {}

    public static final BookTooltipEvents INSTANCE = new BookTooltipEvents();
    private static final String KEY_PREFIX = "tooltip.ultraenchantment.";

    @SubscribeEvent
    public void onItemTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        if (UEItems.isCurativeStone(stack)) {
            this.curativeTooltip(event, stack);
            return;
        }
        if (!UEItems.isAdvancedBook(stack)) {
            return;
        }
        Optional<BookSubject> subject = UEItems.subjectOf(stack);
        if (subject.isEmpty()) {
            return;
        }
        List<Component> lines = new ArrayList<>();
        switch (subject.get()) {
            case ASCENSION -> {
                BookSpecs.Ascension spec = UEComponents.ascensionSpecOf(stack);
                if (spec != null) {
                    if (spec.applicable().isPresent()) {
                        targetedTooltip(lines, spec);
                    } else {
                        genericTooltip(lines, spec);
                    }
                }
            }
            case INSCRIPTION -> {
                BookSpecs.Inscription spec = UEComponents.inscriptionSpecOf(stack);
                if (spec != null) {
                    inscriptionTooltip(lines, spec);
                }
            }
            case UPGRADE -> {
                BookSpecs.Upgrade spec = UEComponents.upgradeSpecOf(stack);
                if (spec != null) {
                    upgradeTooltip(lines, spec);
                }
            }
        }
        appendLines(event, lines);
    }

    private void curativeTooltip(ItemTooltipEvent event, ItemStack stone) {
        AscensionTier tier = UEComponents.curativeTierOf(stone);
        List<Component> lines = new ArrayList<>();
        lines.add(label("applies_to"));
        lines.add(Component.translatable(KEY_PREFIX + "tier_scope",
                        Component.translatable(tierKey(tier)))
                .withStyle(colorOf(tier)));
        appendLines(event, lines);
    }

    private static void appendLines(ItemTooltipEvent event, List<Component> lines) {
        if (lines.isEmpty()) {
            return;
        }
        event.getToolTip().add(Component.empty());
        event.getToolTip().addAll(lines);
    }

    private void genericTooltip(List<Component> out, BookSpecs.Ascension spec) {
        out.add(header("ascension.generic"));
        out.add(label("applies_to"));
        out.add(Component.translatable(tierRangeKey(spec.fromTier())).withStyle(ChatFormatting.GRAY));
        out.add(label("advances_to"));
        out.add(Component.translatable(tierRangeKey(spec.toTier())).withStyle(ChatFormatting.BLUE));
    }

    private void targetedTooltip(List<Component> out, BookSpecs.Ascension spec) {
        ResourceLocation id = spec.applicable().get();
        Component name = enchantName(id);
        if (name == null) {
            return;
        }
        out.add(header("ascension.targeted"));
        out.add(label("applies_to"));
        out.add(displayOf(spec.fromTier(), id, name).withStyle(ChatFormatting.GRAY));
        out.add(label("advances_to"));
        out.add(Component.translatable(stageNameKey(spec.toTier(), id)).withStyle(ChatFormatting.GRAY));
    }

    private void inscriptionTooltip(List<Component> out, BookSpecs.Inscription spec) {
        AscensionTier tier = spec.tier();
        out.add(Component.translatable(KEY_PREFIX + "inscription.header",
                        Component.translatable(tierKey(tier)))
                .withStyle(colorOf(tier)));
        for (BookSpecs.Inscription.Entry entry : spec.entries()) {
            Enchantment root = BuiltInRegistries.ENCHANTMENT.get(entry.enchantment());
            if (root == null) {
                continue;
            }
            MutableComponent full = Component.translatable(stageNameKey(tier, entry.enchantment()))
                    .withStyle(ChatFormatting.GRAY);
            int cap = inscriptionCap(tier, entry.enchantment(), root);
            if (entry.level() != 1 || cap != 1) {
                full.append(Component.literal(" "))
                        .append(Component.translatable("enchantment.level." + entry.level()));
            }
            out.add(full);
        }
    }

    private void upgradeTooltip(List<Component> out, BookSpecs.Upgrade spec) {
        out.add(Component.translatable(KEY_PREFIX + "upgrade.header",
                        Component.translatable(tierKey(spec.tier())),
                        Component.translatable("enchantment.level." + spec.targetLevel()))
                .withStyle(colorOf(spec.tier())));
        out.add(label("applies_to"));
        out.add(Component.translatable(KEY_PREFIX + "tier_scope",
                        Component.translatable(tierKey(spec.tier())))
                .withStyle(ChatFormatting.GRAY));
    }

    private static MutableComponent displayOf(LineageTier tier, ResourceLocation enchantment, Component vanillaName) {
        if (tier == LineageTier.NATIVE) {
            return vanillaName.copy();
        }
        return Component.translatable(stageNameKey(tier, enchantment));
    }

    private static Component header(String path) {
        return Component.translatable(KEY_PREFIX + path).withStyle(ChatFormatting.GOLD);
    }

    private static Component label(String path) {
        return Component.translatable(KEY_PREFIX + path).withStyle(ChatFormatting.DARK_GRAY);
    }

    private static Component enchantName(ResourceLocation id) {
        Enchantment ench = BuiltInRegistries.ENCHANTMENT.get(id);
        return ench == null ? null : Component.translatable(ench.getDescriptionId());
    }

    private static int inscriptionCap(AscensionTier tier, ResourceLocation enchantment, Enchantment root) {
        return StageLookup.displayLevelCap(tier.asLineageTier(), enchantment, root.getMaxLevel());
    }

    @SubscribeEvent
    public void onLibraryTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        if (!stack.is(UEItems.ENCHANTMENT_LIBRARY.get())) {
            return;
        }
        CompoundTag tag = stack.getTagElement("BlockEntityTag");
        if (tag == null) {
            return;
        }
        CompoundTag levels = tag.getCompound(EnchantmentLibraryBlockEntity.TAG_LEVEL_ENERGY);
        CompoundTag generic = tag.getCompound(EnchantmentLibraryBlockEntity.TAG_GENERIC_BOOKS);
        CompoundTag targeted = tag.getCompound(EnchantmentLibraryBlockEntity.TAG_TARGETED_BOOKS);
        if (levels.isEmpty() && generic.isEmpty() && targeted.isEmpty()) {
            return;
        }
        event.getToolTip().add(Component.translatable("tooltip." + Ultraenchantment.MODID + ".library.contents")
                .withStyle(ChatFormatting.GOLD));
        for (LineageTier tier : LineageTier.values()) {
            int value = levels.getInt(tier.id());
            if (value <= 0) {
                continue;
            }
            event.getToolTip().add(Component.literal("  ")
                    .append(Component.translatable("energy." + Ultraenchantment.MODID + ".level"))
                    .append(Component.literal(" · "))
                    .append(Component.translatable("tier." + Ultraenchantment.MODID + "." + tier.id()))
                    .append(Component.literal("  " + value))
                    .withStyle(ChatFormatting.GRAY));
        }
        for (LineageTier tier : LineageTier.values()) {
            if (!EnchantmentLibraryBlockEntity.isBookTier(tier)) {
                continue;
            }
            int genericCount = generic.getInt(tier.id());
            CompoundTag perTier = targeted.getCompound(tier.id());
            if (genericCount <= 0 && perTier.isEmpty()) {
                continue;
            }
            MutableComponent line = Component.literal("  ")
                    .append(Component.translatable("container." + Ultraenchantment.MODID
                            + ".advanced_enchantment_library.strip.books"))
                    .append(Component.literal(" · "))
                    .append(Component.translatable("tier." + Ultraenchantment.MODID + "." + tier.id()))
                    .append(Component.literal("  "));
            List<Component> parts = new ArrayList<>();
            if (genericCount > 0) {
                parts.add(Component.translatable("container." + Ultraenchantment.MODID
                        + ".advanced_enchantment_library.stock.generic", genericCount));
            }
            for (String raw : perTier.getAllKeys()) {
                int count = perTier.getInt(raw);
                ResourceLocation rootId = ResourceLocation.tryParse(raw);
                if (count <= 0 || rootId == null) {
                    continue;
                }
                parts.add(Component.translatable("enchantment." + rootId.getNamespace()
                        + "." + rootId.getPath()).append(Component.literal(" ×" + count)));
            }
            for (int i = 0; i < parts.size(); i++) {
                if (i > 0) {
                    line.append(Component.literal(" · "));
                }
                line.append(parts.get(i));
            }
            event.getToolTip().add(line.withStyle(ChatFormatting.GRAY));
        }
    }

    private static String tierKey(AscensionTier tier) {
        return "tier.ultraenchantment." + tier.id();
    }

    private static String stageNameKey(LineageTier tier, ResourceLocation enchantment) {
        return "enchantment.ultraenchantment." + tier.id() + "." + enchantment.getPath();
    }

    private static String stageNameKey(AscensionTier tier, ResourceLocation enchantment) {
        return stageNameKey(tier.asLineageTier(), enchantment);
    }

    private static String tierRangeKey(LineageTier tier) {
        return KEY_PREFIX + "scope." + tier.id();
    }

    private static ChatFormatting colorOf(AscensionTier tier) {
        return switch (tier) {
            case ADVANCED -> ChatFormatting.BLUE;
            case SUPER -> ChatFormatting.LIGHT_PURPLE;
            case ULTRA -> ChatFormatting.GOLD;
        };
    }
}
