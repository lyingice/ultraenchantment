package com.lyingice.ultraenchantment.registry;

import com.lyingice.ultraenchantment.content.CodexData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;

public final class UEClientState {
    private UEClientState() {}

    private static volatile CodexData codex = CodexData.EMPTY;

    public static CodexData codex() {
        return codex;
    }

    public static void setCodex(CodexData data) {
        codex = data == null ? CodexData.EMPTY : data;
    }

    /** 客户端网络包：图鉴同步。 */
    public record CodexMessage(CodexData data) {
        public CodexMessage(FriendlyByteBuf buf) {
            this(CodexData.fromTag(buf.readNbt()));
        }

        public void write(FriendlyByteBuf buf) {
            buf.writeNbt(this.data.toTag());
        }
    }

    /** 客户端网络包：阶段数据全量同步。 */
    public record StageMessage(CompoundTag tag) {
        public StageMessage(FriendlyByteBuf buf) {
            this(buf.readNbt());
        }

        public void write(FriendlyByteBuf buf) {
            buf.writeNbt(this.tag);
        }
    }
}
