package com.lyingice.ultraenchantment.logic;

import com.lyingice.ultraenchantment.api.event.UltraEnchantLockChangeEvent;
import com.lyingice.ultraenchantment.api.event.UltraEnchantTierUpgradeEvent;
import javax.annotation.Nullable;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraftforge.common.MinecraftForge;

public final class UEEvents {
    private UEEvents() {}

    public static boolean fireTierUpgrade(ItemStack stack, ResourceLocation rootId,
                                          @Nullable Holder<Enchantment> enchantment,
                                          int oldTier, int newTier,
                                          int oldCurveLevel, int newCurveLevel,
                                          UltraEnchantTierUpgradeEvent.Source source) {
        UltraEnchantTierUpgradeEvent event = new UltraEnchantTierUpgradeEvent(stack, rootId, enchantment,
                oldTier, newTier, oldCurveLevel, newCurveLevel, source);
        MinecraftForge.EVENT_BUS.post(event);
        return !event.isCanceled();
    }

    public static void fireLockChange(ItemStack stack, ResourceLocation rootId,
                                      @Nullable Holder<Enchantment> enchantment,
                                      boolean locked, UltraEnchantLockChangeEvent.Cause cause) {
        MinecraftForge.EVENT_BUS.post(new UltraEnchantLockChangeEvent(stack, rootId, enchantment, locked, cause));
    }
}
