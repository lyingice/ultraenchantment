package com.lyingice.ultraenchantment.event;

import com.lyingice.ultraenchantment.Ultraenchantment;
import com.lyingice.ultraenchantment.logic.trade.UEProfessionTrades;
import com.lyingice.ultraenchantment.registry.UEProfessions;
import java.util.List;
import net.minecraft.world.entity.npc.VillagerTrades;
import net.minecraftforge.event.village.VillagerTradesEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

public final class VillagerTradeEvents {
    private VillagerTradeEvents() {}

    public static final VillagerTradeEvents INSTANCE = new VillagerTradeEvents();

    @SubscribeEvent
    public void onVillagerTrades(VillagerTradesEvent event) {
        if (event.getType() != UEProfessions.ADVANCED_ENCHANTER.get()) {
            return;
        }
        var trades = event.getTrades();
        for (int level = 1; level <= 4; level++) {
            List<VillagerTrades.ItemListing> listings = trades.get(level);
            if (listings == null) {
                continue;
            }
            listings.add(new UEProfessionTrades.RandomInscription(level));
            listings.add(new UEProfessionTrades.RandomTargetedAscension(level));
        }
        List<VillagerTrades.ItemListing> master = trades.get(5);
        if (master != null) {
            master.add(new UEProfessionTrades.GenericAscension());
            master.add(new UEProfessionTrades.GenericUpgrade());
        }
        Ultraenchantment.LOGGER.info("[TRADE] 已为附魔进阶师挂载交易：1-4 级 {} 条，5 级 {} 条",
                4 * 2, master == null ? 0 : 2);
    }
}
