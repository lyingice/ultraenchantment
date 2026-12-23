package com.lyingice.ultraenchantment.logic;

import com.lyingice.ultraenchantment.Ultraenchantment;
import com.lyingice.ultraenchantment.api.UltraEnchantImc;
import com.mojang.logging.LogUtils;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.fml.InterModComms;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import org.slf4j.Logger;

/** 运行期的「受支持附魔调参表」（IMC）。 */
public final class UEEnchantRegistry {
    private static final Logger LOGGER = LogUtils.getLogger();

    public record Tuning(OptionalInt maxTier, Map<String, String> attributes,
                         OptionalInt upgradeCostBase, OptionalInt upgradeCostPerTier) {
        public Tuning {
            attributes = Map.copyOf(attributes);
        }
    }

    private static final Map<ResourceLocation, Tuning> TUNINGS = new ConcurrentHashMap<>();

    private UEEnchantRegistry() {}

    public static void onCommonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(UEEnchantRegistry::collectImc);
    }

    static void collectImc() {
        int applied = 0;
        for (String channel : new String[]{UltraEnchantImc.CHANNEL_REGISTER,
                UltraEnchantImc.CHANNEL_ATTRIBUTES, UltraEnchantImc.CHANNEL_UPGRADE_COST}) {
            for (InterModComms.IMCMessage message
                    : InterModComms.getMessages(Ultraenchantment.MODID, channel::equals).toList()) {
                Object payload = message.messageSupplier().get();
                if (!(payload instanceof String text)) {
                    LOGGER.warn("[IMC] {} 的载荷必须是 String，来自 {}，已忽略（实际 {}）",
                            channel, message.senderModId(), payload == null ? "null" : payload.getClass().getName());
                    continue;
                }
                if (applyPayload(channel, text) != null) {
                    applied++;
                }
            }
        }
        if (applied > 0) {
            LOGGER.info("[IMC] 已应用 {} 条来自其它模组的进阶调参（共 {} 条附魔）", applied, TUNINGS.size());
        }
    }

    public static ResourceLocation applyPayload(String channel, String payload) {
        if (payload == null || payload.isBlank()) {
            LOGGER.warn("[IMC] {} 收到空载荷，已忽略", channel);
            return null;
        }
        String[] parts = payload.split(";");
        ResourceLocation root = ResourceLocation.tryParse(parts[0].trim());
        if (root == null) {
            LOGGER.warn("[IMC] {} 载荷首段不是合法附魔 id：{}", channel, payload);
            return null;
        }
        Map<String, String> kv = new LinkedHashMap<>();
        for (int i = 1; i < parts.length; i++) {
            String segment = parts[i].trim();
            if (segment.isEmpty()) {
                continue;
            }
            int eq = segment.indexOf('=');
            if (eq <= 0) {
                LOGGER.warn("[IMC] {} 的 {} 不是 key=value，已忽略", root, segment);
                continue;
            }
            kv.put(segment.substring(0, eq).trim(), segment.substring(eq + 1).trim());
        }
        Tuning old = TUNINGS.get(root);
        OptionalInt maxTier = old == null ? OptionalInt.empty() : old.maxTier();
        Map<String, String> attributes = new LinkedHashMap<>(old == null ? Map.of() : old.attributes());
        OptionalInt base = old == null ? OptionalInt.empty() : old.upgradeCostBase();
        OptionalInt perTier = old == null ? OptionalInt.empty() : old.upgradeCostPerTier();

        if (UltraEnchantImc.CHANNEL_REGISTER.equals(channel)) {
            Integer value = parseInt(root, UltraEnchantImc.KEY_MAX_TIER, kv.get(UltraEnchantImc.KEY_MAX_TIER), 1, 3);
            if (value != null) {
                maxTier = OptionalInt.of(value);
            }
        } else if (UltraEnchantImc.CHANNEL_ATTRIBUTES.equals(channel)) {
            attributes.putAll(kv);
        } else if (UltraEnchantImc.CHANNEL_UPGRADE_COST.equals(channel)) {
            Integer b = parseInt(root, UltraEnchantImc.KEY_BASE, kv.get(UltraEnchantImc.KEY_BASE), 0, 64);
            Integer p = parseInt(root, UltraEnchantImc.KEY_PER_TIER, kv.get(UltraEnchantImc.KEY_PER_TIER), 0, 64);
            if (b != null) {
                base = OptionalInt.of(b);
            }
            if (p != null) {
                perTier = OptionalInt.of(p);
            }
        } else {
            LOGGER.warn("[IMC] 未知通道 {}，已忽略", channel);
            return null;
        }
        TUNINGS.put(root, new Tuning(maxTier, attributes, base, perTier));
        LOGGER.info("[IMC] 已登记 {}（通道 {}）", root, channel);
        return root;
    }

    private static Integer parseInt(ResourceLocation root, String key, String raw, int min, int max) {
        if (raw == null) {
            return null;
        }
        try {
            int value = Integer.parseInt(raw);
            if (value < min || value > max) {
                LOGGER.warn("[IMC] {} 的 {}={} 超出 {}..{}，已忽略", root, key, raw, min, max);
                return null;
            }
            return value;
        } catch (NumberFormatException e) {
            LOGGER.warn("[IMC] {} 的 {}={} 不是整数，已忽略", root, key, raw);
            return null;
        }
    }

    public static Optional<Tuning> tuningOf(ResourceLocation root) {
        return Optional.ofNullable(TUNINGS.get(root));
    }

    public static int maxTierCap(ResourceLocation root) {
        Tuning tuning = TUNINGS.get(root);
        return tuning == null || tuning.maxTier().isEmpty() ? 0 : tuning.maxTier().getAsInt();
    }

    public static int upgradeCost(ResourceLocation root, int fallback, int targetCurveLevel) {
        Tuning tuning = TUNINGS.get(root);
        if (tuning == null || (tuning.upgradeCostBase().isEmpty() && tuning.upgradeCostPerTier().isEmpty())) {
            return fallback;
        }
        int base = tuning.upgradeCostBase().orElse(0);
        int perTier = tuning.upgradeCostPerTier().orElse(0);
        return Math.max(1, base + perTier * Math.max(0, targetCurveLevel - 1));
    }

    public static Optional<String> attribute(ResourceLocation root, String key) {
        Tuning tuning = TUNINGS.get(root);
        return tuning == null ? Optional.empty() : Optional.ofNullable(tuning.attributes().get(key));
    }

    public static boolean isImcRegistered(ResourceLocation root) {
        return TUNINGS.containsKey(root);
    }

    public static Map<ResourceLocation, Tuning> all() {
        return Map.copyOf(TUNINGS);
    }

    public static void clearAll() {
        TUNINGS.clear();
    }
}
