package com.lyingice.ultraenchantment.client;

import com.lyingice.ultraenchantment.Ultraenchantment;
import com.lyingice.ultraenchantment.registry.UENetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** 多段跳客户端按键检测。 */
@Mod.EventBusSubscriber(modid = Ultraenchantment.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class UEKeyInput {
    private UEKeyInput() {}

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.screen != null) {
            return;
        }
        while (minecraft.options.keyJump.consumeClick()) {
            if (player.onGround() || player.getAbilities().flying || player.isFallFlying()
                    || player.isPassenger() || player.isInWater()) {
                continue;
            }
            UENetwork.sendStageRequestAirJump();
        }
    }
}
