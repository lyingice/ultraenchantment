package com.lyingice.ultraenchantment.api;

import com.lyingice.ultraenchantment.api.event.UltraEnchantLockChangeEvent;
import com.lyingice.ultraenchantment.api.event.UltraEnchantTierUpgradeEvent;
import com.lyingice.ultraenchantment.content.AscensionData;
import com.lyingice.ultraenchantment.content.LineageTier;
import com.lyingice.ultraenchantment.content.StageDefinition;
import com.lyingice.ultraenchantment.logic.ProtectionLogic;
import com.lyingice.ultraenchantment.logic.StageLookup;
import com.lyingice.ultraenchantment.logic.UEEnchantRegistry;
import com.lyingice.ultraenchantment.logic.UEEvents;
import com.lyingice.ultraenchantment.logic.UELookups;
import com.lyingice.ultraenchantment.logic.UERoots;
import com.lyingice.ultraenchantment.registry.UEComponents;
import com.mojang.logging.LogUtils;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraftforge.server.ServerLifecycleHooks;
import org.slf4j.Logger;

/** UltraEnchantment 对外 API。 */
public final class UltraEnchantmentApi {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int MAX_TIER = 3;

    private UltraEnchantmentApi() {}

    public static int getTierLevel(ItemStack stack, Enchantment enchant) {
        return UERoots.rootOf(enchant).map(root -> tierOf(stack, root)).orElse(0);
    }

    public static int tierOf(ItemStack stack, ResourceLocation root) {
        return UEComponents.ascensionOf(stack).stageOf(root).map(UERoots::tierOfStage).orElse(0);
    }

    public static int getCurveLevel(ItemStack stack, Enchantment enchant) {
        return UERoots.rootOf(enchant)
                .map(root -> UEComponents.ascensionOf(stack).tierLevelOf(root)).orElse(0);
    }

    public static boolean isUltraEnchant(Enchantment enchant) {
        return UERoots.rootOf(enchant).map(UltraEnchantmentApi::isUltraEnchantRoot).orElse(false);
    }

    public static boolean isUltraEnchantRoot(ResourceLocation root) {
        return maxTierOf(root) > 0;
    }

    public static int getMaxAllowedTier(Enchantment enchant) {
        return UERoots.rootOf(enchant).map(UltraEnchantmentApi::maxTierOf).orElse(0);
    }

    public static boolean isEnchantLocked(ItemStack stack, Enchantment enchant) {
        return UERoots.rootOf(enchant).map(root -> ProtectionLogic.isProtected(stack, root)).orElse(false);
    }

    public static Optional<ResourceLocation> getStageId(ItemStack stack, Enchantment enchant) {
        return UERoots.rootOf(enchant).flatMap(root -> UEComponents.ascensionOf(stack).stageOf(root));
    }

    public static Optional<String> getImcAttribute(Enchantment enchant, String key) {
        return UERoots.rootOf(enchant).flatMap(root -> UEEnchantRegistry.attribute(root, key));
    }

    public static boolean setTierLevel(ItemStack stack, Enchantment enchant, int tier) {
        ResourceLocation root = UERoots.rootOf(enchant).orElse(null);
        if (root == null) {
            LOGGER.warn("[API] setTierLevel：无法确定附魔所属谱系，已忽略");
            return false;
        }
        if (tier == 0) {
            return unlock(stack, root, UltraEnchantLockChangeEvent.Cause.API);
        }
        if (tier < 1 || tier > MAX_TIER) {
            LOGGER.warn("[API] setTierLevel {}：阶级 {} 越界（合法 1..{}），已忽略", root, tier, MAX_TIER);
            return false;
        }
        int max = maxTierOf(root);
        if (max == 0) {
            LOGGER.warn("[API] setTierLevel {}：该附魔未纳入 UE 体系，已忽略", root);
            return false;
        }
        if (tier > max) {
            LOGGER.warn("[API] setTierLevel {}：{} 超过允许的最高阶级 {}，已拒绝", root, tier, max);
            return false;
        }
        if (!requireServer("setTierLevel")) {
            return false;
        }
        ResourceLocation stageId = StageLookup.stageIdOf(root, LineageTier.values()[tier]).orElse(null);
        if (stageId == null) {
            LOGGER.warn("[API] setTierLevel {}：阶级 {} 没有对应的阶段条目，已忽略", root, tier);
            return false;
        }
        AscensionData data = UEComponents.ascensionOf(stack);
        int oldTier = data.stageOf(root).map(UERoots::tierOfStage).orElse(0);
        int oldCurve = data.tierLevelOf(root);
        if (oldTier == tier) {
            return false;
        }
        if (!UEEvents.fireTierUpgrade(stack, root, UELookups.holder(enchant), oldTier, tier, oldCurve, 1,
                UltraEnchantTierUpgradeEvent.Source.API)) {
            return false;
        }
        UEComponents.setAscension(stack, data.with(root, stageId, 1));
        if (oldTier == 0) {
            UEEvents.fireLockChange(stack, root, UELookups.holder(enchant), true,
                    UltraEnchantLockChangeEvent.Cause.API);
        }
        return true;
    }

