package com.lyingice.ultraenchantment.menu;

import com.lyingice.ultraenchantment.api.event.UltraEnchantLockChangeEvent;
import com.lyingice.ultraenchantment.api.event.UltraEnchantTierUpgradeEvent;
import com.lyingice.ultraenchantment.block.entity.EnchantmentLibraryBlockEntity;
import com.lyingice.ultraenchantment.content.AscensionData;
import com.lyingice.ultraenchantment.content.CodexData;
import com.lyingice.ultraenchantment.content.LineageTier;
import com.lyingice.ultraenchantment.logic.AscensionLogic;
import com.lyingice.ultraenchantment.logic.EnergyMath;
import com.lyingice.ultraenchantment.logic.KeyBooks;
import com.lyingice.ultraenchantment.logic.StageLookup;
import com.lyingice.ultraenchantment.logic.UEEvents;
import com.lyingice.ultraenchantment.logic.UELookups;
import com.lyingice.ultraenchantment.logic.UERoots;
import com.lyingice.ultraenchantment.registry.UEBlocks;
import com.lyingice.ultraenchantment.registry.UEComponents;
import com.lyingice.ultraenchantment.registry.UEMenus;
import com.lyingice.ultraenchantment.registry.UEPlayerData;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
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
import net.minecraft.world.level.block.EnchantmentTableBlock;

/** 附魔进阶台容器菜单。 */
public class AscensionTableMenu extends AbstractContainerMenu {

    public static final int ITEM_SLOT = 0;
    public static final int PLAYER_INV_START = 1;
    public static final int ROWS = 4;

    public static final int BTN_TIER_UP = 0;
    public static final int BTN_TIER_DOWN = 100;
    public static final int BTN_LEVEL_UP = 200;
    public static final int BTN_LEVEL_DOWN = 300;
    public static final int BTN_APPLY = 400;
    public static final int BTN_CLEAR = 401;
    public static final int BTN_SCROLL_UP = 402;
    public static final int BTN_SCROLL_DOWN = 403;
    public static final int BTN_TIER_SET = 500;

    public static final int STATUS_NONE = 0;
    public static final int STATUS_OK = 1;
    public static final int STATUS_NO_ITEM = 2;
    public static final int STATUS_NO_SELECTION = 3;
    public static final int STATUS_LOCKED = 4;
    public static final int STATUS_NOT_ENOUGH = 5;
    public static final int STATUS_CANCELLED = 6;
    public static final int STATUS_NO_LIBRARY = 7;
    public static final int STATUS_TIER_LOCKED = 8;
    public static final int STATUS_TIER_MISSING = 9;
    public static final int STATUS_NO_KEY_BOOK = 10;

    private static final int DATA_TOTAL = 0;
    private static final int DATA_SCROLL = 1;
    private static final int DATA_STATUS = 2;
    private static final int DATA_HEADER = 3;
    private static final int DATA_STRIDE = 14;
    private static final int DATA_SIZE = DATA_HEADER + ROWS * DATA_STRIDE;

    private static final int F_ENCH = 0;
    private static final int F_UNLOCK = 1;
    private static final int F_MAX_BASE = 2;
    private static final int F_TIER = 6;
    private static final int F_LEVEL = 7;
    private static final int F_KEY_BOOK = 8;
    private static final int F_AFFORDABLE = 9;
    private static final int F_LEVEL_COST = 10;
    private static final int F_KEY_TARGETED = 11;
    private static final int F_KEY_GENERIC = 12;
    private static final int F_LEVEL_STOCK = 13;

    private final Player player;
    private final BlockPos pos;
    private final ContainerLevelAccess access;
    private final boolean clientSide;

    private final Container itemSlot = new SimpleContainer(1) {
        @Override
        public void setChanged() {
            super.setChanged();
            AscensionTableMenu.this.slotsChanged(this);
        }
    };
    private final TableData data = new TableData();
    private int scroll = 0;
    private int status = STATUS_NONE;
    private final Map<ResourceLocation, Selection> selections = new LinkedHashMap<>();
    private final Set<ResourceLocation> lockedRoots = new LinkedHashSet<>();
    private final Map<ResourceLocation, Integer> itemUnlocks = new LinkedHashMap<>();

