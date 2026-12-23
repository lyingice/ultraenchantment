package com.lyingice.ultraenchantment.registry;

import com.lyingice.ultraenchantment.content.AscensionData;
import com.lyingice.ultraenchantment.content.AscensionTier;
import com.lyingice.ultraenchantment.content.BookSpecs;
import com.lyingice.ultraenchantment.content.CurativeStoneItem;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

/** 物品 NBT 载荷的统一读写入口（1.20.1 用 NBT 代替 1.21 的 DataComponent）。 */
public final class UEComponents {
    private UEComponents() {}

    public static final String ASCENSION = "ultraenchantment:ascension";
    public static final String ASCENSION_SPEC = "ultraenchantment:ascension_spec";
    public static final String INSCRIPTION_SPEC = "ultraenchantment:inscription_spec";
    public static final String UPGRADE_SPEC = "ultraenchantment:upgrade_spec";

    public static AscensionData ascensionOf(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return AscensionData.EMPTY;
        }
        CompoundTag tag = stack.getTagElement(ASCENSION);
        return tag == null ? AscensionData.EMPTY : AscensionData.fromTag(tag);
    }

    public static void setAscension(ItemStack stack, AscensionData data) {
        if (data == null || data.isEmpty()) {
            stack.removeTagKey(ASCENSION);
        } else {
            stack.addTagElement(ASCENSION, data.toTag());
        }
    }

    public static BookSpecs.Ascension ascensionSpecOf(ItemStack stack) {
        CompoundTag tag = stack.getTagElement(ASCENSION_SPEC);
        return tag == null ? null : BookSpecs.Ascension.fromTag(tag);
    }

    public static void setAscensionSpec(ItemStack stack, BookSpecs.Ascension spec) {
        if (spec == null) {
            stack.removeTagKey(ASCENSION_SPEC);
        } else {
            stack.addTagElement(ASCENSION_SPEC, spec.toTag());
        }
    }

    public static BookSpecs.Inscription inscriptionSpecOf(ItemStack stack) {
        CompoundTag tag = stack.getTagElement(INSCRIPTION_SPEC);
        return tag == null ? null : BookSpecs.Inscription.fromTag(tag);
    }

    public static void setInscriptionSpec(ItemStack stack, BookSpecs.Inscription spec) {
        if (spec == null) {
            stack.removeTagKey(INSCRIPTION_SPEC);
        } else {
            stack.addTagElement(INSCRIPTION_SPEC, spec.toTag());
        }
    }

    public static BookSpecs.Upgrade upgradeSpecOf(ItemStack stack) {
        CompoundTag tag = stack.getTagElement(UPGRADE_SPEC);
        return tag == null ? null : BookSpecs.Upgrade.fromTag(tag);
    }

    public static void setUpgradeSpec(ItemStack stack, BookSpecs.Upgrade spec) {
        if (spec == null) {
            stack.removeTagKey(UPGRADE_SPEC);
        } else {
            stack.addTagElement(UPGRADE_SPEC, spec.toTag());
        }
    }

    public static AscensionTier curativeTierOf(ItemStack stack) {
        AscensionTier tier = CurativeStoneItem.tierOf(stack);
        return tier == null ? AscensionTier.ADVANCED : tier;
    }

    public static Map<Enchantment, Integer> rawEnchantments(ItemStack stack) {
        return EnchantmentHelper.getEnchantments(stack);
    }

    public static void setRawEnchantments(ItemStack stack, Map<Enchantment, Integer> map) {
        if (stack.is(Items.ENCHANTED_BOOK)) {
            stack.removeTagKey("StoredEnchantments");
        } else {
            stack.removeTagKey("Enchantments");
        }
        EnchantmentHelper.setEnchantments(map, stack);
    }
}
