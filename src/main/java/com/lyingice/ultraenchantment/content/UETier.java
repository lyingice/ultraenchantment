package com.lyingice.ultraenchantment.content;

import javax.annotation.Nullable;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.ItemStack;

/** 物品形态阶级。运行时由物品 NBT 的 CustomModelData 承载（1 = 高阶 / 2 = 超级 / 3 = 究极）。 */
public enum UETier implements StringRepresentable {
    ADVANCED("advanced", 1),
    SUPER("super", 2),
    ULTRA("ultra", 3);

    private static final UETier[] VALUES = values();
    private static final UETier[] BY_MODEL_DATA;

    static {
        int max = 0;
        for (UETier tier : VALUES) {
            max = Math.max(max, tier.modelData);
        }
        BY_MODEL_DATA = new UETier[max + 1];
        for (UETier tier : VALUES) {
            BY_MODEL_DATA[tier.modelData] = tier;
        }
    }

    public static final UETier DEFAULT = ADVANCED;
    private final String id;
    private final int modelData;

    UETier(String id, int modelData) {
        this.id = id;
        this.modelData = modelData;
    }

    public String id() {
        return this.id;
    }

    @Override
    public String getSerializedName() {
        return this.id;
    }

    public int modelData() {
        return this.modelData;
    }

    @Nullable
    public UETier next() {
        return this.ordinal() + 1 < VALUES.length ? VALUES[this.ordinal() + 1] : null;
    }

    @Nullable
    public static UETier byModelData(int modelData) {
        return modelData > 0 && modelData < BY_MODEL_DATA.length ? BY_MODEL_DATA[modelData] : null;
    }

    public static UETier of(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag == null || !tag.contains("CustomModelData")) {
            return DEFAULT;
        }
        UETier tier = byModelData(tag.getInt("CustomModelData"));
        return tier == null ? DEFAULT : tier;
    }

    public static void apply(ItemStack stack, UETier tier) {
        stack.getOrCreateTag().putInt("CustomModelData", tier.modelData());
    }
}
