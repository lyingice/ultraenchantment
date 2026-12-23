package com.lyingice.ultraenchantment.content;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;

/**
 * 物品上的「阶段标识」载荷：记录哪些谱系被进阶到了哪一阶，以及进阶后曲线等级。
 */
public record AscensionData(Map<ResourceLocation, Record> lineages) {

    public static final AscensionData EMPTY = new AscensionData(Map.of());

    public record Record(ResourceLocation stage, int tierLevel) {}

    public AscensionData {
        lineages = Map.copyOf(lineages);
    }

    public Optional<ResourceLocation> stageOf(ResourceLocation rootEnchantment) {
        Record rec = this.lineages.get(rootEnchantment);
        return rec == null ? Optional.empty() : Optional.of(rec.stage());
    }

    public int tierLevelOf(ResourceLocation rootEnchantment) {
        Record rec = this.lineages.get(rootEnchantment);
        return rec == null ? 0 : rec.tierLevel();
    }

    public Map<ResourceLocation, ResourceLocation> stages() {
        Map<ResourceLocation, ResourceLocation> out = new LinkedHashMap<>();
        this.lineages.forEach((root, rec) -> out.put(root, rec.stage()));
        return out;
    }

    public boolean isEmpty() {
        return this.lineages.isEmpty();
    }

    public AscensionData with(ResourceLocation root, ResourceLocation stage) {
        return with(root, stage, 1);
    }

    public AscensionData with(ResourceLocation root, ResourceLocation stage, int tierLevel) {
        Map<ResourceLocation, Record> copy = new LinkedHashMap<>(this.lineages);
        copy.put(root, new Record(stage, Math.max(1, tierLevel)));
        return new AscensionData(copy);
    }

    public AscensionData withTierLevel(ResourceLocation root, int tierLevel) {
        Record rec = this.lineages.get(root);
        if (rec == null) {
            return this;
        }
        Map<ResourceLocation, Record> copy = new LinkedHashMap<>(this.lineages);
        copy.put(root, new Record(rec.stage(), Math.max(1, tierLevel)));
        return new AscensionData(copy);
    }

    public AscensionData without(ResourceLocation root) {
        if (!this.lineages.containsKey(root)) {
            return this;
        }
        Map<ResourceLocation, Record> copy = new LinkedHashMap<>(this.lineages);
        copy.remove(root);
        return new AscensionData(copy);
    }

    public CompoundTag toTag() {
        CompoundTag tag = new CompoundTag();
        this.lineages.forEach((root, rec) -> {
            CompoundTag entry = new CompoundTag();
            entry.putString("stage", rec.stage().toString());
            entry.putInt("tier_level", rec.tierLevel());
            tag.put(root.toString(), entry);
        });
        return tag;
    }

    public static AscensionData fromTag(CompoundTag tag) {
        if (tag == null || tag.isEmpty()) {
            return EMPTY;
        }
        Map<ResourceLocation, Record> map = new LinkedHashMap<>();
        for (String key : tag.getAllKeys()) {
            ResourceLocation root = ResourceLocation.tryParse(key);
            if (root == null) {
                continue;
            }
            ResourceLocation stage;
            int tierLevel = 1;
            if (tag.contains(key, 10)) {
                CompoundTag entry = tag.getCompound(key);
                stage = ResourceLocation.tryParse(entry.getString("stage"));
                if (entry.contains("tier_level")) {
                    tierLevel = Math.max(1, entry.getInt("tier_level"));
                }
            } else {
                // 旧格式：纯字符串 stage id
                stage = ResourceLocation.tryParse(tag.getString(key));
            }
            if (stage != null) {
                map.put(root, new Record(stage, tierLevel));
            }
        }
        return map.isEmpty() ? EMPTY : new AscensionData(map);
    }
}