    public static boolean setCurveLevel(ItemStack stack, Enchantment enchant, int curveLevel) {
        ResourceLocation root = UERoots.rootOf(enchant).orElse(null);
        if (root == null) {
            LOGGER.warn("[API] setCurveLevel：无法确定附魔所属谱系，已忽略");
            return false;
        }
        if (!requireServer("setCurveLevel")) {
            return false;
        }
        AscensionData data = UEComponents.ascensionOf(stack);
        ResourceLocation stageId = data.stageOf(root).orElse(null);
        if (stageId == null) {
            LOGGER.warn("[API] setCurveLevel {}：该附魔尚未进阶，请先 setTierLevel", root);
            return false;
        }
        StageDefinition stage = StageLookup.byId(stageId).orElse(null);
        if (stage == null) {
            LOGGER.warn("[API] setCurveLevel {}：阶段条目 {} 不在当前数据包里，已忽略", root, stageId);
            return false;
        }
        int cap = stage.definition().maxLevel();
        int target = Math.max(1, Math.min(curveLevel, cap));
        if (target != curveLevel) {
            LOGGER.warn("[API] setCurveLevel {}：{} 超出该阶上限 {}，已夹取为 {}", root, curveLevel, cap, target);
        }
        int oldCurve = data.tierLevelOf(root);
        if (oldCurve == target) {
            return false;
        }
        int tier = UERoots.tierOfStage(stageId);
        if (!UEEvents.fireTierUpgrade(stack, root, UELookups.holder(enchant), tier, tier, oldCurve, target,
                UltraEnchantTierUpgradeEvent.Source.API)) {
            return false;
        }
        UEComponents.setAscension(stack, data.withTierLevel(root, target));
        return true;
    }

    public static boolean unlockEnchant(ItemStack stack, Enchantment enchant) {
        return UERoots.rootOf(enchant)
                .map(root -> unlock(stack, root, UltraEnchantLockChangeEvent.Cause.API))
                .orElse(false);
    }

    private static boolean unlock(ItemStack stack, ResourceLocation root, UltraEnchantLockChangeEvent.Cause cause) {
        if (!requireServer("unlockEnchant")) {
            return false;
        }
        AscensionData data = UEComponents.ascensionOf(stack);
        if (data.stageOf(root).isEmpty()) {
            return false;
        }
        UEComponents.setAscension(stack, data.without(root));
        UEEvents.fireLockChange(stack, root, UELookups.holder(UELookups.enchantment(root)), false, cause);
        return true;
    }

    public static boolean removeUltraEnchant(ItemStack stack, Enchantment enchant) {
        ResourceLocation root = UERoots.rootOf(enchant).orElse(null);
        if (root == null) {
            LOGGER.warn("[API] removeUltraEnchant：无法确定附魔所属谱系，已忽略");
            return false;
        }
        if (!requireServer("removeUltraEnchant")) {
            return false;
        }
        AscensionData before = UEComponents.ascensionOf(stack);
        boolean hadRecord = before.stageOf(root).isPresent();
        Map<Enchantment, Integer> table = new LinkedHashMap<>(EnchantmentHelper.getEnchantments(stack));
        boolean removedEnchant = table.remove(enchant) != null;
        if (!hadRecord && !removedEnchant) {
            return false;
        }
        if (removedEnchant) {
            UEComponents.setRawEnchantments(stack, table);
        }
        if (hadRecord) {
            UEComponents.setAscension(stack, before.without(root));
            UEEvents.fireLockChange(stack, root, UELookups.holder(enchant), false,
                    UltraEnchantLockChangeEvent.Cause.REMOVE);
        }
        return true;
    }

    private static int maxTierOf(ResourceLocation root) {
        int found = 0;
        for (int tier = 1; tier <= MAX_TIER; tier++) {
            if (StageLookup.stageIdOf(root, LineageTier.values()[tier]).isPresent()) {
                found = tier;
            }
        }
        int cap = UEEnchantRegistry.maxTierCap(root);
        return cap > 0 ? Math.min(found, cap) : found;
    }

    private static boolean requireServer(String what) {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) {
            LOGGER.warn("[API] {} 只能在逻辑服务端调用（当前没有服务器），已忽略", what);
            return false;
        }
        if (!server.isSameThread()) {
            LOGGER.warn("[API] {} 必须在服务端主线程调用，已忽略", what);
            return false;
        }
        return true;
    }
}
