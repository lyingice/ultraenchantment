package com.lyingice.ultraenchantment.menu;

import com.lyingice.ultraenchantment.Ultraenchantment;
import com.lyingice.ultraenchantment.block.entity.EnchantmentLibraryBlockEntity;
import com.lyingice.ultraenchantment.content.AscensionTier;
import com.lyingice.ultraenchantment.content.BookSpecs;
import com.lyingice.ultraenchantment.content.CodexData;
import com.lyingice.ultraenchantment.content.LineageTier;
import com.lyingice.ultraenchantment.logic.BookFactory;
import com.lyingice.ultraenchantment.logic.BookSplit;
import com.lyingice.ultraenchantment.logic.EnergyMath;
import com.lyingice.ultraenchantment.logic.StageLookup;
import com.lyingice.ultraenchantment.registry.UEBlocks;
import com.lyingice.ultraenchantment.registry.UEComponents;
import com.lyingice.ultraenchantment.registry.UEItems;
import com.lyingice.ultraenchantment.registry.UEMenus;
import com.lyingice.ultraenchantment.registry.UEPlayerData;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

/** 附魔图书馆容器菜单。 */
public class LibraryMenu extends AbstractContainerMenu {

    public static final int INPUT_SLOT = 0;
    public static final int OUTPUT_SLOT = 1;
    public static final int PLAYER_INV_START = 2;
    public static final int ROWS = 3;

    public static final int BTN_EXTRACT = 0;
    public static final int BTN_TIER_UP = 10;
    public static final int BTN_TIER_DOWN = 20;
    public static final int BTN_LEVEL_UP = 30;
    public static final int BTN_LEVEL_DOWN = 40;
    public static final int BTN_SCROLL_UP = 200;
    public static final int BTN_SCROLL_DOWN = 201;

    private static final int DATA_HEADER = 10;
    private static final int DATA_STRIDE = 7;
    private static final int DATA_TOTAL = 0;
    private static final int DATA_SCROLL = 1;
    private static final int DATA_LEVEL = 2;
    private static final int DATA_STATUS = 6;

    private static final int F_ENCH = 0;
    private static final int F_TIER = 1;
    private static final int F_ENERGY = 2;
    private static final int F_MAX = 3;
    private static final int F_LEVEL = 4;
    private static final int F_COST = 5;
    private static final int F_TIER_MASK = 6;

    public static final int STATUS_NONE = 0;
    public static final int STATUS_OK = 1;
    public static final int STATUS_OUTPUT_BUSY = 2;
    public static final int STATUS_NOT_ENOUGH = 3;
    public static final int STATUS_NO_TIER = 4;

    private static final int DATA_STOCK = DATA_HEADER + ROWS * DATA_STRIDE;
    public static final int STOCK_DETAIL_MAX = 6;
    private static final int STOCK_STRIDE = 2 + STOCK_DETAIL_MAX * 2;
    private static final int DATA_SIZE = DATA_STOCK + 3 * STOCK_STRIDE;

    private final Player player;
    private final BlockPos pos;
    private final ContainerLevelAccess access;
    private final boolean clientSide;

    private final Container input = new SimpleContainer(1) {
        @Override
        public void setChanged() {
            super.setChanged();
            LibraryMenu.this.slotsChanged(this);
        }
    };
    private final Container output = new SimpleContainer(1) {
        @Override
        public void setChanged() {
            super.setChanged();
            LibraryMenu.this.slotsChanged(this);
        }
    };
    private final LibraryData data = new LibraryData();
    private int scroll = 0;
    private int status = STATUS_NONE;
    private final Map<ResourceLocation, LineageTier> selectedTier = new LinkedHashMap<>();
    private final Map<ResourceLocation, Integer> selectedLevel = new LinkedHashMap<>();

    public record Row(Enchantment root, ResourceLocation rootId, AscensionTier tier,
                      int energy, int maxLevel, int level, int cost, int tierMask) {
        public boolean affordable() {
            return this.maxLevel > 0 && this.energy >= this.cost;
        }
    }

    private record ListSource(List<ResourceLocation> roots, Map<ResourceLocation, Integer> tierMasks) {}

