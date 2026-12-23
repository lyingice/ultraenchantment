package com.lyingice.ultraenchantment.content;

import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.util.StringRepresentable;

public enum LineageTier implements StringRepresentable {
    NATIVE("native"),
    ADVANCED("advanced"),
    SUPER("super"),
    ULTRA("ultra");

    private static final LineageTier[] VALUES = values();
    private final String id;

    LineageTier(String id) {
        this.id = id;
    }

    public String id() {
        return this.id;
    }

    @Override
    public String getSerializedName() {
        return this.id;
    }

    public Optional<LineageTier> next() {
        return this.ordinal() + 1 < VALUES.length
                ? Optional.of(VALUES[this.ordinal() + 1])
                : Optional.empty();
    }

    public boolean isAscended() {
        return this != NATIVE;
    }

    public Optional<UETier> asViewTier() {
        return switch (this) {
            case NATIVE -> Optional.empty();
            case ADVANCED -> Optional.of(UETier.ADVANCED);
            case SUPER -> Optional.of(UETier.SUPER);
            case ULTRA -> Optional.of(UETier.ULTRA);
        };
    }

    public static LineageTier of(UETier viewTier) {
        return switch (viewTier) {
            case ADVANCED -> ADVANCED;
            case SUPER -> SUPER;
            case ULTRA -> ULTRA;
        };
    }

    @Nullable
    public static LineageTier byId(String id) {
        for (LineageTier tier : VALUES) {
            if (tier.id.equals(id)) {
                return tier;
            }
        }
        return null;
    }
}
