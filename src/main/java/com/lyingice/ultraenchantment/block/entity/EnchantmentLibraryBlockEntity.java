package com.lyingice.ultraenchantment.block.entity;

import com.lyingice.ultraenchantment.content.LineageTier;
import com.lyingice.ultraenchantment.logic.EnergyMath;
import com.lyingice.ultraenchantment.registry.UEBlockEntities;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** 附魔图书馆的存储（1.20.1 存档直接读写 CompoundTag）。 */
public class EnchantmentLibraryBlockEntity extends BlockEntity {

    public static final String TAG_LEGACY_ENERGY = "energy";
    public static final String TAG_LEVEL_ENERGY = "level_energy";
    public static final String TAG_GENERIC_BOOKS = "generic_books";
    public static final String TAG_TARGETED_BOOKS = "targeted_books";
    public static final int MAX_BOOKS = 999;

    private final int[] levelEnergy = new int[LineageTier.values().length];
    private final int[] genericBooks = new int[LineageTier.values().length];
    private final EnumMap<LineageTier, Object2IntMap<ResourceLocation>> targetedBooks =
            new EnumMap<>(LineageTier.class);

    public EnchantmentLibraryBlockEntity(BlockPos pos, BlockState state) {
        super(UEBlockEntities.ENCHANTMENT_LIBRARY.get(), pos, state);
    }

    public static boolean isBookTier(LineageTier tier) {
        return tier != LineageTier.NATIVE;
    }

    public int levelEnergy(LineageTier tier) {
        return this.levelEnergy[tier.ordinal()];
    }

    public int roomForLevel(LineageTier tier) {
        return Math.max(0, EnergyMath.MAX_ENERGY - this.levelEnergy[tier.ordinal()]);
    }

    public boolean canSpendLevel(LineageTier tier, int amount) {
        return amount <= 0 || this.levelEnergy[tier.ordinal()] >= amount;
    }

    public int addLevelEnergy(LineageTier tier, int amount) {
        if (amount <= 0) {
            return 0;
        }
        int index = tier.ordinal();
        int next = EnergyMath.cappedAdd(this.levelEnergy[index], amount);
        int added = next - this.levelEnergy[index];
        if (added > 0) {
            this.levelEnergy[index] = next;
            this.setChanged();
        }
        return added;
    }

    public boolean spendLevelEnergy(LineageTier tier, int amount) {
        if (amount <= 0) {
            return true;
        }
        int index = tier.ordinal();
        if (this.levelEnergy[index] < amount) {
            return false;
        }
        this.levelEnergy[index] -= amount;
        this.setChanged();
        return true;
    }

    public int genericBooks(LineageTier tier) {
        return isBookTier(tier) ? this.genericBooks[tier.ordinal()] : 0;
    }

    public int targetedBooks(LineageTier tier, ResourceLocation rootId) {
        if (!isBookTier(tier)) {
            return 0;
        }
        Object2IntMap<ResourceLocation> map = this.targetedBooks.get(tier);
        return map == null ? 0 : map.getInt(rootId);
    }

    public int targetedBookTotal(LineageTier tier) {
        if (!isBookTier(tier)) {
            return 0;
        }
        Object2IntMap<ResourceLocation> map = this.targetedBooks.get(tier);
        if (map == null) {
            return 0;
        }
        int sum = 0;
        for (int value : map.values()) {
            sum += value;
        }
        return sum;
    }

    public int totalBooks(LineageTier tier) {
        return this.genericBooks(tier) + this.targetedBookTotal(tier);
    }

    public List<Map.Entry<ResourceLocation, Integer>> targetedEntries(LineageTier tier) {
        List<Map.Entry<ResourceLocation, Integer>> out = new ArrayList<>();
        Object2IntMap<ResourceLocation> map = this.targetedBooks.get(tier);
        if (map != null) {
            for (Object2IntMap.Entry<ResourceLocation> entry : map.object2IntEntrySet()) {
                if (entry.getIntValue() > 0) {
                    out.add(Map.entry(entry.getKey(), entry.getIntValue()));
                }
            }
        }
        out.sort(Comparator
                .comparingInt((Map.Entry<ResourceLocation, Integer> e) -> -e.getValue())
                .thenComparing(e -> e.getKey().toString()));
        return out;
    }

    public boolean roomForGenericBook(LineageTier tier) {
        return isBookTier(tier) && this.genericBooks[tier.ordinal()] < MAX_BOOKS;
    }

    public boolean roomForTargetedBook(LineageTier tier, ResourceLocation rootId) {
        return isBookTier(tier) && this.targetedBooks(tier, rootId) < MAX_BOOKS;
    }

    public boolean addGenericBook(LineageTier tier) {
        if (!this.roomForGenericBook(tier)) {
            return false;
        }
        this.genericBooks[tier.ordinal()]++;
        this.setChanged();
        return true;
    }

