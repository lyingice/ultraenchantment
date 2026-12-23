package com.lyingice.ultraenchantment.event;

import com.lyingice.ultraenchantment.Ultraenchantment;
import com.lyingice.ultraenchantment.content.BookSpecs;
import com.lyingice.ultraenchantment.logic.BookFactory;
import com.lyingice.ultraenchantment.logic.BookSplit;
import com.lyingice.ultraenchantment.logic.InscriptionLogic;
import com.lyingice.ultraenchantment.registry.UEComponents;
import com.lyingice.ultraenchantment.registry.UEItems;
import java.util.List;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.event.entity.player.AnvilRepairEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** 铁砧取件链路：交付剩菜书与转印拆分。 */
public final class AnvilTakeEvents {
    private AnvilTakeEvents() {}

    public static final AnvilTakeEvents INSTANCE = new AnvilTakeEvents();

    @SubscribeEvent
    public void onAnvilRepair(AnvilRepairEvent event) {
        try {
            this.deliverLeftovers(event);
            this.deliverTranscriptionSplit(event);
        } catch (RuntimeException | LinkageError t) {
            Ultraenchantment.LOGGER.error("Leftover book delivery failed", t);
        }
    }

    private void deliverTranscriptionSplit(AnvilRepairEvent event) {
        if (UEComponents.ascensionSpecOf(event.getRight()) == null) {
            return;
        }
        ItemStack left = event.getLeft();
        if (!left.is(Items.ENCHANTED_BOOK)
                || UEComponents.ascensionOf(left).stages().isEmpty()
                || event.getOutput().isEmpty()
                || !event.getOutput().is(UEItems.ADVANCED_ENCHANTED_BOOK.get())) {
            return;
        }
        BookSplit.give(event.getEntity(), BookSplit.advancedOnly(left));
    }

    private void deliverLeftovers(AnvilRepairEvent event) {
        ItemStack right = event.getRight();
        BookSpecs.Inscription spec = UEComponents.inscriptionSpecOf(right);
        if (spec == null) {
            return;
        }
        ItemStack left = event.getLeft();
        if (left.isEmpty() || UEItems.isLoadedBook(left)) {
            return;
        }
        if (event.getOutput().isEmpty()) {
            return;
        }
        Player player = event.getEntity();
        InscriptionLogic.resolve(left, spec, player.isCreative()).ifPresent(res -> {
            List<BookSpecs.Inscription.Entry> leftovers = res.leftovers();
            if (leftovers.isEmpty()) {
                return;
            }
            ItemStack book = BookFactory.inscription(new BookSpecs.Inscription(spec.tier(), leftovers));
            if (!player.getInventory().add(book)) {
                player.drop(book, false);
            }
        });
    }
}
