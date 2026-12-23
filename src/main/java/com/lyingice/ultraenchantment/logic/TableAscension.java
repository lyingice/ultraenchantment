package com.lyingice.ultraenchantment.logic;

import com.lyingice.ultraenchantment.content.AscensionTier;
import com.lyingice.ultraenchantment.content.LineageTier;
import com.lyingice.ultraenchantment.content.StageDefinition;
import com.lyingice.ultraenchantment.registry.UEComponents;
import com.lyingice.ultraenchantment.registry.UEPlayerData;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

public final class TableAscension {
    private TableAscension() {}

    public record Params(int row, double power, double arcana, double quanta, boolean stable, boolean apothic) {
        public static Params vanilla(int row, double power) {
            return new Params(row, power, 0.0D, 0.0D, false, false);
        }

        public static Params apothic(int row, double eterna, double arcana, double quanta, boolean stable) {
            return new Params(row, eterna, arcana, quanta, stable, true);
        }
    }

    public static Map<Enchantment, Integer> snapshot(ItemStack stack) {
        Map<Enchantment, Integer> out = new LinkedHashMap<>();
        if (stack.isEmpty()) {
            return out;
        }
        out.putAll(EnchantmentHelper.getEnchantments(stack));
        return out;
    }

    public static int apply(Level level, ItemStack stack, @Nullable Player player, Params params,
                            Map<Enchantment, Integer> before, RandomSource random) {
        if (level.isClientSide || stack.isEmpty()) {
            return 0;
        }
        List<Map.Entry<Enchantment, Integer>> fresh = new ArrayList<>();
        Map<Enchantment, Integer> now = EnchantmentHelper.getEnchantments(stack);
        for (Map.Entry<Enchantment, Integer> e : now.entrySet()) {
            if (e.getValue() > before.getOrDefault(e.getKey(), 0)) {
                fresh.add(e);
            }
        }
        if (fresh.isEmpty()) {
            return 0;
        }
        List<Map.Entry<Enchantment, Integer>> pool = new ArrayList<>();
        for (Map.Entry<Enchantment, Integer> entry : fresh) {
            if (nextStageOf(stack, entry.getKey()).isPresent()) {
                pool.add(entry);
            }
        }
        if (pool.isEmpty()) {
            return 0;
        }
        boolean guaranteed = player != null && UEPlayerData.guaranteedAscensions(player) > 0;
        double chance = AscensionChance.chance(params.row(), params.power(), params.arcana(),
                params.stable(), params.apothic());
        if (!guaranteed && random.nextDouble() >= chance) {
            return 0;
        }
        int want = params.apothic() ? AscensionChance.count(params.power(), random)
                : AscensionChance.vanillaCount(random);
        int done = 0;
        for (int i = 0; i < Math.min(want, pool.size()); i++) {
            Map.Entry<Enchantment, Integer> picked = pool.remove(random.nextInt(pool.size()));
            ResourceLocation rootId = BuiltInRegistries.ENCHANTMENT.getKey(picked.getKey());
            if (rootId == null) {
                continue;
            }
            ResourceLocation currentStage = UEComponents.ascensionOf(stack).stages().get(rootId);
            LineageTier currentTier = currentStage == null ? LineageTier.NATIVE
                    : UERoots.lineageTier(UERoots.tierOfStage(currentStage)).orElse(LineageTier.NATIVE);
            AscensionTier rolled = params.apothic() ? AscensionChance.apothicTier(random)
                    : AscensionChance.vanillaTier(random);
            Optional<ResourceLocation> next = stageFor(rootId, currentTier, rolled);
            if (next.isEmpty()) {
                continue;
            }
            ResourceLocation stageId = next.get();
            Optional<LineageTier> tier = UERoots.lineageTier(UERoots.tierOfStage(stageId));
            if (tier.isEmpty() || tier.get() == LineageTier.NATIVE) {
                continue;
            }
            int maxLevel = StageLookup.maxLevelOf(tier.get(), rootId, 0);
            if (maxLevel <= 0) {
                continue;
            }
            AscensionTier targetTier = AscensionTier.values()[tier.get().ordinal() - 1];
            int target;
            if (params.apothic()) {
                int cap = Math.min(maxLevel, AscensionChance.levelCapFromEterna(params.power()));
                int raw = AscensionChance.level(cap, params.quanta(), random);
                target = (int) Math.max(1, Math.round(raw * AscensionChance.apothicLevelFactor(targetTier)));
            } else {
                int base = currentStage == null ? Math.max(1, picked.getValue())
                        : Math.max(1, UEComponents.ascensionOf(stack).tierLevelOf(rootId));
                target = AscensionChance.vanillaLevel(base, targetTier);
            }
            AscensionLogic.writeAscension(stack, picked.getKey(), rootId, stageId, maxLevel,
                    Math.min(target, Math.max(1, maxLevel)));
            done++;
        }
        if (guaranteed && done > 0 && player != null) {
            UEPlayerData.setGuaranteedAscensions(player, UEPlayerData.guaranteedAscensions(player) - 1);
        }
        return done;
    }

    private static Optional<ResourceLocation> stageFor(ResourceLocation rootId, LineageTier currentTier,
                                                        AscensionTier rolledTier) {
        LineageTier lowest = currentTier.next().orElse(null);
        if (lowest == null) {
            return Optional.empty();
        }
        LineageTier rolled = rolledTier.asLineageTier();
        LineageTier want = rolled.ordinal() >= lowest.ordinal() ? rolled : lowest;
        for (LineageTier tier = want; tier != null; tier = tier.next().orElse(null)) {
            Optional<ResourceLocation> stage = StageLookup.stageIdOf(rootId, tier);
            if (stage.isPresent()) {
                return stage;
            }
        }
        LineageTier best = null;
        for (LineageTier tier = lowest; tier != null; tier = tier.next().orElse(null)) {
            if (StageLookup.stageIdOf(rootId, tier).isPresent()) {
                best = tier;
            }
        }
        return best == null ? Optional.empty() : StageLookup.stageIdOf(rootId, best);
    }

    public static Optional<ResourceLocation> nextStageOf(ItemStack stack, Enchantment root) {
        ResourceLocation rootId = BuiltInRegistries.ENCHANTMENT.getKey(root);
        if (rootId == null) {
            return Optional.empty();
        }
        ResourceLocation current = UEComponents.ascensionOf(stack).stages().get(rootId);
        if (current == null) {
            return StageLookup.stageIdOf(rootId, LineageTier.ADVANCED);
        }
        return UERoots.lineageTier(UERoots.tierOfStage(current))
                .flatMap(LineageTier::next)
                .flatMap(tier -> StageLookup.stageIdOf(rootId, tier));
    }
}
