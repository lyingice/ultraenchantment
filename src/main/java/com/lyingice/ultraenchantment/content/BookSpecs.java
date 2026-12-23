package com.lyingice.ultraenchantment.content;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;

public final class BookSpecs {
    private BookSpecs() {}

    public record Ascension(LineageTier fromTier, LineageTier toTier, Optional<ResourceLocation> applicable) {
        public boolean isTargeted() {
            return this.applicable.isPresent();
        }

        public CompoundTag toTag() {
            CompoundTag tag = new CompoundTag();
            tag.putString("from_tier", this.fromTier.id());
            tag.putString("to_tier", this.toTier.id());
            this.applicable.ifPresent(id -> tag.putString("applicable", id.toString()));
            return tag;
        }

        public static Ascension fromTag(CompoundTag tag) {
            if (tag == null) {
                return null;
            }
            LineageTier from = LineageTier.byId(tag.getString("from_tier"));
            LineageTier to = LineageTier.byId(tag.getString("to_tier"));
            if (from == null || to == null) {
                return null;
            }
            Optional<ResourceLocation> applicable = Optional.empty();
            if (tag.contains("applicable", 8)) {
                ResourceLocation id = ResourceLocation.tryParse(tag.getString("applicable"));
                if (id != null) {
                    applicable = Optional.of(id);
                }
            }
            return new Ascension(from, to, applicable);
        }
    }

    public record Inscription(AscensionTier tier, List<Entry> entries) {
        public record Entry(ResourceLocation enchantment, int level) {
            public CompoundTag toTag() {
                CompoundTag tag = new CompoundTag();
                tag.putString("enchantment", this.enchantment.toString());
                tag.putInt("level", this.level);
                return tag;
            }

            public static Entry fromTag(CompoundTag tag) {
                ResourceLocation id = ResourceLocation.tryParse(tag.getString("enchantment"));
                if (id == null) {
                    return null;
                }
                return new Entry(id, Math.max(1, tag.getInt("level")));
            }
        }

        public Inscription {
            entries = List.copyOf(entries);
        }

        public boolean isEmpty() {
            return this.entries.isEmpty();
        }

        public CompoundTag toTag() {
            CompoundTag tag = new CompoundTag();
            tag.putString("tier", this.tier.id());
            ListTag list = new ListTag();
            for (Entry entry : this.entries) {
                list.add(entry.toTag());
            }
            tag.put("entries", list);
            return tag;
        }

        public static Inscription fromTag(CompoundTag tag) {
            if (tag == null) {
                return null;
            }
            AscensionTier tier = AscensionTier.byId(tag.getString("tier"));
            if (tier == null) {
                return null;
            }
            List<Entry> entries = new ArrayList<>();
            ListTag list = tag.getList("entries", 10);
            for (int i = 0; i < list.size(); i++) {
                Entry e = Entry.fromTag(list.getCompound(i));
                if (e != null) {
                    entries.add(e);
                }
            }
            return new Inscription(tier, entries);
        }
    }

    public record Upgrade(AscensionTier tier, int targetLevel) {
        public CompoundTag toTag() {
            CompoundTag tag = new CompoundTag();
            tag.putString("tier", this.tier.id());
            tag.putInt("target_level", this.targetLevel);
            return tag;
        }

        public static Upgrade fromTag(CompoundTag tag) {
            if (tag == null) {
                return null;
            }
            AscensionTier tier = AscensionTier.byId(tag.getString("tier"));
            if (tier == null) {
                return null;
            }
            return new Upgrade(tier, Math.max(1, tag.getInt("target_level")));
        }
    }
}