    private record Yield(LineageTier tier, int levelPoints, boolean genericBook,
                         @Nullable ResourceLocation targetedRoot) {
        static Yield ofLevel(LineageTier tier, int points) {
            return new Yield(tier, points, false, null);
        }

        static Yield ofGenericBook(LineageTier tier) {
            return new Yield(tier, 0, true, null);
        }

        static Yield ofTargetedBook(LineageTier tier, ResourceLocation rootId) {
            return new Yield(tier, 0, false, rootId);
        }
    }

    public LibraryMenu(int windowId, Inventory inventory, BlockPos pos) {
        this(windowId, inventory, pos, inventory.player.level().isClientSide()
                ? ContainerLevelAccess.NULL
                : ContainerLevelAccess.create(inventory.player.level(), pos));
    }

    public LibraryMenu(int windowId, Inventory inventory, BlockPos pos, ContainerLevelAccess access) {
        super(UEMenus.ENCHANTMENT_LIBRARY.get(), windowId);
        this.player = inventory.player;
        this.pos = pos;
        this.access = access;
        this.clientSide = inventory.player.level().isClientSide();

        this.addSlot(new Slot(this.input, 0, 10, 14) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return isDepositable(stack);
            }
        });
        this.addSlot(new Slot(this.output, 0, 34, 14) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }
        });
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(inventory, col + row * 9 + 9, 49 + col * 18, 149 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(inventory, col, 49 + col * 18, 207));
        }
        this.addDataSlots(this.data);
        if (!this.clientSide) {
            this.refreshData();
        }
    }

    public static boolean isDepositable(ItemStack stack) {
        if (isVanillaEnchantedBook(stack)) {
            return true;
        }
        if (!UEItems.isAdvancedBook(stack)) {
            return false;
        }
        BookSpecs.Inscription inscription = UEComponents.inscriptionSpecOf(stack);
        if (inscription != null && !inscription.isEmpty()) {
            return true;
        }
        if (UEComponents.upgradeSpecOf(stack) != null) {
            return true;
        }
        return UEComponents.ascensionSpecOf(stack) != null;
    }

    public static boolean isVanillaEnchantedBook(ItemStack stack) {
        return stack.is(Items.ENCHANTED_BOOK) && !EnchantmentHelper.getEnchantments(stack).isEmpty();
    }

    @Override
    public void slotsChanged(Container container) {
        super.slotsChanged(container);
        if (container == this.input && !this.clientSide) {
            this.tryDeposit();
        }
        if (!this.clientSide) {
            this.refreshData();
        }
    }

    private void tryDeposit() {
        ItemStack stack = this.input.getItem(0);
        if (stack.isEmpty()) {
            return;
        }
        EnchantmentLibraryBlockEntity library = this.library();
        if (library == null) {
            return;
        }
        List<Yield> yields = new ArrayList<>();
        List<CodexData.UnlockedTier> unlocks = new ArrayList<>();
        List<ResourceLocation> nativeRoots = new ArrayList<>();
        List<ItemStack> sideBooks = new ArrayList<>();

        BookSpecs.Inscription insc = UEComponents.inscriptionSpecOf(stack);
        BookSpecs.Upgrade upgrade = UEComponents.upgradeSpecOf(stack);
        BookSpecs.Ascension ascension = UEComponents.ascensionSpecOf(stack);

        if (isVanillaEnchantedBook(stack)) {
            BookSplit.Split split = BookSplit.of(stack);
            ItemStack baseBook = split.vanilla();
            int sum = 0;
            if (!baseBook.isEmpty()) {
                for (Map.Entry<Enchantment, Integer> e : EnchantmentHelper.getEnchantments(baseBook).entrySet()) {
                    ResourceLocation rootId = BuiltInRegistries.ENCHANTMENT.getKey(e.getKey());
                    if (rootId == null) {
                        continue;
                    }
                    sum += EnergyMath.levelToPoints(e.getValue());
                    nativeRoots.add(rootId);
                }
            }
            if (sum > 0) {
                yields.add(Yield.ofLevel(LineageTier.NATIVE, sum));
            }
            for (ItemStack advancedBook : split.advanced()) {
                BookSpecs.Inscription spec = UEComponents.inscriptionSpecOf(advancedBook);
                if (spec != null) {
                    for (BookSpecs.Inscription.Entry entry : spec.entries()) {
                        unlocks.add(new CodexData.UnlockedTier(entry.enchantment(), spec.tier()));
                        nativeRoots.add(entry.enchantment());
                    }
                }
                sideBooks.add(advancedBook);
            }
            if (yields.isEmpty() && sideBooks.isEmpty()) {
                return;
            }
        } else if (insc != null && !insc.isEmpty()) {
            LineageTier tier = insc.tier().asLineageTier();
            int sum = 0;
            for (BookSpecs.Inscription.Entry entry : insc.entries()) {
                sum += EnergyMath.levelToPoints(entry.level());
                unlocks.add(new CodexData.UnlockedTier(entry.enchantment(), insc.tier()));
                nativeRoots.add(entry.enchantment());
            }
            yields.add(Yield.ofLevel(tier, sum));
        } else if (upgrade != null) {
            yields.add(Yield.ofLevel(upgrade.tier().asLineageTier(),
                    EnergyMath.scaled(EnergyMath.levelToPoints(upgrade.targetLevel()),
                            EnergyMath.GENERIC_MULTIPLIER)));
        } else if (ascension != null) {
            LineageTier to = ascension.toTier();
            if (!EnchantmentLibraryBlockEntity.isBookTier(to)) {
                Ultraenchantment.LOGGER.warn("[library] 拒绝存入 toTier={} 的进阶书", to.id());
                return;
            }
            if (ascension.applicable().isPresent()) {
                yields.add(Yield.ofTargetedBook(to, ascension.applicable().get()));
            } else {
                yields.add(Yield.ofGenericBook(to));
            }
            AscensionTier unlockTier = AscensionTier.of(to).orElse(null);
            if (unlockTier != null) {
                ascension.applicable().ifPresent(root -> {
                    unlocks.add(new CodexData.UnlockedTier(root, unlockTier));
                    nativeRoots.add(root);
                });
            }
        } else {
            return;
        }

        for (Yield yield : yields) {
            if (yield.levelPoints() > 0 && library.roomForLevel(yield.tier()) < yield.levelPoints()) {
                return;
            }
            if (yield.genericBook() && !library.roomForGenericBook(yield.tier())) {
                return;
            }
            if (yield.targetedRoot() != null && !library.roomForTargetedBook(yield.tier(), yield.targetedRoot())) {
                return;
            }
        }
        for (Yield yield : yields) {
            if (yield.levelPoints() > 0) {
                library.addLevelEnergy(yield.tier(), yield.levelPoints());
            } else if (yield.genericBook()) {
                library.addGenericBook(yield.tier());
            } else if (yield.targetedRoot() != null) {
                library.addTargetedBook(yield.tier(), yield.targetedRoot());
            }
        }
        this.input.setItem(0, ItemStack.EMPTY);
        BookSplit.give(this.player, sideBooks);
        this.onDeposited(unlocks, nativeRoots);
    }

    protected void onDeposited(List<CodexData.UnlockedTier> unlocks, List<ResourceLocation> nativeRoots) {
        if (this.clientSide) {
            return;
        }
        CodexData before = UEPlayerData.codex(this.player);
        CodexData after = before;
        for (CodexData.UnlockedTier unlock : unlocks) {
            after = after.with(unlock.root(), unlock.tier());
        }
        for (ResourceLocation root : nativeRoots) {
            after = after.withNative(root);
        }
        if (after != before) {
            UEPlayerData.setCodex(this.player, after);
        }
    }

    private void extract(int rowIndex) {
        if (this.clientSide) {
            return;
        }
        Row row = this.rowAt(rowIndex);
        EnchantmentLibraryBlockEntity library = this.library();
        if (row == null || library == null) {
            return;
        }
        if (!this.output.getItem(0).isEmpty()) {
            this.status = STATUS_OUTPUT_BUSY;
            this.refreshData();
            return;
        }
        if (row.maxLevel() <= 0) {
            this.status = STATUS_NO_TIER;
            this.refreshData();
            return;
        }
        if (!library.spendLevelEnergy(row.tier().asLineageTier(), row.cost())) {
            this.status = STATUS_NOT_ENOUGH;
            this.refreshData();
            return;
        }
        this.output.setItem(0, BookFactory.inscription(new BookSpecs.Inscription(
                row.tier(), List.of(new BookSpecs.Inscription.Entry(row.rootId(), row.level())))));
        this.status = STATUS_OK;
        this.refreshData();
    }

    private void cycleTier(int rowIndex, boolean up) {
        Row row = this.rowAt(rowIndex);
        if (row == null) {
            return;
        }
        List<LineageTier> options = new ArrayList<>();
        for (LineageTier tier : LineageTier.values()) {
            if ((row.tierMask() & (1 << tier.ordinal())) != 0) {
                options.add(tier);
            }
        }
        if (options.size() < 2) {
            return;
        }
        int at = options.indexOf(row.tier().asLineageTier());
        int next = Math.floorMod(at + (up ? 1 : -1), options.size());
        this.selectedTier.put(row.rootId(), options.get(next));
        this.refreshData();
    }

    private void bumpLevel(int rowIndex, int delta) {
        Row row = this.rowAt(rowIndex);
        if (row == null || row.maxLevel() <= 0) {
            return;
        }
        this.selectedLevel.put(row.rootId(),
                Math.max(1, Math.min(row.maxLevel(), row.level() + delta)));
        this.refreshData();
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id == BTN_SCROLL_UP || id == BTN_SCROLL_DOWN) {
            this.scroll = Math.max(0, id == BTN_SCROLL_UP ? this.scroll - 1 : this.scroll + 1);
            this.clampScroll();
            this.refreshData();
            return true;
        }
        if (id >= BTN_EXTRACT && id < BTN_EXTRACT + ROWS) {
            this.extract(id - BTN_EXTRACT);
            return true;
        }
        if (id >= BTN_TIER_UP && id < BTN_TIER_UP + ROWS) {
            this.cycleTier(id - BTN_TIER_UP, true);
            return true;
        }
        if (id >= BTN_TIER_DOWN && id < BTN_TIER_DOWN + ROWS) {
            this.cycleTier(id - BTN_TIER_DOWN, false);
            return true;
        }
        if (id >= BTN_LEVEL_UP && id < BTN_LEVEL_UP + ROWS) {
            this.bumpLevel(id - BTN_LEVEL_UP, 1);
            return true;
        }
        if (id >= BTN_LEVEL_DOWN && id < BTN_LEVEL_DOWN + ROWS) {
            this.bumpLevel(id - BTN_LEVEL_DOWN, -1);
            return true;
        }
        return false;
    }

    public void refreshData() {
        EnchantmentLibraryBlockEntity library = this.library();
        Registry<Enchantment> registry = BuiltInRegistries.ENCHANTMENT;
        ListSource source = this.listSource();
        List<ResourceLocation> roots = source.roots();
        this.clampScrollTo(roots.size());
        this.data.set(DATA_TOTAL, roots.size());
        this.data.set(DATA_SCROLL, this.scroll);
        this.data.set(DATA_STATUS, this.status);
        for (LineageTier tier : LineageTier.values()) {
            this.data.set(DATA_LEVEL + tier.ordinal(), library == null ? 0 : library.levelEnergy(tier));
        }
        this.writeStock(library);

        for (int i = 0; i < ROWS; i++) {
            int base = DATA_HEADER + i * DATA_STRIDE;
            int index = this.scroll + i;
            if (library == null || index >= roots.size()) {
                this.clearRow(base);
                continue;
            }
            ResourceLocation rootId = roots.get(index);
            Enchantment value = registry.get(rootId);
            if (value == null) {
                this.clearRow(base);
                continue;
            }
            int mask = source.tierMasks().getOrDefault(rootId, 0);
            LineageTier tier = this.effectiveTier(rootId, mask);
            if (tier == LineageTier.NATIVE) {
                this.clearRow(base);
                continue;
            }
            int maxLevel = StageLookup.maxLevelOf(tier, rootId, 0);
            int level = Math.max(1, Math.min(Math.max(1, maxLevel), this.selectedLevel.getOrDefault(rootId, 1)));
            this.data.set(base + F_ENCH, registry.getId(value));
            this.data.set(base + F_TIER, tier.ordinal() - 1);
            this.data.set(base + F_ENERGY, library.levelEnergy(tier));
            this.data.set(base + F_MAX, maxLevel);
            this.data.set(base + F_LEVEL, level);
            this.data.set(base + F_COST, EnergyMath.costToReach(level, 0));
            this.data.set(base + F_TIER_MASK, mask);
        }
    }

    private void clearRow(int base) {
        for (int f = 0; f < DATA_STRIDE; f++) {
            this.data.set(base + f, 0);
        }
        this.data.set(base + F_ENCH, -1);
    }

    private ListSource listSource() {
        List<ResourceLocation> roots = new ArrayList<>();
        Map<ResourceLocation, Integer> masks = new LinkedHashMap<>();
        for (CodexData.UnlockedTier entry : UEPlayerData.codex(this.player).unlockedTiers()) {
            ResourceLocation root = entry.root();
            LineageTier tier = entry.tier().asLineageTier();
            if (StageLookup.maxLevelOf(tier, root, 0) <= 0) {
                continue;
            }
            if (!masks.containsKey(root)) {
                roots.add(root);
                masks.put(root, 0);
            }
            masks.put(root, masks.get(root) | (1 << tier.ordinal()));
        }
        return new ListSource(roots, masks);
    }

    private LineageTier effectiveTier(ResourceLocation rootId, int mask) {
        LineageTier stored = this.selectedTier.get(rootId);
        if (stored != null && (mask & (1 << stored.ordinal())) != 0) {
            return stored;
        }
        LineageTier best = LineageTier.NATIVE;
        for (LineageTier tier : LineageTier.values()) {
            if ((mask & (1 << tier.ordinal())) != 0) {
                best = tier;
            }
        }
        return best;
    }

    private void writeStock(@Nullable EnchantmentLibraryBlockEntity library) {
        Registry<Enchantment> registry = BuiltInRegistries.ENCHANTMENT;
        for (LineageTier tier : LineageTier.values()) {
            if (!EnchantmentLibraryBlockEntity.isBookTier(tier)) {
                continue;
            }
            int base = DATA_STOCK + bookTierIndex(tier) * STOCK_STRIDE;
            this.data.set(base, library == null ? 0 : library.genericBooks(tier));
            this.data.set(base + 1, library == null ? 0 : library.targetedBookTotal(tier));
            List<Map.Entry<ResourceLocation, Integer>> entries =
                    library == null ? List.of() : library.targetedEntries(tier);
            for (int i = 0; i < STOCK_DETAIL_MAX; i++) {
                int slot = base + 2 + i * 2;
                if (i < entries.size()) {
                    Enchantment value = registry.get(entries.get(i).getKey());
                    this.data.set(slot, value == null ? -1 : registry.getId(value));
                    this.data.set(slot + 1, entries.get(i).getValue());
                } else {
                    this.data.set(slot, -1);
                    this.data.set(slot + 1, 0);
                }
            }
        }
    }

    private static int bookTierIndex(LineageTier tier) {
        return tier.ordinal() - 1;
    }

    @Nullable
    public Row rowAt(int rowIndex) {
        if (rowIndex < 0 || rowIndex >= ROWS) {
            return null;
        }
        int base = DATA_HEADER + rowIndex * DATA_STRIDE;
        int enchantmentId = this.data.get(base);
        if (enchantmentId < 0) {
            return null;
        }
        AscensionTier[] tiers = AscensionTier.values();
        int tierOrdinal = this.data.get(base + 1);
        if (tierOrdinal < 0 || tierOrdinal >= tiers.length) {
            return null;
        }
        Enchantment root = BuiltInRegistries.ENCHANTMENT.byId(enchantmentId);
        if (root == null) {
            return null;
        }
        ResourceLocation rootId = BuiltInRegistries.ENCHANTMENT.getKey(root);
        if (rootId == null) {
            return null;
        }
        return new Row(root, rootId, tiers[tierOrdinal],
                this.data.get(base + F_ENERGY), this.data.get(base + F_MAX),
                this.data.get(base + F_LEVEL), this.data.get(base + F_COST),
                this.data.get(base + F_TIER_MASK));
    }

    public int status() {
        return this.data.get(DATA_STATUS);
    }

    public int totalEntries() {
        return this.data.get(DATA_TOTAL);
    }

    public int levelEnergy(LineageTier tier) {
        return this.data.get(DATA_LEVEL + tier.ordinal());
    }

    public int genericBooks(LineageTier tier) {
        return EnchantmentLibraryBlockEntity.isBookTier(tier)
                ? this.data.get(DATA_STOCK + bookTierIndex(tier) * STOCK_STRIDE) : 0;
    }

    public int targetedBookTotal(LineageTier tier) {
        return EnchantmentLibraryBlockEntity.isBookTier(tier)
                ? this.data.get(DATA_STOCK + bookTierIndex(tier) * STOCK_STRIDE + 1) : 0;
    }

    public record StockEntry(Enchantment root, int count) {}

    public List<StockEntry> targetedBooks(LineageTier tier) {
        if (!EnchantmentLibraryBlockEntity.isBookTier(tier)) {
            return List.of();
        }
        int base = DATA_STOCK + bookTierIndex(tier) * STOCK_STRIDE;
        List<StockEntry> out = new ArrayList<>();
        for (int i = 0; i < STOCK_DETAIL_MAX; i++) {
            int enchantmentId = this.data.get(base + 2 + i * 2);
            int count = this.data.get(base + 2 + i * 2 + 1);
            if (enchantmentId < 0 || count <= 0) {
                continue;
            }
            Enchantment root = BuiltInRegistries.ENCHANTMENT.byId(enchantmentId);
            if (root != null) {
                out.add(new StockEntry(root, count));
            }
        }
        return out;
    }

    public int scrollOffset() {
        return this.data.get(DATA_SCROLL);
    }

    public boolean canScrollUp() {
        return this.scrollOffset() > 0;
    }

    public boolean canScrollDown() {
        return this.scrollOffset() + ROWS < this.totalEntries();
    }

    public boolean hasOutput() {
        return !this.output.getItem(0).isEmpty();
    }

    private void clampScroll() {
        this.clampScrollTo(this.data.get(DATA_TOTAL));
    }

    private void clampScrollTo(int total) {
        int max = Math.max(0, total - ROWS);
        if (this.scroll > max) {
            this.scroll = max;
        }
        if (this.scroll < 0) {
            this.scroll = 0;
        }
    }

    @Nullable
    private EnchantmentLibraryBlockEntity library() {
        if (this.clientSide) {
            return null;
        }
        return this.player.level().getBlockEntity(this.pos) instanceof EnchantmentLibraryBlockEntity be ? be : null;
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(this.access, player, UEBlocks.ENCHANTMENT_LIBRARY.get());
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = this.slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        if (index == OUTPUT_SLOT || index == INPUT_SLOT) {
            if (!this.moveItemStackTo(stack, PLAYER_INV_START, this.slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else if (isDepositable(stack)) {
            if (!this.moveItemStackTo(stack, INPUT_SLOT, INPUT_SLOT + 1, false)) {
                return ItemStack.EMPTY;
            }
        } else {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return copy;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        this.access.execute((level, pos) -> {
            clearContainer(player, this.input);
            clearContainer(player, this.output);
        });
    }

    private static final class LibraryData implements ContainerData {
        private final int[] values = new int[DATA_SIZE];

        @Override
        public int get(int index) {
            return index >= 0 && index < this.values.length ? this.values[index] : 0;
        }

        @Override
        public void set(int index, int value) {
            if (index >= 0 && index < this.values.length) {
                this.values[index] = value;
            }
        }

        @Override
        public int getCount() {
            return this.values.length;
        }
    }
}
