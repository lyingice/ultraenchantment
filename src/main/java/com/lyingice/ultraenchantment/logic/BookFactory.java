package com.lyingice.ultraenchantment.logic;

import com.lyingice.ultraenchantment.content.BookSpecs;
import com.lyingice.ultraenchantment.content.BookSubject;
import com.lyingice.ultraenchantment.content.BookView;
import com.lyingice.ultraenchantment.content.UETier;
import com.lyingice.ultraenchantment.registry.UEComponents;
import com.lyingice.ultraenchantment.registry.UEItems;
import net.minecraft.world.item.ItemStack;

/** 进阶附魔书的唯一构造入口。 */
public final class BookFactory {
    private BookFactory() {}

    public static ItemStack create(BookSubject subject, UETier viewTier) {
        ItemStack stack = new ItemStack(UEItems.ADVANCED_ENCHANTED_BOOK.get());
        stack.getOrCreateTag().putInt("CustomModelData", BookView.predicateOf(subject, viewTier));
        return stack;
    }

    public static ItemStack inscription(BookSpecs.Inscription payload) {
        ItemStack stack = create(BookSubject.INSCRIPTION, payload.tier().asViewTier());
        UEComponents.setInscriptionSpec(stack, payload);
        return stack;
    }
}