    public boolean addTargetedBook(LineageTier tier, ResourceLocation rootId) {
        if (!this.roomForTargetedBook(tier, rootId)) {
            return false;
        }
        Object2IntMap<ResourceLocation> map =
                this.targetedBooks.computeIfAbsent(tier, k -> new Object2IntOpenHashMap<>());
        map.put(rootId, map.getInt(rootId) + 1);
        this.setChanged();
        return true;
    }

    public boolean spendGenericBook(LineageTier tier) {
        if (this.genericBooks(tier) <= 0) {
            return false;
        }
        this.genericBooks[tier.ordinal()]--;
        this.setChanged();
        return true;
    }

    public boolean spendTargetedBook(LineageTier tier, ResourceLocation rootId) {
        Object2IntMap<ResourceLocation> map = this.targetedBooks.get(tier);
        if (map == null || map.getInt(rootId) <= 0) {
            return false;
        }
        map.put(rootId, map.getInt(rootId) - 1);
        this.setChanged();
        return true;
    }

    public boolean isEmpty() {
        for (int value : this.levelEnergy) {
            if (value > 0) {
                return false;
            }
        }
        for (int value : this.genericBooks) {
            if (value > 0) {
                return false;
            }
        }
        for (Object2IntMap<ResourceLocation> map : this.targetedBooks.values()) {
            for (int value : map.values()) {
                if (value > 0) {
                    return false;
                }
            }
        }
        return true;
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        CompoundTag levels = new CompoundTag();
        for (LineageTier tier : LineageTier.values()) {
            if (this.levelEnergy[tier.ordinal()] > 0) {
                levels.putInt(tier.id(), this.levelEnergy[tier.ordinal()]);
            }
        }
        tag.put(TAG_LEVEL_ENERGY, levels);

        CompoundTag generic = new CompoundTag();
        CompoundTag targeted = new CompoundTag();
        for (LineageTier tier : LineageTier.values()) {
            if (!isBookTier(tier)) {
                continue;
            }
            if (this.genericBooks[tier.ordinal()] > 0) {
                generic.putInt(tier.id(), this.genericBooks[tier.ordinal()]);
            }
            Object2IntMap<ResourceLocation> map = this.targetedBooks.get(tier);
            if (map == null || map.isEmpty()) {
                continue;
            }
            CompoundTag perTier = new CompoundTag();
            for (Object2IntMap.Entry<ResourceLocation> entry : map.object2IntEntrySet()) {
                if (entry.getIntValue() > 0) {
                    perTier.putInt(entry.getKey().toString(), entry.getIntValue());
                }
            }
            if (!perTier.isEmpty()) {
                targeted.put(tier.id(), perTier);
            }
        }
        tag.put(TAG_GENERIC_BOOKS, generic);
        tag.put(TAG_TARGETED_BOOKS, targeted);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        java.util.Arrays.fill(this.levelEnergy, 0);
        java.util.Arrays.fill(this.genericBooks, 0);
        this.targetedBooks.clear();

        CompoundTag levels = tag.getCompound(TAG_LEVEL_ENERGY);
        for (String raw : levels.getAllKeys()) {
            LineageTier tier = LineageTier.byId(raw);
            if (tier != null) {
                this.levelEnergy[tier.ordinal()] = levels.getInt(raw);
            }
        }
        CompoundTag generic = tag.getCompound(TAG_GENERIC_BOOKS);
        for (String raw : generic.getAllKeys()) {
            LineageTier tier = LineageTier.byId(raw);
            if (tier != null && isBookTier(tier)) {
                this.genericBooks[tier.ordinal()] = generic.getInt(raw);
            }
        }
        CompoundTag targeted = tag.getCompound(TAG_TARGETED_BOOKS);
        for (String tierId : targeted.getAllKeys()) {
            LineageTier tier = LineageTier.byId(tierId);
            if (tier == null || !isBookTier(tier)) {
                continue;
            }
            CompoundTag perTier = targeted.getCompound(tierId);
            Object2IntMap<ResourceLocation> map =
                    this.targetedBooks.computeIfAbsent(tier, k -> new Object2IntOpenHashMap<>());
            for (String raw : perTier.getAllKeys()) {
                ResourceLocation rootId = ResourceLocation.tryParse(raw);
                if (rootId != null) {
                    map.put(rootId, perTier.getInt(raw));
                }
            }
        }
        CompoundTag legacy = tag.getCompound(TAG_LEGACY_ENERGY);
        for (String raw : legacy.getAllKeys()) {
            int bar = raw.indexOf('|');
            if (bar <= 0) {
                continue;
            }
            if (!"level".equals(raw.substring(0, bar))) {
                continue;
            }
            LineageTier tier = LineageTier.byId(raw.substring(bar + 1));
            if (tier != null) {
                this.levelEnergy[tier.ordinal()] = legacy.getInt(raw);
            }
        }
    }
}
