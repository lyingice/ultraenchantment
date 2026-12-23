package com.lyingice.ultraenchantment.api.event;

import javax.annotation.Nullable;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraftforge.eventbus.api.Event;

public class UltraEnchantLockChangeEvent extends Event {
    public enum Cause {
        CURSE_STONE, REMOVE, API
    }

    private final ItemStack stack;
    private final ResourceLocation rootId;
    @Nullable
    private final Holder<Enchantment> enchantment;
    private final boolean locked;
    private final Cause cause;

    public UltraEnchantLockChangeEvent(ItemStack stack, ResourceLocation rootId,
                                       @Nullable Holder<Enchantment> enchantment,
                                       boolean locked, Cause cause) {
        this.stack = stack;
        this.rootId = rootId;
        this.enchantment = enchantment;
        this.locked = locked;
        this.cause = cause;
    }

    public ItemStack stack() { return this.stack; }
    public ResourceLocation rootId() { return this.rootId; }
    @Nullable public Holder<Enchantment> enchantment() { return this.enchantment; }
    public boolean locked() { return this.locked; }
    public Cause cause() { return this.cause; }
}
