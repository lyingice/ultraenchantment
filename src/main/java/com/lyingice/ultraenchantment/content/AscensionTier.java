package com.lyingice.ultraenchantment.content;

import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.util.StringRepresentable;

public enum AscensionTier implements StringRepresentable {
    ADVANCED("advanced"),
    SUPER("super"),
    ULTRA("ultra");

    private static final AscensionTier[] VALUES = values();
    private final String id;

    AscensionTier(String id) {
        this.id = id;
    }

    public String id() {
        return this.id;
    }

    public String translationKey() {
        return "tier." + com.lyingice.ultraenchantment.Ultraenchantment.MODID + "." + this.id;
    }

    @Override
    public String getSerializedName() {
        return this.id;
    }

    public Optional<AscensionTier> next() {
        return this.ordinal() + 1 < VALUES.length
                ? Optional.of(VALUES[this.ordinal() + 1])
                : Optional.empty();
    }

    public LineageTier asLineageTier() {
        return switch (this) {
            case ADVANCED -> LineageTier.ADVANCED;
            case SUPER -> LineageTier.SUPER;
            case ULTRA -> LineageTier.ULTRA;
        };
    }

    public static Optional<AscensionTier> of(LineageTier lineageTier) {
        return switch (lineageTier) {
            case NATIVE -> Optional.empty();
            case ADVANCED -> Optional.of(ADVANCED);
            case SUPER -> Optional.of(SUPER);
            case ULTRA -> Optional.of(ULTRA);
        };
    }

    public static AscensionTier of(UETier viewTier) {
        return switch (viewTier) {
            case ADVANCED -> ADVANCED;
            case SUPER -> SUPER;
            case ULTRA -> ULTRA;
        };
    }

    public UETier asViewTier() {
        return switch (this) {
            case ADVANCED -> UETier.ADVANCED;
            case SUPER -> UETier.SUPER;
            case ULTRA -> UETier.ULTRA;
        };
    }

    @Nullable
    public static AscensionTier byId(String id) {
        for (AscensionTier tier : VALUES) {
            if (tier.id.equals(id)) {
                return tier;
            }
        }
        return null;
    }
}
