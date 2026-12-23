package com.lyingice.ultraenchantment.api.event;

import javax.annotation.Nullable;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraftforge.eventbus.api.Cancelable;
import net.minecraftforge.eventbus.api.Event;

@Cancelable
public class UltraEnchantTierUpgradeEvent extends Event {
    public enum Source {
        ANVIL_BOOK, UPGRADE_BOOK, MERGE, ASCENSION_TABLE, API
    }

    private final ItemStack stack;
    private final ResourceLocation rootId;
    @Nullable
    private final Holder<Enchantment> enchantment;
    private final int oldTier;
    private final int newTier;
    private final int oldCurveLevel;
    private final int newCurveLevel;
    private final Source source;

    public UltraEnchantTierUpgradeEvent(ItemStack stack, ResourceLocation rootId,
                                        @Nullable Holder<Enchantment> enchantment,
                                        int oldTier, int newTier,
                                        int oldCurveLevel, int newCurveLevel,
                                        Source source) {
        this.stack = stack;
        this.rootId = rootId;
        this.enchantment = enchantment;
        this.oldTier = oldTier;
        this.newTier = newTier;
        this.oldCurveLevel = oldCurveLevel;
        this.newCurveLevel = newCurveLevel;
        this.source = source;
    }

    public ItemStack stack() { return this.stack; }
    public ResourceLocation rootId() { return this.rootId; }
    @Nullable public Holder<Enchantment> enchantment() { return this.enchantment; }
    public int oldTier() { return this.oldTier; }
    public int newTier() { return this.newTier; }
    public int oldCurveLevel() { return this.oldCurveLevel; }
    public int newCurveLevel() { return this.newCurveLevel; }
    public Source source() { return this.source; }
}