    private record Selection(int tierOrdinal, int level) {}

    public AscensionTableMenu(int windowId, Inventory inventory, BlockPos pos) {
        this(windowId, inventory, pos, inventory.player.level().isClientSide()
                ? ContainerLevelAccess.NULL
                : ContainerLevelAccess.create(inventory.player.level(), pos));
    }

    public AscensionTableMenu(int windowId, Inventory inventory, BlockPos pos, ContainerLevelAccess access) {
        super(UEMenus.ASCENSION_TABLE.get(), windowId);
        this.player = inventory.player;
        this.pos = pos;
        this.access = access;
        this.clientSide = inventory.player.level().isClientSide();

        this.addSlot(new Slot(this.itemSlot, 0, 10, 18));
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(inventory, col + row * 9 + 9, 89 + col * 18, 159 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(inventory, col, 89 + col * 18, 217));
        }
        this.addDataSlots(this.data);
        if (!this.clientSide) {
            this.refreshData();
        }
    }

    private List<Enchantment> candidates() {
        ItemStack item = this.itemSlot.getItem(0);
        if (item.isEmpty()) {
            return List.of();
        }
        boolean isBook = item.is(Items.BOOK) || item.is(Items.ENCHANTED_BOOK);
        List<Enchantment> out = new ArrayList<>();
        Set<ResourceLocation> added = new LinkedHashSet<>();
        for (Enchantment ench : BuiltInRegistries.ENCHANTMENT) {
            if (ench.isTreasureOnly()) {
                // 保留 1.21 in_enchanting_table 的语义：宝藏附魔不是默认候选，
                // 但物品上已经带着的会在下面强制补进来。
                continue;
            }
            if (!isBook && !ench.canEnchant(item)) {
                continue;
            }
            ResourceLocation id = BuiltInRegistries.ENCHANTMENT.getKey(ench);
            if (id != null && added.add(id)) {
                out.add(ench);
            }
        }
        Set<ResourceLocation> present = new LinkedHashSet<>(UEComponents.ascensionOf(item).stages().keySet());
        for (Enchantment e : EnchantmentHelper.getEnchantments(item).keySet()) {
            ResourceLocation id = BuiltInRegistries.ENCHANTMENT.getKey(e);
            if (id != null) {
                present.add(id);
            }
        }
        for (ResourceLocation rootId : present) {
            if (added.add(rootId)) {
                Enchantment ench = BuiltInRegistries.ENCHANTMENT.get(rootId);
                if (ench != null) {
                    out.add(ench);
                }
            }
        }
        out.sort(Comparator.comparing(h -> {
            ResourceLocation id = BuiltInRegistries.ENCHANTMENT.getKey(h);
            return id == null ? "" : id.toString();
        }));
        return out;
    }

    private int maxLevelOf(ResourceLocation rootId, LineageTier tier) {
        if (tier == LineageTier.NATIVE) {
            Enchantment root = holderOf(rootId);
            return root == null ? 0 : Math.max(1, root.getMaxLevel());
        }
        int datapackMax = StageLookup.maxLevelOf(tier, rootId, 0);
        if (datapackMax <= 0) {
            return 0;
        }
        Enchantment root = holderOf(rootId);
        return root == null ? datapackMax : StageLookup.effectiveCap(root, tier, rootId, datapackMax);
    }

    @Nullable
    private Enchantment holderOf(ResourceLocation rootId) {
        return BuiltInRegistries.ENCHANTMENT.get(rootId);
    }

    private boolean isUnlocked(ResourceLocation rootId, LineageTier tier) {
        if ((this.itemUnlocks.getOrDefault(rootId, 0) & unlockBit(tier)) != 0) {
            return true;
        }
        return UEPlayerData.codex(this.player).isUnlocked(rootId, tier);
    }

    private List<EnchantmentLibraryBlockEntity> libraries() {
        List<EnchantmentLibraryBlockEntity> out = new ArrayList<>();
        if (this.clientSide) {
            return out;
        }
        for (BlockPos offset : EnchantmentTableBlock.BOOKSHELF_OFFSETS) {
            if (!(this.player.level().getBlockEntity(this.pos.offset(offset))
                    instanceof EnchantmentLibraryBlockEntity library)) {
                continue;
            }
            BlockPos between = this.pos.offset(offset.getX() / 2, offset.getY(), offset.getZ() / 2);
            if (!this.player.level().getBlockState(between).isAir()) {
                continue;
            }
            out.add(library);
        }
        return out;
    }

    private int pooledLevelEnergy(LineageTier tier) {
        int total = 0;
        for (EnchantmentLibraryBlockEntity library : this.libraries()) {
            total += library.levelEnergy(tier);
        }
        return total;
    }

    private void deductLevelEnergy(LineageTier tier, int amount) {
        if (amount <= 0) {
            return;
        }
        int remaining = amount;
        for (EnchantmentLibraryBlockEntity library : this.libraries()) {
            if (remaining <= 0) {
                break;
            }
            if (library.spendLevelEnergy(tier, remaining)) {
                remaining = 0;
            } else {
                remaining -= library.levelEnergy(tier);
            }
        }
    }

    private void refundLevelEnergy(LineageTier tier, int amount) {
        if (amount <= 0) {
            return;
        }
        int remaining = amount;
        for (EnchantmentLibraryBlockEntity library : this.libraries()) {
            if (remaining <= 0) {
                break;
            }
            remaining -= library.addLevelEnergy(tier, remaining);
        }
    }

    private int pooledTargetedBooks(ResourceLocation rootId, LineageTier tier) {
        int total = 0;
        for (EnchantmentLibraryBlockEntity library : this.libraries()) {
            total += library.targetedBooks(tier, rootId);
        }
        return total;
    }

    private int pooledGenericBooks(LineageTier tier) {
        int total = 0;
        for (EnchantmentLibraryBlockEntity library : this.libraries()) {
            total += library.genericBooks(tier);
        }
        return total;
    }

    private boolean consumeKeyBooks(ResourceLocation rootId, LineageTier tier, int amount) {
        for (int i = 0; i < amount; i++) {
            boolean taken = false;
            for (EnchantmentLibraryBlockEntity library : this.libraries()) {
                if (library.spendTargetedBook(tier, rootId)) {
                    taken = true;
                    break;
                }
            }
            if (!taken) {
                for (EnchantmentLibraryBlockEntity library : this.libraries()) {
                    if (library.spendGenericBook(tier)) {
                        taken = true;
                        break;
                    }
                }
            }
            if (!taken) {
                return false;
            }
        }
        return true;
    }

    @Nullable
    private Selection currentSelectionOf(ResourceLocation rootId) {
        ItemStack item = this.itemSlot.getItem(0);
        if (item.isEmpty()) {
            return null;
        }
        AscensionData data = UEComponents.ascensionOf(item);
        ResourceLocation stageId = data.stages().get(rootId);
        if (stageId != null) {
            LineageTier tier = tierOfStageId(stageId);
            if (tier != null && tier != LineageTier.NATIVE) {
                return new Selection(tier.ordinal(), Math.max(1, data.tierLevelOf(rootId)));
            }
        }
        for (Map.Entry<Enchantment, Integer> entry : EnchantmentHelper.getEnchantments(item).entrySet()) {
            if (entry.getValue() <= 0) {
                continue;
            }
            ResourceLocation id = BuiltInRegistries.ENCHANTMENT.getKey(entry.getKey());
            if (rootId.equals(id)) {
                return new Selection(LineageTier.NATIVE.ordinal(), entry.getValue());
            }
        }
        return null;
    }

    private int currentOrdinalOf(ResourceLocation rootId) {
        Selection current = this.currentSelectionOf(rootId);
        return current == null ? LineageTier.NATIVE.ordinal() : current.tierOrdinal();
    }

    @Nullable
    private static LineageTier tierOfStageId(ResourceLocation stageId) {
        var byId = StageLookup.byId(stageId);
        if (byId.isPresent()) {
            return byId.get().tier();
        }
        LineageTier[] values = LineageTier.values();
        int ordinal = UERoots.tierOfStage(stageId);
        return ordinal >= 0 && ordinal < values.length ? values[ordinal] : null;
    }

    private record KeyState(int signed, int targeted, int generic) {
        int stock() {
            return this.targeted + this.generic;
        }
    }

    private KeyState keyStateOf(ResourceLocation rootId, LineageTier tier) {
        int need = KeyBooks.required(currentOrdinalOf(rootId), tier.ordinal());
        int targeted = pooledTargetedBooks(rootId, tier);
        int generic = pooledGenericBooks(tier);
        if (need <= 0) {
            return new KeyState(0, targeted, generic);
        }
        return new KeyState(KeyBooks.hasEnough(targeted, generic, need) ? need : -need, targeted, generic);
    }

    private int keyBookStateOf(ResourceLocation rootId, LineageTier tier) {
        return keyStateOf(rootId, tier).signed();
    }

    private int levelCostOf(ResourceLocation rootId, LineageTier tier, int level) {
        Selection current = currentSelectionOf(rootId);
        int existing = current != null && current.tierOrdinal() == tier.ordinal() ? current.level() : 0;
        return EnergyMath.netCostToReach(level, existing);
    }

    private Map<ResourceLocation, Selection> baselineSelections() {
        Map<ResourceLocation, Selection> out = new LinkedHashMap<>();
        ItemStack item = this.itemSlot.getItem(0);
        if (item.isEmpty()) {
            return out;
        }
        AscensionData data = UEComponents.ascensionOf(item);
        for (Map.Entry<ResourceLocation, AscensionData.Record> entry : data.lineages().entrySet()) {
            LineageTier tier = tierOfStageId(entry.getValue().stage());
            if (tier == null || tier == LineageTier.NATIVE) {
                continue;
            }
            if (maxLevelOf(entry.getKey(), tier) <= 0) {
                continue;
            }
            out.put(entry.getKey(), new Selection(tier.ordinal(), Math.max(1, entry.getValue().tierLevel())));
        }
        for (Map.Entry<Enchantment, Integer> entry : EnchantmentHelper.getEnchantments(item).entrySet()) {
            if (entry.getValue() <= 0) {
                continue;
            }
            ResourceLocation rootId = BuiltInRegistries.ENCHANTMENT.getKey(entry.getKey());
            if (rootId == null || data.stages().containsKey(rootId)) {
                continue;
            }
            if (maxLevelOf(rootId, LineageTier.NATIVE) <= 0) {
                continue;
            }
            out.put(rootId, new Selection(LineageTier.NATIVE.ordinal(), Math.max(1, entry.getValue())));
        }
        return out;
    }

    private void rebuildSelections() {
        this.selections.clear();
        this.lockedRoots.clear();
        this.itemUnlocks.clear();
        Map<ResourceLocation, Selection> baseline = baselineSelections();
        this.selections.putAll(baseline);
        this.lockedRoots.addAll(baseline.keySet());
        for (Map.Entry<ResourceLocation, Selection> entry : baseline.entrySet()) {
            int allowed = 0;
            for (LineageTier tier : LineageTier.values()) {
                if (tier.ordinal() <= entry.getValue().tierOrdinal()) {
                    allowed |= unlockBit(tier);
                }
            }
            this.itemUnlocks.put(entry.getKey(), allowed);
        }
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id == BTN_APPLY) {
            this.apply();
            return true;
        }
        if (id == BTN_CLEAR) {
            this.selections.clear();
            Map<ResourceLocation, Selection> baseline = baselineSelections();
            for (ResourceLocation locked : this.lockedRoots) {
                Selection base = baseline.get(locked);
                if (base != null) {
                    this.selections.put(locked, base);
                }
            }
            this.status = STATUS_NONE;
            this.refreshData();
            return true;
        }
        if (id == BTN_SCROLL_UP || id == BTN_SCROLL_DOWN) {
            this.scroll = Math.max(0, id == BTN_SCROLL_UP ? this.scroll - 1 : this.scroll + 1);
            this.clampScroll();
            this.refreshData();
            return true;
        }
        if (id >= BTN_TIER_SET && id < BTN_TIER_SET + 400) {
            int packed = id - BTN_TIER_SET;
            this.selectTier(packed % 100, packed / 100);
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
            this.cycleLevel(id - BTN_LEVEL_UP, true);
            return true;
        }
        if (id >= BTN_LEVEL_DOWN && id < BTN_LEVEL_DOWN + ROWS) {
            this.cycleLevel(id - BTN_LEVEL_DOWN, false);
            return true;
        }
        return false;
    }

    private void selectTier(int rowIndex, int tierOrdinal) {
        ResourceLocation rootId = rootIdAt(rowIndex);
        LineageTier[] tiers = LineageTier.values();
        if (rootId == null || tierOrdinal < 0 || tierOrdinal >= tiers.length) {
            return;
        }
        LineageTier tier = tiers[tierOrdinal];
        int max = maxLevelOf(rootId, tier);
        if (max <= 0) {
            this.status = STATUS_TIER_MISSING;
            this.refreshData();
            return;
        }
        if (!isUnlocked(rootId, tier)) {
            this.status = STATUS_TIER_LOCKED;
            this.refreshData();
            return;
        }
        Selection current = this.selections.get(rootId);
        if (current != null && current.tierOrdinal() == tierOrdinal) {
            if (this.lockedRoots.contains(rootId)) {
                return;
            }
            this.selections.remove(rootId);
            this.status = STATUS_NONE;
            this.refreshData();
            return;
        }
        int level = current == null ? 1 : Math.max(1, Math.min(current.level(), max));
        this.selections.put(rootId, new Selection(tierOrdinal, level));
        this.status = STATUS_NONE;
        this.refreshData();
    }

    private void cycleTier(int rowIndex, boolean up) {
        ResourceLocation rootId = rootIdAt(rowIndex);
        if (rootId == null) {
            return;
        }
        List<LineageTier> available = new ArrayList<>();
        for (LineageTier tier : LineageTier.values()) {
            if (maxLevelOf(rootId, tier) > 0 && isUnlocked(rootId, tier)) {
                available.add(tier);
            }
        }
        if (available.isEmpty()) {
            return;
        }
        Selection current = this.selections.get(rootId);
        int index = current == null ? -1 : available.indexOf(LineageTier.values()[current.tierOrdinal()]);
        int next = index < 0 ? (up ? 0 : available.size() - 1)
                : Math.floorMod(index + (up ? 1 : -1), available.size());
        LineageTier tier = available.get(next);
        int level = current == null ? 1 : current.level();
        level = Math.max(1, Math.min(level, maxLevelOf(rootId, tier)));
        this.selections.put(rootId, new Selection(tier.ordinal(), level));
        this.status = STATUS_NONE;
        this.refreshData();
    }

    private void cycleLevel(int rowIndex, boolean up) {
        ResourceLocation rootId = rootIdAt(rowIndex);
        if (rootId == null) {
            return;
        }
        Selection current = this.selections.get(rootId);
        if (current == null) {
            this.cycleTier(rowIndex, true);
            return;
        }
        LineageTier tier = LineageTier.values()[current.tierOrdinal()];
        int max = Math.max(1, maxLevelOf(rootId, tier));
        int next = Math.max(1, Math.min(max, current.level() + (up ? 1 : -1)));
        this.selections.put(rootId, new Selection(current.tierOrdinal(), next));
        this.status = STATUS_NONE;
        this.refreshData();
    }

    private void apply() {
        if (this.clientSide) {
            return;
        }
        ItemStack item = this.itemSlot.getItem(0);
        if (item.isEmpty()) {
            this.status = STATUS_NO_ITEM;
            this.refreshData();
            return;
        }
        if (this.selections.isEmpty()) {
            this.status = STATUS_NO_SELECTION;
            this.refreshData();
            return;
        }
        record Pending(ResourceLocation rootId, Enchantment root, LineageTier tier,
                       int level, int keyBooks, int levelCost, int stageMax, boolean changed) {}
        List<Pending> pending = new ArrayList<>();
        for (Map.Entry<ResourceLocation, Selection> entry : this.selections.entrySet()) {
            ResourceLocation rootId = entry.getKey();
            LineageTier tier = LineageTier.values()[entry.getValue().tierOrdinal()];
            if (!isUnlocked(rootId, tier)) {
                this.status = STATUS_LOCKED;
                this.refreshData();
                return;
            }
            int stageMax = maxLevelOf(rootId, tier);
            if (stageMax <= 0) {
                this.status = STATUS_LOCKED;
                this.refreshData();
                return;
            }
            Enchantment root = holderOf(rootId);
            if (root == null) {
                continue;
            }
            Selection now = currentSelectionOf(rootId);
            int existingLevel = now != null && now.tierOrdinal() == tier.ordinal() ? now.level() : 0;
            int ceiling = Math.max(stageMax, existingLevel);
            int level = Math.max(1, Math.min(entry.getValue().level(), ceiling));
            boolean changed = now == null || now.tierOrdinal() != tier.ordinal() || now.level() != level;
            pending.add(new Pending(rootId, root, tier, level, keyBookStateOf(rootId, tier),
                    levelCostOf(rootId, tier, level), stageMax, changed));
        }
        if (pending.isEmpty()) {
            this.status = STATUS_NO_SELECTION;
            this.refreshData();
            return;
        }
        List<Pending> todo = new ArrayList<>();
        for (Pending p : pending) {
            if (p.changed()) {
                todo.add(p);
            }
        }
        if (todo.isEmpty()) {
            this.status = STATUS_OK;
            this.refreshData();
            return;
        }
        boolean anyLibrary = !this.libraries().isEmpty();
        for (Pending p : todo) {
            if (p.keyBooks() < 0) {
                this.status = STATUS_NO_KEY_BOOK;
                this.refreshData();
                return;
            }
            if (p.keyBooks() == 0 && p.levelCost() <= 0) {
                continue;
            }
            if (!anyLibrary) {
                this.status = STATUS_NO_LIBRARY;
                this.refreshData();
                return;
            }
            if (p.keyBooks() > 0 && !KeyBooks.hasEnough(pooledTargetedBooks(p.rootId(), p.tier()),
                    pooledGenericBooks(p.tier()), p.keyBooks())) {
                this.status = STATUS_NO_KEY_BOOK;
                this.refreshData();
                return;
            }
            if (p.levelCost() > 0 && pooledLevelEnergy(p.tier()) < p.levelCost()) {
                this.status = STATUS_NOT_ENOUGH;
                this.refreshData();
                return;
            }
        }
        for (Pending p : todo) {
            AscensionData before = UEComponents.ascensionOf(item);
            int oldTier = before.stageOf(p.rootId()).map(UERoots::tierOfStage).orElse(0);
            int oldCurve = before.tierLevelOf(p.rootId());
            if (!UEEvents.fireTierUpgrade(item, p.rootId(), UELookups.holder(p.root()), oldTier, p.tier().ordinal(),
                    oldCurve, p.level(), UltraEnchantTierUpgradeEvent.Source.ASCENSION_TABLE)) {
                this.status = STATUS_CANCELLED;
                this.refreshData();
                return;
            }
        }
        for (Pending p : todo) {
            if (p.keyBooks() > 0) {
                consumeKeyBooks(p.rootId(), p.tier(), p.keyBooks());
            }
            if (p.levelCost() > 0) {
                deductLevelEnergy(p.tier(), p.levelCost());
            } else if (p.levelCost() < 0) {
                refundLevelEnergy(p.tier(), -p.levelCost());
            }
        }
        for (Pending p : todo) {
            if (p.tier() == LineageTier.NATIVE) {
                Map<Enchantment, Integer> table = new LinkedHashMap<>(EnchantmentHelper.getEnchantments(item));
                table.put(p.root(), Math.max(1, Math.min(p.level(), Math.min(p.root().getMaxLevel(), 255))));
                UEComponents.setRawEnchantments(item, table);
                continue;
            }
            ResourceLocation stageId = StageLookup.stageIdOf(p.rootId(), p.tier()).orElse(null);
            if (stageId == null) {
                continue;
            }
            AscensionLogic.writeAscension(item, p.root(), p.rootId(), stageId, p.stageMax(), p.level());
            UEEvents.fireLockChange(item, p.rootId(), UELookups.holder(p.root()), true,
                    UltraEnchantLockChangeEvent.Cause.API);
        }
        this.itemSlot.setChanged();
        this.status = STATUS_OK;
        this.refreshData();
    }

    public void refreshData() {
        if (this.clientSide) {
            return;
        }
        List<Enchantment> list = this.candidates();
        this.clampScrollTo(list.size());
        this.data.set(DATA_TOTAL, list.size());
        this.data.set(DATA_SCROLL, this.scroll);
        this.data.set(DATA_STATUS, this.status);
        for (int i = 0; i < ROWS; i++) {
            int index = this.scroll + i;
            int base = DATA_HEADER + i * DATA_STRIDE;
            if (index >= list.size()) {
                for (int f = 0; f < DATA_STRIDE; f++) {
                    this.data.set(base + f, 0);
                }
                this.data.set(base + F_ENCH, -1);
                this.data.set(base + F_TIER, -1);
                continue;
            }
            Enchantment root = list.get(index);
            ResourceLocation rootId = BuiltInRegistries.ENCHANTMENT.getKey(root);
            if (rootId == null) {
                this.data.set(base + F_ENCH, -1);
                this.data.set(base + F_TIER, -1);
                continue;
            }
            this.data.set(base + F_ENCH, this.enchantmentId(rootId));
            this.data.set(base + F_UNLOCK, this.unlockMask(rootId));
            for (LineageTier tier : LineageTier.values()) {
                this.data.set(base + F_MAX_BASE + tier.ordinal(), maxLevelOf(rootId, tier));
            }
            Selection selection = this.selections.get(rootId);
            if (selection == null) {
                this.data.set(base + F_TIER, -1);
                this.data.set(base + F_LEVEL, 0);
                this.data.set(base + F_KEY_BOOK, 0);
                this.data.set(base + F_AFFORDABLE, 0);
                this.data.set(base + F_LEVEL_COST, 0);
                this.data.set(base + F_KEY_TARGETED, 0);
                this.data.set(base + F_KEY_GENERIC, 0);
                this.data.set(base + F_LEVEL_STOCK, 0);
            } else {
                LineageTier tier = LineageTier.values()[selection.tierOrdinal()];
                KeyState keys = keyStateOf(rootId, tier);
                int keyBooks = keys.signed();
                int levelCost = levelCostOf(rootId, tier, selection.level());
                this.data.set(base + F_TIER, selection.tierOrdinal());
                this.data.set(base + F_LEVEL, selection.level());
                this.data.set(base + F_KEY_BOOK, keyBooks);
                this.data.set(base + F_LEVEL_COST, levelCost);
                this.data.set(base + F_KEY_TARGETED, keys.targeted());
                this.data.set(base + F_KEY_GENERIC, keys.generic());
                this.data.set(base + F_LEVEL_STOCK, pooledLevelEnergy(tier));
                boolean afford = keyBooks >= 0;
                afford &= levelCost <= 0 || pooledLevelEnergy(tier) >= levelCost;
                this.data.set(base + F_AFFORDABLE, afford ? 1 : 0);
            }
        }
    }

    private int enchantmentId(ResourceLocation rootId) {
        Enchantment value = BuiltInRegistries.ENCHANTMENT.get(rootId);
        return value == null ? -1 : BuiltInRegistries.ENCHANTMENT.getId(value);
    }

    public static int unlockBit(LineageTier tier) {
        return tier == LineageTier.NATIVE ? CodexData.NATIVE_BIT : 1 << (tier.ordinal() - 1);
    }

    private int unlockMask(ResourceLocation rootId) {
        CodexData codex = UEPlayerData.codex(this.player);
        int mask = this.itemUnlocks.getOrDefault(rootId, 0);
        for (LineageTier tier : LineageTier.values()) {
            if (codex.isUnlocked(rootId, tier)) {
                mask |= unlockBit(tier);
            }
        }
        return mask;
    }

    public record Row(Enchantment root, ResourceLocation rootId, int unlockMask,
                      int[] maxLevels, int tierOrdinal, int level,
                      int keyBook, boolean affordable, int levelCost,
                      int keyTargeted, int keyGeneric, int levelStock) {
        public int bookStock() {
            return this.keyTargeted + this.keyGeneric;
        }
    }

    @Nullable
    public Row rowAt(int rowIndex) {
        if (rowIndex < 0 || rowIndex >= ROWS) {
            return null;
        }
        int base = DATA_HEADER + rowIndex * DATA_STRIDE;
        int enchantmentId = this.data.get(base + F_ENCH);
        if (enchantmentId < 0) {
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
        int[] maxLevels = new int[LineageTier.values().length];
        for (int i = 0; i < maxLevels.length; i++) {
            maxLevels[i] = this.data.get(base + F_MAX_BASE + i);
        }
        return new Row(root, rootId, this.data.get(base + F_UNLOCK), maxLevels,
                this.data.get(base + F_TIER), this.data.get(base + F_LEVEL),
                this.data.get(base + F_KEY_BOOK), this.data.get(base + F_AFFORDABLE) != 0,
                this.data.get(base + F_LEVEL_COST),
                this.data.get(base + F_KEY_TARGETED), this.data.get(base + F_KEY_GENERIC),
                this.data.get(base + F_LEVEL_STOCK));
    }

    private ResourceLocation rootIdAt(int rowIndex) {
        Row row = this.rowAt(rowIndex);
        return row == null ? null : row.rootId();
    }

    public int totalEntries() {
        return this.data.get(DATA_TOTAL);
    }

    public int scrollOffset() {
        return this.data.get(DATA_SCROLL);
    }

    public int status() {
        return this.data.get(DATA_STATUS);
    }

    public boolean canScrollUp() {
        return this.scrollOffset() > 0;
    }

    public boolean canScrollDown() {
        return this.scrollOffset() + ROWS < this.totalEntries();
    }

    private void clampScroll() {
        this.clampScrollTo(this.data.get(DATA_TOTAL));
    }

    private void clampScrollTo(int total) {
        this.scroll = Math.max(0, Math.min(this.scroll, Math.max(0, total - ROWS)));
    }

    @Override
    public void slotsChanged(Container container) {
        super.slotsChanged(container);
        if (!this.clientSide) {
            this.rebuildSelections();
            this.status = STATUS_NONE;
            this.refreshData();
        }
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(this.access, player, UEBlocks.ASCENSION_TABLE.get());
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = this.slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        if (index == ITEM_SLOT) {
            if (!this.moveItemStackTo(stack, PLAYER_INV_START, this.slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else if (!this.moveItemStackTo(stack, ITEM_SLOT, ITEM_SLOT + 1, false)) {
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
        this.access.execute((level, pos) -> clearContainer(player, this.itemSlot));
    }

    private static final class TableData implements ContainerData {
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
