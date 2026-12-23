package com.lyingice.ultraenchantment.event;

import com.lyingice.ultraenchantment.Ultraenchantment;
import com.lyingice.ultraenchantment.api.event.UltraEnchantLockChangeEvent;
import com.lyingice.ultraenchantment.api.event.UltraEnchantTierUpgradeEvent;
import com.lyingice.ultraenchantment.content.AscensionData;
import com.lyingice.ultraenchantment.content.AscensionTier;
import com.lyingice.ultraenchantment.content.BookSpecs;
import com.lyingice.ultraenchantment.content.BookSubject;
import com.lyingice.ultraenchantment.content.LineageTier;
import com.lyingice.ultraenchantment.content.StageDefinition;
import com.lyingice.ultraenchantment.logic.AscensionLogic;
import com.lyingice.ultraenchantment.logic.BookFactory;
import com.lyingice.ultraenchantment.logic.BookSplit;
import com.lyingice.ultraenchantment.logic.InscriptionLogic;
import com.lyingice.ultraenchantment.logic.ItemMergeLogic;
import com.lyingice.ultraenchantment.logic.StageLookup;
import com.lyingice.ultraenchantment.logic.UEEnchantRegistry;
import com.lyingice.ultraenchantment.logic.UEEvents;
import com.lyingice.ultraenchantment.logic.UERoots;
import com.lyingice.ultraenchantment.registry.UEComponents;
import com.lyingice.ultraenchantment.registry.UEItems;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraftforge.event.AnvilUpdateEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** 铁砧链路（1.20.1 Forge AnvilUpdateEvent）。 */
public final class AnvilEvents {
    private AnvilEvents() {}

    public static final AnvilEvents INSTANCE = new AnvilEvents();
    private static final int UPGRADE_COST = 3;

    @SubscribeEvent
    public void onAnvilUpdate(AnvilUpdateEvent event) {
        try {
            this.handleAnvilUpdate(event);
        } catch (RuntimeException | LinkageError t) {
            event.setCanceled(true);
            event.setOutput(ItemStack.EMPTY);
            event.setCost(0);
            Ultraenchantment.LOGGER.error("Anvil handling failed (operation refused)", t);
        }
    }

    private void handleAnvilUpdate(AnvilUpdateEvent event) {
        ItemStack left = event.getLeft();
        if (left.isEmpty()) {
            return;
        }
        ItemStack right = event.getRight();
        boolean leftIsOurBook = UEItems.isLoadedBook(left);
        boolean rightIsOurBook = UEItems.isLoadedBook(right);
        boolean leftHasStage = !UEComponents.ascensionOf(left).stages().isEmpty();

        if (leftIsOurBook && rightIsOurBook) {
            if (!this.applyBookAdvance(event, left, right)) {
                this.applyBookMerge(event, left, right);
            }
            return;
        }
        if (rightIsOurBook) {
            this.dispatchBySubject(event, left, right);
            return;
        }
        if (!leftHasStage) {
            return;
        }
        if (this.trySameItemMerge(event, left, right)) {
            return;
        }
        this.preventLevelClamp(event, left, right);
    }

    private void dispatchBySubject(AnvilUpdateEvent event, ItemStack left, ItemStack right) {
        boolean creative = event.getPlayer() != null && event.getPlayer().isCreative();
        BookSpecs.Ascension ascension = UEComponents.ascensionSpecOf(right);
        if (ascension != null) {
            if (left.is(Items.ENCHANTED_BOOK)) {
                this.applyTranscription(event, left, ascension, creative);
                return;
            }
            AscensionLogic.resolveAscension(left, ascension, creative)
                    .ifPresent(a -> this.applyAscension(event, left, a));
            return;
        }
        BookSpecs.Inscription inscription = UEComponents.inscriptionSpecOf(right);
        if (inscription != null) {
            InscriptionLogic.resolve(left, inscription, creative).ifPresent(res -> {
                event.setOutput(res.output());
                event.setCost(res.cost());
                event.setMaterialCost(1);
            });
            return;
        }
        BookSpecs.Upgrade upgrade = UEComponents.upgradeSpecOf(right);
        if (upgrade != null) {
            this.applyUpgrade(event, left, upgrade);
        }
    }

