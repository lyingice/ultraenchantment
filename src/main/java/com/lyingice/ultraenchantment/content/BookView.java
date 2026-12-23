package com.lyingice.ultraenchantment.content;

public final class BookView {
    private BookView() {}

    public static int subjectOffset(String subjectId) {
        return switch (subjectId) {
            case "inscription" -> 0;
            case "ascension" -> 10;
            case "upgrade" -> 20;
            default -> throw new IllegalArgumentException("未知科目: " + subjectId);
        };
    }

    public static int predicateOf(BookSubject subject, UETier tier) {
        return predicateOf(subject.id(), tier);
    }

    public static int predicateOf(String subjectId, UETier tier) {
        return subjectOffset(subjectId) + tier.modelData();
    }
}
