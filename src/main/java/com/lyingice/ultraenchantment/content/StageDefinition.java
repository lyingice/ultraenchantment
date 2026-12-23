package com.lyingice.ultraenchantment.content;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;

/**
 * 一个「阶段条目」：谱系链上某一条附魔的某一阶。
 */
public record StageDefinition(
        ResourceLocation root,
        LineageTier tier,
        Optional<ResourceLocation> next,
        int requiredLevel,
        Definition definition,
        StageEffects.Data effects,
        Optional<Integer> levelLock,
        List<UEEffect> ueEffects) {

    public StageDefinition {
        ueEffects = List.copyOf(ueEffects);
    }

    public StageDefinition(ResourceLocation root, LineageTier tier, Optional<ResourceLocation> next,
                           int requiredLevel, Definition definition, StageEffects.Data effects,
                           Optional<Integer> levelLock) {
        this(root, tier, next, requiredLevel, definition, effects, levelLock, List.of());
    }

    public boolean isTerminal() {
        return this.next.isEmpty();
    }

    public record Definition(
            int weight,
            int maxLevel,
            int anvilCost,
            List<ResourceLocation> supportedItems,
            List<ResourceLocation> supportedItemTags,
            List<String> slots) {

        public Definition {
            supportedItems = List.copyOf(supportedItems);
            supportedItemTags = List.copyOf(supportedItemTags);
            slots = List.copyOf(slots);
        }

        public static Definition parse(JsonObject obj) {
            int weight = obj.has("weight") ? obj.get("weight").getAsInt() : 1;
            int maxLevel = obj.has("max_level") ? obj.get("max_level").getAsInt() : 1;
            int anvilCost = obj.has("anvil_cost") ? obj.get("anvil_cost").getAsInt() : 1;
            List<ResourceLocation> items = new ArrayList<>();
            List<ResourceLocation> tags = new ArrayList<>();
            if (obj.has("supported_items")) {
                JsonElement si = obj.get("supported_items");
                if (si.isJsonPrimitive()) {
                    parseItemRef(si.getAsString(), items, tags);
                } else if (si.isJsonArray()) {
                    for (JsonElement e : si.getAsJsonArray()) {
                        if (e.isJsonPrimitive()) {
                            parseItemRef(e.getAsString(), items, tags);
                        }
                    }
                }
            }
            List<String> slots = new ArrayList<>();
            if (obj.has("slots") && obj.get("slots").isJsonArray()) {
                JsonArray arr = obj.getAsJsonArray("slots");
                for (JsonElement e : arr) {
                    if (e.isJsonPrimitive()) {
                        slots.add(e.getAsString());
                    }
                }
            }
            return new Definition(weight, maxLevel, anvilCost, items, tags, slots);
        }

        private static void parseItemRef(String raw, List<ResourceLocation> items, List<ResourceLocation> tags) {
            if (raw == null || raw.isEmpty()) {
                return;
            }
            if (raw.startsWith("#")) {
                ResourceLocation id = ResourceLocation.tryParse(raw.substring(1));
                if (id != null) {
                    tags.add(id);
                }
            } else {
                ResourceLocation id = ResourceLocation.tryParse(raw);
                if (id != null) {
                    items.add(id);
                }
            }
        }
    }

    public static StageDefinition parse(ResourceLocation id, JsonObject obj) {
        ResourceLocation root = ResourceLocation.tryParse(obj.get("root").getAsString());
        LineageTier tier = LineageTier.byId(obj.get("tier").getAsString());
        if (root == null || tier == null) {
            throw new IllegalArgumentException("invalid stage " + id + ": root/tier");
        }
        Optional<ResourceLocation> next = Optional.empty();
        if (obj.has("next") && obj.get("next").isJsonPrimitive()) {
            ResourceLocation n = ResourceLocation.tryParse(obj.get("next").getAsString());
            if (n != null) {
                next = Optional.of(n);
            }
        }
        int required = obj.has("required_level") ? obj.get("required_level").getAsInt() : 1;
        Definition def = Definition.parse(obj.getAsJsonObject("definition"));
        StageEffects.Data effects = StageEffects.parse(obj.has("effects") && obj.get("effects").isJsonObject()
                ? obj.getAsJsonObject("effects") : null);
        Optional<Integer> lock = obj.has("level_lock")
                ? Optional.of(obj.get("level_lock").getAsInt()) : Optional.empty();
        List<UEEffect> ue = new ArrayList<>();
        if (obj.has("ue_effects") && obj.get("ue_effects").isJsonArray()) {
            for (JsonElement e : obj.getAsJsonArray("ue_effects")) {
                if (!e.isJsonObject()) {
                    continue;
                }
                UEEffect effect = UEEffect.parse(e.getAsJsonObject());
                if (effect != null) {
                    ue.add(effect);
                }
            }
        }
        return new StageDefinition(root, tier, next, Math.max(1, required), def, effects, lock, ue);
    }
}
