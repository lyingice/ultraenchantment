package com.lyingice.ultraenchantment.event;

import com.lyingice.ultraenchantment.registry.UENetwork;
import com.lyingice.ultraenchantment.registry.UEPlayerData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.OnDatapackSyncEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** 数据同步：登录 / 数据包同步时把阶段定义与图鉴发给客户端。 */
public final class UEDataSyncEvents {
    private UEDataSyncEvents() {}

    public static final UEDataSyncEvents INSTANCE = new UEDataSyncEvents();

    @SubscribeEvent
    public void onDatapackSync(OnDatapackSyncEvent event) {
        event.getPlayers().forEach(player -> {
            UENetwork.sendStages(player);
            UENetwork.sendCodex(player, UEPlayerData.codex(player));
        });
    }

    @SubscribeEvent
    public void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            UENetwork.sendStages(player);
            UENetwork.sendCodex(player, UEPlayerData.codex(player));
        }
    }

    @SubscribeEvent
    public void onClone(PlayerEvent.Clone event) {
        UEPlayerData.copyOnDeath(event.getOriginal(), event.getEntity());
        if (event.getEntity() instanceof ServerPlayer player) {
            UENetwork.sendCodex(player, UEPlayerData.codex(player));
        }
    }
}
