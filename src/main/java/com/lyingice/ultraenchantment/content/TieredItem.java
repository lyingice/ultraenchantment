package com.lyingice.ultraenchantment.content;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public class TieredItem extends Item {
    public TieredItem(Properties properties) {
        super(properties);
    }

    public UETier tierOf(ItemStack stack) {
        return UETier.of(stack);
    }
}