    private boolean applyBookAdvance(AnvilUpdateEvent event, ItemStack left, ItemStack right) {
        BookSpecs.Inscription book = UEComponents.inscriptionSpecOf(left);
        if (book == null) {
            return false;
        }
        boolean creative = event.getPlayer() != null && event.getPlayer().isCreative();
        BookSpecs.Ascension ascension = UEComponents.ascensionSpecOf(right);
        if (ascension != null) {
            AscensionTier toTier = AscensionTier.of(ascension.toTier()).orElse(null);
            if (toTier == null) {
                return false;
            }
            if (ascension.isTargeted()) {
                ResourceLocation pinned = ascension.applicable().orElseThrow();
                for (BookSpecs.Inscription.Entry entry : book.entries()) {
                    if (!entry.enchantment().equals(pinned)) {
                        return false;
                    }
                }
            }
            Optional<BookSpecs.Inscription> advanced = InscriptionLogic.advanceTier(
                    book, ascension.fromTier(), toTier, creative);
            if (advanced.isEmpty()) {
                return false;
            }
            int cost = 1;
            for (BookSpecs.Inscription.Entry entry : advanced.get().entries()) {
                StageDefinition stage = StageLookup.stageOf(entry.enchantment(), toTier.asLineageTier()).orElse(null);
                if (stage != null) {
                    cost = Math.max(cost, stage.definition().anvilCost());
                }
            }
            event.setOutput(BookFactory.inscription(advanced.get()));
            event.setCost(cost);
            event.setMaterialCost(1);
            return true;
        }
        BookSpecs.Upgrade upgrade = UEComponents.upgradeSpecOf(right);
        if (upgrade != null) {
            Optional<BookSpecs.Inscription> raised = InscriptionLogic.upgradeEntries(
                    book, upgrade.tier(), upgrade.targetLevel());
            if (raised.isEmpty()) {
                return false;
            }
            event.setOutput(BookFactory.inscription(raised.get()));
            event.setCost(UPGRADE_COST);
            event.setMaterialCost(1);
            return true;
        }
        return false;
    }

    private void applyBookMerge(AnvilUpdateEvent event, ItemStack left, ItemStack right) {
        BookSpecs.Inscription leftIn = UEComponents.inscriptionSpecOf(left);
        BookSpecs.Inscription rightIn = UEComponents.inscriptionSpecOf(right);
        if (leftIn != null && rightIn != null) {
            InscriptionLogic.mergeBooks(leftIn, rightIn).ifPresent(merged -> {
                event.setOutput(BookFactory.inscription(merged.payload()));
                event.setCost(mergeCost(event, left, right, merged.cost()));
                event.setMaterialCost(1);
            });
            return;
        }
        BookSpecs.Upgrade leftUp = UEComponents.upgradeSpecOf(left);
        BookSpecs.Upgrade rightUp = UEComponents.upgradeSpecOf(right);
        if (leftUp != null && rightUp != null && leftUp.tier() == rightUp.tier()) {
            int current = Math.max(leftUp.targetLevel(), rightUp.targetLevel());
            int target = leftUp.targetLevel() == rightUp.targetLevel()
                    ? Math.min(current + 1, ReloadEvents.globalMaxLevel())
                    : current;
            if (target <= current) {
                return;
            }
            ItemStack out = BookFactory.create(BookSubject.UPGRADE, leftUp.tier().asViewTier());
            UEComponents.setUpgradeSpec(out, new BookSpecs.Upgrade(leftUp.tier(), target));
            event.setOutput(out);
            event.setCost(mergeCost(event, left, right, UPGRADE_COST));
            event.setMaterialCost(1);
        }
    }

    private static int mergeCost(AnvilUpdateEvent event, ItemStack left, ItemStack right, int operationCost) {
        int priorLeft = ItemMergeLogic.getRepairCost(left);
        int priorRight = ItemMergeLogic.getRepairCost(right);
        ItemStack out = event.getOutput();
        if (!out.isEmpty()) {
            ItemMergeLogic.setRepairCost(out,
                    AnvilMenu.calculateIncreasedRepairCost(Math.max(priorLeft, priorRight)));
        }
        return Math.max(1, priorLeft + priorRight + operationCost);
    }

    private void applyAscension(AnvilUpdateEvent event, ItemStack left, AscensionLogic.Ascension a) {
        ResourceLocation rootId = BuiltInRegistries.ENCHANTMENT.getKey(a.root());
        if (rootId == null) {
            return;
        }
        ItemStack out = left.copy();
        AscensionData before = UEComponents.ascensionOf(out);
        int oldTier = before.stageOf(rootId).map(UERoots::tierOfStage).orElse(0);
        int newTier = UERoots.tierOfStage(a.stageId());
        if (!UEEvents.fireTierUpgrade(out, rootId, com.lyingice.ultraenchantment.logic.UELookups.holder(a.root()),
                oldTier, newTier, before.tierLevelOf(rootId), 1,
                UltraEnchantTierUpgradeEvent.Source.ANVIL_BOOK)) {
            return;
        }
        AscensionData data = before.with(rootId, a.stageId());
        UEComponents.setAscension(out, data);
        if (oldTier == 0) {
            UEEvents.fireLockChange(out, rootId, com.lyingice.ultraenchantment.logic.UELookups.holder(a.root()),
                    true, UltraEnchantLockChangeEvent.Cause.API);
        }
        Map<Enchantment, Integer> table = new LinkedHashMap<>(EnchantmentHelper.getEnchantments(out));
        table.put(a.root(), a.level());
        UEComponents.setRawEnchantments(out, table);
        event.setOutput(out);
        event.setCost(a.cost());
        event.setMaterialCost(1);
    }

