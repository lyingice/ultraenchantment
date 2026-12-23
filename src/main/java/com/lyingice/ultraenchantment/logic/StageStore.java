package com.lyingice.ultraenchantment.logic;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.lyingice.ultraenchantment.Ultraenchantment;
import com.lyingice.ultraenchantment.content.StageDefinition;
import com.lyingice.ultraenchantment.event.ReloadEvents;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraftforge.event.AddReloadListenerEvent;

/**
 * 阶段条目仓库（1.20.1 用服务端数据包重载监听器 + 网络同步代替 1.21 的数据包注册表）。
 *
 * <p>目录规则保持与原版一致：
 * {@code data/<namespace>/ultraenchantment/enchantment/<tier>/<root>.json}。
 */
public final class StageStore extends SimpleJsonResourceReloadListener {
    private StageStore() {
        super(new Gson(), "ultraenchantment/enchantment");
    }

    public static final StageStore INSTANCE = new StageStore();

    private static volatile Map<ResourceLocation, StageDefinition> BY_ID = Map.of();
    private static volatile List<StageDefinition> ALL = List.of();
    private static volatile Map<ResourceLocation, String> RAW = Map.of();

    /** 注册到服务端重载事件（game bus）。 */
    public static void onAddReloadListener(AddReloadListenerEvent event) {
        event.addListener(INSTANCE);
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> object, ResourceManager resourceManager,
                         ProfilerFiller profiler) {
        replace(object);
    }

    public static void replace(Map<ResourceLocation, JsonElement> data) {
        Map<ResourceLocation, StageDefinition> parsed = new LinkedHashMap<>();
        Map<ResourceLocation, String> raw = new LinkedHashMap<>();
        for (Map.Entry<ResourceLocation, JsonElement> entry : data.entrySet()) {
            if (!entry.getValue().isJsonObject()) {
                continue;
            }
            try {
                JsonObject obj = entry.getValue().getAsJsonObject();
                parsed.put(entry.getKey(), StageDefinition.parse(entry.getKey(), obj));
                raw.put(entry.getKey(), obj.toString());
            } catch (RuntimeException e) {
                Ultraenchantment.LOGGER.error("[stage] 解析阶段条目失败 {}：{}", entry.getKey(), e.toString());
            }
        }
        BY_ID = Map.copyOf(parsed);
        ALL = List.copyOf(parsed.values());
        RAW = Map.copyOf(raw);
        ReloadEvents.refresh();
        Ultraenchantment.LOGGER.info("[stage] 已加载 {} 个阶段条目", ALL.size());
    }

    /** 客户端收到服务端同步的阶段数据。 */
    public static void replaceRaw(Map<ResourceLocation, String> rawMap) {
        Map<ResourceLocation, JsonElement> parsed = new LinkedHashMap<>();
        for (Map.Entry<ResourceLocation, String> entry : rawMap.entrySet()) {
            try {
                parsed.put(entry.getKey(), JsonParser.parseString(entry.getValue()));
            } catch (RuntimeException e) {
                Ultraenchantment.LOGGER.warn("[stage] 客户端同步数据解析失败 {}：{}", entry.getKey(), e.toString());
            }
        }
        replace(parsed);
    }

    public static Map<ResourceLocation, StageDefinition> all() {
        return BY_ID;
    }

    public static List<StageDefinition> list() {
        return ALL;
    }

    public static Map<ResourceLocation, String> rawJson() {
        return RAW;
    }

    public static StageDefinition byId(ResourceLocation id) {
        return BY_ID.get(id);
    }

    public static List<StageDefinition> forRoot(ResourceLocation root) {
        return ALL.stream().filter(s -> s.root().equals(root)).toList();
    }
}
