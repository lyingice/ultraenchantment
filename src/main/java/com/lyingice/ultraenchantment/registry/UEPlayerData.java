package com.lyingice.ultraenchantment.registry;

import com.lyingice.ultraenchantment.content.CodexData;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/**
 * 玩家数据存储（1.20.1 用 Forge persistent data 代替 AttachmentType）。
 */
public final class UEPlayerData {
    private UEPlayerData() {}

    private static final String TAG_CODEX = "ultraenchantment:codex";
    private static final String TAG_GUARANTEE = "ultraenchantment:guaranteed_ascensions";

    private static final Map<UUID, Integer> AIR_JUMPS = new WeakHashMap<>();

    public static CodexData codex(Player player) {
        if (player == null) {
            return CodexData.EMPTY;
        }
        CompoundTag tag = player.getPersistentData().getCompound(TAG_CODEX);
        return CodexData.fromTag(tag);
    }

    public static void setCodex(Player player, CodexData data) {
        if (player == null) {
            return;
        }
        player.getPersistentData().put(TAG_CODEX, (data == null ? CodexData.EMPTY : data).toTag());
        if (player instanceof ServerPlayer sp) {
            UENetwork.sendCodex(sp, data == null ? CodexData.EMPTY : data);
        }
    }

    public static int guaranteedAscensions(Player player) {
        if (player == null) {
            return 0;
        }
        return player.getPersistentData().getInt(TAG_GUARANTEE);
    }

    public static void setGuaranteedAscensions(Player player, int count) {
        if (player == null) {
            return;
        }
        player.getPersistentData().putInt(TAG_GUARANTEE, Math.max(0, count));
    }

    public static int airJumpsLeft(Player player) {
        if (player == null) {
            return 0;
        }
        return AIR_JUMPS.getOrDefault(player.getUUID(), 0);
    }

    public static void setAirJumpsLeft(Player player, int count) {
        if (player == null) {
            return;
        }
        AIR_JUMPS.put(player.getUUID(), Math.max(0, count));
    }

    /** 玩家死亡重生时复制 persistent data（Forge 默认不自动搬）。 */
    public static void copyOnDeath(Player original, Player clone) {
        CompoundTag from = original.getPersistentData();
        clone.getPersistentData().put(TAG_CODEX, from.getCompound(TAG_CODEX).copy());
        clone.getPersistentData().putInt(TAG_GUARANTEE, from.getInt(TAG_GUARANTEE));
    }
}