    private void applyTranscription(AnvilUpdateEvent event, ItemStack vanillaBook,
                                    BookSpecs.Ascension spec, boolean creative) {
        if (spec.fromTier() != LineageTier.NATIVE) {
            return;
        }
        AscensionTier toTier = AscensionTier.of(spec.toTier()).orElse(null);
        if (toTier == null) {
            return;
        }
        ItemStack baseBook = BookSplit.baseOnly(vanillaBook);
        if (baseBook.isEmpty()) {
            return;
        }
        InscriptionLogic.transcribe(baseBook, toTier, creative).ifPresent(t -> {
            event.setOutput(BookFactory.inscription(t.payload()));
            event.setCost(t.cost());
            event.setMaterialCost(1);
        });
    }

    private void applyUpgrade(AnvilUpdateEvent event, ItemStack left, BookSpecs.Upgrade spec) {
        ItemStack out = left.copy();
        AscensionData data = UEComponents.ascensionOf(out);
        Map<Enchantment, Integer> current = EnchantmentHelper.getEnchantments(out);
        for (Map.Entry<Enchantment, Integer> entry : current.entrySet()) {
            Enchantment ench = entry.getKey();
            if (entry.getValue() <= 0) {
                continue;
            }
            ResourceLocation rootId = BuiltInRegistries.ENCHANTMENT.getKey(ench);
            if (rootId == null) {
                continue;
            }
            var currentTier = AscensionTier.of(AscensionLogic.currentTierOf(out, rootId));
            if (currentTier.isEmpty() || currentTier.get() != spec.tier()) {
                continue;
            }
            int tierLevel = data.tierLevelOf(rootId);
            if (tierLevel <= 0) {
                continue;
            }
            int datapackMax = StageLookup.maxLevelOf(currentTier.get().asLineageTier(), rootId, spec.targetLevel());
            int cap = StageLookup.effectiveCap(ench, currentTier.get().asLineageTier(), rootId, datapackMax);
            int target = Math.min(spec.targetLevel(), cap);
            if (tierLevel >= target) {
                continue;
            }
            int tier = currentTier.get().ordinal() + 1;
            if (!UEEvents.fireTierUpgrade(out, rootId, com.lyingice.ultraenchantment.logic.UELookups.holder(ench),
                    tier, tier, tierLevel, target, UltraEnchantTierUpgradeEvent.Source.UPGRADE_BOOK)) {
                continue;
            }
            UEComponents.setAscension(out, data.withTierLevel(rootId, target));
            event.setOutput(out);
            event.setCost(UEEnchantRegistry.upgradeCost(rootId, UPGRADE_COST, target));
            event.setMaterialCost(1);
            return;
        }
    }

    private boolean trySameItemMerge(AnvilUpdateEvent event, ItemStack left, ItemStack right) {
        var merge = ItemMergeLogic.merge(left, right, event.getName());
        if (merge.isEmpty()) {
            return false;
        }
        event.setOutput(merge.get().output());
        event.setCost(merge.get().cost());
        event.setMaterialCost(0);
        return true;
    }

    private void preventLevelClamp(AnvilUpdateEvent event, ItemStack left, ItemStack right) {
        if (right.isEmpty() || !left.isDamageableItem()) {
            return;
        }
        if (!left.getItem().isValidRepairItem(left, right)) {
            return;
        }
        int damage = left.getDamageValue();
        if (damage <= 0) {
            return;
        }
        int perUnit = Math.max(1, left.getMaxDamage() / 4);
        int units = Math.min(right.getCount(), (damage + perUnit - 1) / perUnit);
        if (units <= 0) {
            return;
        }
        ItemStack out = left.copy();
        out.setDamageValue(Math.max(damage - perUnit * units, 0));
        event.setOutput(out);
        event.setCost(Math.max(1, units));
        event.setMaterialCost(units);
    }
}
