package com.lyingice.ultraenchantment.event;

import com.lyingice.ultraenchantment.UEConfig;
import com.lyingice.ultraenchantment.content.UEEffect;
import com.lyingice.ultraenchantment.logic.UEEffectExecution;
import com.lyingice.ultraenchantment.logic.UEEffectLookup;
import com.lyingice.ultraenchantment.registry.UEPlayerData;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** 多段跳：服务端权威。 */
public final class UEMovementEvents {
    private UEMovementEvents() {}

    public static final UEMovementEvents INSTANCE = new UEMovementEvents();
    private static final double AIR_JUMP_POWER = 0.42;

    @SubscribeEvent
    public void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || UEEffectExecution.disabled()) {
            return;
        }
        Player player = event.player;
        if (player.level().isClientSide()) {
            return;
        }
        if (player.onGround()) {
            UEPlayerData.setAirJumpsLeft(player, maxJumps(player));
        }
    }

    public static boolean handleAirJump(Player player) {
        if (UEEffectExecution.disabled() || player.level().isClientSide()) {
            return false;
        }
        if (player.onGround() || player.isFallFlying() || player.isPassenger()
                || player.getAbilities().flying || player.isInWater()) {
            return false;
        }
        int left = UEPlayerData.airJumpsLeft(player);
        if (left <= 0) {
            return false;
        }
        UEPlayerData.setAirJumpsLeft(player, left - 1);
        Vec3 motion = player.getDeltaMovement();
        player.setDeltaMovement(motion.x, AIR_JUMP_POWER, motion.z);
        player.hasImpulse = true;
        player.fallDistance = 0.0f;
        player.hurtMarked = true;
        return true;
    }

    private static int maxJumps(Player player) {
        int best = 0;
        for (UEEffectLookup.Resolved entry : UEEffectLookup.fromEquipment(player)) {
            if (entry.effect() instanceof UEEffect.MultiJump multi) {
                best = Math.max(best, multi.jumps().atInt(entry.level()));
            }
        }
        return Math.min(best, UEConfig.MAX_MULTI_JUMPS.get());
    }
}
