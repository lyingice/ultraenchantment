package com.lyingice.ultraenchantment.event;

import com.lyingice.ultraenchantment.Ultraenchantment;
import com.lyingice.ultraenchantment.content.AscensionTier;
import com.lyingice.ultraenchantment.content.LineageTier;
import com.lyingice.ultraenchantment.logic.ProtectionLogic;
import com.lyingice.ultraenchantment.logic.StageLookup;
import com.lyingice.ultraenchantment.registry.UEComponents;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** 显示层：把进阶附魔行改写成带阶级的样子。 */
public final class TooltipEvents {
    private TooltipEvents() {}

    public static final TooltipEvents INSTANCE = new TooltipEvents();

    @SubscribeEvent
    public void onItemTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        if (stack.isEmpty()) {
            return;
        }
        var data = UEComponents.ascensionOf(stack);
        if (data.isEmpty()) {
            return;
        }
        List<Component> lines = event.getToolTip();
        Map<Enchantment, Integer> present = EnchantmentHelper.getEnchantments(stack);
        List<Component> toRemove = new ArrayList<>();
        List<Component> toAdd = new ArrayList<>();
        data.stages().forEach((rootId, stageId) -> {
            Enchantment root = BuiltInRegistries.ENCHANTMENT.get(rootId);
            if (root == null) {
                return;
            }
            int level = present.getOrDefault(root, 0);
            if (level <= 0) {
                return;
            }
            toRemove.add(Component.translatable(root.getDescriptionId()));
            toRemove.add(Component.translatable(stageNameKey(stageId)));
            toAdd.add(renderStagedLine(stageId, rootId, root, data.tierLevelOf(rootId)));
        });
        if (toAdd.isEmpty()) {
            return;
        }
        int insertAt = -1;
        for (Component remove : toRemove) {
            List<Integer> hits = new ArrayList<>();
            for (int i = 0; i < lines.size(); i++) {
                if (matchesEnchantmentLine(lines.get(i), remove)) {
                    hits.add(i);
                }
            }
            for (int k = hits.size() - 1; k >= 0; k--) {
                int idx = hits.get(k);
                if (insertAt < 0 || idx < insertAt) {
                    insertAt = idx;
                }
                lines.remove(idx);
            }
        }
        if (insertAt < 0) {
            insertAt = lines.size();
        }
        lines.addAll(Math.min(insertAt, lines.size()), toAdd);
    }

    private static Component renderStagedLine(ResourceLocation stageId, ResourceLocation rootId,
                                              Enchantment root, int tierLevel) {
        AscensionTier tier = ProtectionLogic.tierOfStageId(stageId);
        int shown = Math.max(1, tierLevel);
        Component line = Component.translatable(stageNameKey(stageId)).withStyle(colorOf(tier));
        int cap = StageLookup.displayLevelCap(tier.asLineageTier(), rootId, root.getMaxLevel());
        if (shown != 1 || cap != 1) {
            MutableComponent withLevel = Component.translatable(stageNameKey(stageId)).withStyle(colorOf(tier));
            withLevel.append(Component.literal(" ").withStyle(ChatFormatting.GRAY))
                    .append(Component.translatable("enchantment.level." + shown)
                            .withStyle(ChatFormatting.GRAY));
            line = withLevel;
        }
        return line;
    }

    private static String stageNameKey(ResourceLocation stageId) {
        return "enchantment." + Ultraenchantment.MODID + "." + stageId.getPath().replace('/', '.');
    }

    private static ChatFormatting colorOf(AscensionTier tier) {
        return switch (tier) {
            case ADVANCED -> ChatFormatting.BLUE;
            case SUPER -> ChatFormatting.LIGHT_PURPLE;
            case ULTRA -> ChatFormatting.GOLD;
        };
    }

    private static boolean matchesEnchantmentLine(Component line, Component marker) {
        String name = marker.getString();
        if (name.isEmpty()) {
            return false;
        }
        return stripLeadingSymbols(line.getString()).startsWith(name);
    }

    private static String stripLeadingSymbols(String text) {
        int i = 0;
        while (i < text.length() && !Character.isLetterOrDigit(text.charAt(i))) {
            i++;
        }
        return text.substring(i);
    }
}
