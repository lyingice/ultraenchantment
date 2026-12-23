package com.lyingice.ultraenchantment.content;

import java.util.Optional;
import net.minecraft.util.StringRepresentable;

public enum BookSubject implements StringRepresentable {
    ASCENSION("ascension"),
    INSCRIPTION("inscription"),
    UPGRADE("upgrade");

    private final String id;

    BookSubject(String id) {
        this.id = id;
    }

    @Override
    public String getSerializedName() {
        return this.id;
    }

    public String id() {
        return this.id;
    }

    public String translationKey() {
        return "subject.ultraenchantment." + this.id;
    }

    public static Optional<BookSubject> byId(String id) {
        for (BookSubject subject : values()) {
            if (subject.id.equals(id)) {
                return Optional.of(subject);
            }
        }
        return Optional.empty();
    }
}
