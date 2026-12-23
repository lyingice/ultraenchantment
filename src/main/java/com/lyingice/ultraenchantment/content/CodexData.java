package com.lyingice.ultraenchantment.content;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;

/** 图鉴：玩家已见过的 (谱系, 阶级) 位掩码。 */
public record CodexData(Map<ResourceLocation, Integer> unlocked) {
    public static final CodexData EMPTY = new CodexData(Map.of());
    public static final int NATIVE_BIT = 1 << 3;

    public CodexData {
        unlocked = Map.copyOf(unlocked);
    }

    public boolean isUnlocked(ResourceLocation root, AscensionTier tier) {
        Integer mask = this.unlocked.get(root);
        return mask != null && (mask & (1 << tier.ordinal())) != 0;
    }

    public boolean isUnlocked(ResourceLocation root, LineageTier tier) {
        if (tier == LineageTier.NATIVE) {
            Integer mask = this.unlocked.get(root);
            return mask != null && (mask & NATIVE_BIT) != 0;
        }
        return AscensionTier.of(tier).map(ascent -> this.isUnlocked(root, ascent)).orElse(false);
    }

    public CodexData withNative(ResourceLocation root) {
        int before = this.unlocked.getOrDefault(root, 0);
        int after = before | NATIVE_BIT;
        if (after == before) {
            return this;
        }
        Map<ResourceLocation, Integer> next = new HashMap<>(this.unlocked);
        next.put(root, after);
        return new CodexData(next);
    }

    public CodexData with(ResourceLocation root, AscensionTier tier) {
        int before = this.unlocked.getOrDefault(root, 0);
        int after = before | maskUpTo(tier);
        if (after == before) {
            return this;
        }
        Map<ResourceLocation, Integer> next = new HashMap<>(this.unlocked);
        next.put(root, after);
        return new CodexData(next);
    }

    public static int maskUpTo(AscensionTier tier) {
        int mask = NATIVE_BIT;
        for (AscensionTier t : AscensionTier.values()) {
            if (t.ordinal() <= tier.ordinal()) {
                mask |= 1 << t.ordinal();
            }
        }
        return mask;
    }

    public List<UnlockedTier> unlockedTiers() {
        List<UnlockedTier> out = new ArrayList<>();
        for (Map.Entry<ResourceLocation, Integer> entry : this.unlocked.entrySet()) {
            for (AscensionTier tier : AscensionTier.values()) {
                if ((entry.getValue() & (1 << tier.ordinal())) != 0) {
                    out.add(new UnlockedTier(entry.getKey(), tier));
                }
            }
        }
        out.sort(Comparator.comparing((UnlockedTier u) -> u.root().toString())
                .thenComparingInt(u -> u.tier().ordinal()));
        return out;
    }

    public record UnlockedTier(ResourceLocation root, AscensionTier tier) {}

    public int lineageCount() {
        return this.unlocked.size();
    }

    public boolean isEmpty() {
        return this.unlocked.isEmpty();
    }

    public CompoundTag toTag() {
        CompoundTag tag = new CompoundTag();
        this.unlocked.forEach((root, mask) -> {
            if (mask != null && mask != 0) {
                tag.putInt(root.toString(), mask);
            }
        });
        return tag;
    }

    public static CodexData fromTag(CompoundTag tag) {
        if (tag == null || tag.isEmpty()) {
            return EMPTY;
        }
        Map<ResourceLocation, Integer> map = new HashMap<>();
        for (String key : tag.getAllKeys()) {
            ResourceLocation id = ResourceLocation.tryParse(key);
            if (id != null) {
                map.put(id, tag.getInt(key));
            }
        }
        return map.isEmpty() ? EMPTY : new CodexData(map);
    }
}
