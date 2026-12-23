package com.lyingice.ultraenchantment.event;

import com.lyingice.ultraenchantment.UEConfig;
import com.lyingice.ultraenchantment.content.UEEffect;
import com.lyingice.ultraenchantment.logic.UEEffectExecution;
import com.lyingice.ultraenchantment.logic.UEEffectLookup;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.item.ItemTossEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** 自动拾取。 */
public final class UEPickupEvents {
    private UEPickupEvents() {}

    public static final UEPickupEvents INSTANCE = new UEPickupEvents();

    @SubscribeEvent
    public void onItemToss(ItemTossEvent event) {
        if (UEEffectExecution.disabled()) {
            return;
        }
        Player player = event.getPlayer();
        if (player.level().isClientSide() || !UEEffectLookup.usablePlayer(player)) {
            return;
        }
        if (!hasAutoPickup(player)) {
            return;
        }
        ItemEntity item = event.getEntity();
        if (item.getItem().isEmpty()) {
            return;
        }
        if (player.getInventory().add(item.getItem().copy())) {
            event.setCanceled(true);
            item.discard();
        }
    }

    /** 由 ItemEntityMixin 在 playerTouch 头部调用：允许主人立刻回收自己的掉落。 */
    public static void onPickupAttempt(ItemEntity item, Player player) {
        if (UEEffectExecution.disabled() || player.level().isClientSide()
                || !UEEffectLookup.usablePlayer(player) || !hasAutoPickup(player)) {
            return;
        }
        if (item.getOwner() == null || !item.getOwner().equals(player.getUUID())) {
            return;
        }
        double radius = UEConfig.AUTO_PICKUP_RADIUS.get();
        if (player.distanceToSqr(item) > radius * radius) {
            return;
        }
        if (item.hasPickUpDelay()) {
            item.setPickUpDelay(0);
        }
    }

    private static boolean hasAutoPickup(Player player) {
        for (UEEffectLookup.Resolved entry : UEEffectLookup.fromEquipment(player)) {
            if (entry.effect() instanceof UEEffect.AutoPickup) {
                return true;
            }
        }
        return false;
    }
}
