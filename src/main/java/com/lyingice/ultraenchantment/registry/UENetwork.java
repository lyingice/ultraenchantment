package com.lyingice.ultraenchantment.registry;

import com.lyingice.ultraenchantment.Ultraenchantment;
import com.lyingice.ultraenchantment.content.CodexData;
import com.lyingice.ultraenchantment.event.UEMovementEvents;
import com.lyingice.ultraenchantment.logic.StageStore;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

/** Forge 1.20.1 SimpleChannel 网络层。 */
public final class UENetwork {
    private UENetwork() {}

    private static final String PROTOCOL = "1";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            ResourceLocation.fromNamespaceAndPath(Ultraenchantment.MODID, "main"),
            () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);

    private static boolean registered = false;

    public static void register() {
        if (registered) {
            return;
        }
        registered = true;
        CHANNEL.messageBuilder(AirJumpMessage.class, 0)
                .encoder((msg, buf) -> {})
                .decoder(buf -> new AirJumpMessage())
                .consumerMainThread((msg, ctx) -> {
                    NetworkEvent.Context context = ctx.get();
                    ServerPlayer player = context.getSender();
                    if (player != null) {
                        UEMovementEvents.handleAirJump(player);
                    }
                }).add();

        CHANNEL.messageBuilder(UEClientState.CodexMessage.class, 1)
                .encoder(UEClientState.CodexMessage::write)
                .decoder(UEClientState.CodexMessage::new)
                .consumerMainThread((msg, ctx) -> ctx.get().enqueueWork(
                        () -> UEClientState.setCodex(msg.data())))
                .add();

        CHANNEL.messageBuilder(UEClientState.StageMessage.class, 2)
                .encoder(UEClientState.StageMessage::write)
                .decoder(UEClientState.StageMessage::new)
                .consumerMainThread((msg, ctx) -> ctx.get().enqueueWork(() -> {
                    CompoundTag tag = msg.tag();
                    if (tag == null) {
                        return;
                    }
                    Map<ResourceLocation, String> raw = new HashMap<>();
                    for (String key : tag.getAllKeys()) {
                        ResourceLocation id = ResourceLocation.tryParse(key);
                        if (id != null) {
                            raw.put(id, tag.getString(key));
                        }
                    }
                    StageStore.replaceRaw(raw);
                }))
                .add();
    }

    public static void sendCodex(ServerPlayer player, CodexData data) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new UEClientState.CodexMessage(data));
    }

    public static void sendStages(ServerPlayer player) {
        CompoundTag tag = new CompoundTag();
        StageStore.rawJson().forEach((id, json) -> tag.putString(id.toString(), json));
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new UEClientState.StageMessage(tag));
    }

    public static void sendStageRequestAirJump() {
        CHANNEL.sendToServer(new AirJumpMessage());
    }

    public record AirJumpMessage() {}
}
