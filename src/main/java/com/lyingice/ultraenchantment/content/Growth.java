package com.lyingice.ultraenchantment.content;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

/**
 * 线性成长曲线：<code>base + per_level * (level - 1)</code>。
 * 这是 ue:* 扩展效果与阶段效果数值的统一形状。
 */
public record Growth(float base, float perLevel) {
    public static final Growth CONSTANT_ZERO = new Growth(0.0f, 0.0f);

    public static Growth of(float value) {
        return new Growth(value, 0.0f);
    }

    public float at(int level) {
        return this.base + this.perLevel * Math.max(0, level - 1);
    }

    public int atInt(int level) {
        return Math.round(at(level));
    }

    public float maxAt(int maxLevel) {
        return Math.max(base, at(maxLevel));
    }

    public static Growth fromJson(JsonElement element, Growth fallback) {
        if (element == null || element.isJsonNull()) {
            return fallback;
        }
        if (element.isJsonPrimitive()) {
            return of(element.getAsFloat());
        }
        JsonObject obj = element.getAsJsonObject();
        float base = obj.has("base") ? obj.get("base").getAsFloat() : 0.0f;
        float per = obj.has("per_level") ? obj.get("per_level").getAsFloat() : 0.0f;
        if (obj.has("per_level_above_first")) {
            per = obj.get("per_level_above_first").getAsFloat();
        }
        return new Growth(base, per);
    }
}
