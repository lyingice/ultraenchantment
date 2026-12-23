package com.lyingice.ultraenchantment.logic.trade;

import com.lyingice.ultraenchantment.content.AscensionTier;
import com.lyingice.ultraenchantment.content.BookSpecs;
import com.lyingice.ultraenchantment.content.BookSubject;
import com.lyingice.ultraenchantment.content.LineageTier;
import com.lyingice.ultraenchantment.logic.BookFactory;
import com.lyingice.ultraenchantment.registry.UEComponents;
import java.util.List;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.VillagerTrades;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;

public final class UEProfessionTrades {
    private UEProfessionTrades() {}

    public static final int BOOK_MAX_USES = 12;
    public static final float BOOK_PRICE_MULTIPLIER = 0.2F;
    public static final int MASTER_MAX_USES = 1;
    public static final int ECHO_SHARD_MIN = 2;
    public static final int ECHO_SHARD_MAX = 6;
    public static final int NETHER_STAR_MIN = 1;
    public static final int NETHER_STAR_MAX = 3;
    public static final int[] XP_SELL = {0, 4, 18, 25, 32, 40};

    private static int echoShards(RandomSource random) {
        return ECHO_SHARD_MIN + random.nextInt(ECHO_SHARD_MAX - ECHO_SHARD_MIN + 1);
    }

    private static int netherStars(RandomSource random) {
        return NETHER_STAR_MIN + random.nextInt(NETHER_STAR_MAX - NETHER_STAR_MIN + 1);
    }

    private static int xp(int villagerLevel) {
        int i = Math.max(1, Math.min(5, villagerLevel));
        return XP_SELL[i];
    }

    public static final class RandomInscription implements VillagerTrades.ItemListing {
        private final int villagerLevel;

        public RandomInscription(int villagerLevel) {
            this.villagerLevel = villagerLevel;
        }

        @Nullable
        @Override
        public MerchantOffer getOffer(Entity trader, RandomSource random) {
            Optional<ResourceLocation> picked = LineageTradePool.pick(random);
            if (picked.isEmpty() || LineageTradePool.enchantment(picked.get()).isEmpty()) {
                return null;
            }
            ResourceLocation rootId = picked.get();
            int maxLevel = LineageTradePool.advancedMaxLevel(rootId, 1);
            int level = 1 + random.nextInt(Math.max(1, maxLevel));
            ItemStack book = BookFactory.create(BookSubject.INSCRIPTION, AscensionTier.ADVANCED.asViewTier());
            UEComponents.setInscriptionSpec(book, new BookSpecs.Inscription(AscensionTier.ADVANCED,
                    List.of(new BookSpecs.Inscription.Entry(rootId, level))));
            return new MerchantOffer(new ItemStack(Items.BOOK), new ItemStack(Items.ECHO_SHARD, echoShards(random)),
                    book, 0, BOOK_MAX_USES, xp(this.villagerLevel), BOOK_PRICE_MULTIPLIER);
        }
    }

    public static final class RandomTargetedAscension implements VillagerTrades.ItemListing {
        private final int villagerLevel;

        public RandomTargetedAscension(int villagerLevel) {
            this.villagerLevel = villagerLevel;
        }

        @Nullable
        @Override
        public MerchantOffer getOffer(Entity trader, RandomSource random) {
            Optional<ResourceLocation> picked = LineageTradePool.pick(random);
            if (picked.isEmpty() || LineageTradePool.enchantment(picked.get()).isEmpty()) {
                return null;
            }
            ResourceLocation rootId = picked.get();
            ItemStack book = BookFactory.create(BookSubject.ASCENSION, AscensionTier.ADVANCED.asViewTier());
            UEComponents.setAscensionSpec(book,
                    new BookSpecs.Ascension(LineageTier.NATIVE, LineageTier.ADVANCED, Optional.of(rootId)));
            return new MerchantOffer(new ItemStack(Items.BOOK), new ItemStack(Items.ECHO_SHARD, echoShards(random)),
                    book, 0, BOOK_MAX_USES, xp(this.villagerLevel), BOOK_PRICE_MULTIPLIER);
        }
    }

    public static final class GenericAscension implements VillagerTrades.ItemListing {
        @Nullable
        @Override
        public MerchantOffer getOffer(Entity trader, RandomSource random) {
            ItemStack book = BookFactory.create(BookSubject.ASCENSION, AscensionTier.ADVANCED.asViewTier());
            UEComponents.setAscensionSpec(book,
                    new BookSpecs.Ascension(LineageTier.NATIVE, LineageTier.ADVANCED, Optional.empty()));
            return new MerchantOffer(new ItemStack(Items.NETHER_STAR, netherStars(random)), ItemStack.EMPTY,
                    book, 0, MASTER_MAX_USES, xp(5), BOOK_PRICE_MULTIPLIER);
        }
    }

    public static final class GenericUpgrade implements VillagerTrades.ItemListing {
        @Nullable
        @Override
        public MerchantOffer getOffer(Entity trader, RandomSource random) {
            int target = 1 + random.nextInt(3);
            ItemStack book = BookFactory.create(BookSubject.UPGRADE, AscensionTier.ADVANCED.asViewTier());
            UEComponents.setUpgradeSpec(book, new BookSpecs.Upgrade(AscensionTier.ADVANCED, target));
            return new MerchantOffer(new ItemStack(Items.NETHER_STAR, netherStars(random)), ItemStack.EMPTY,
                    book, 0, MASTER_MAX_USES, xp(5), BOOK_PRICE_MULTIPLIER);
        }
    }
}
