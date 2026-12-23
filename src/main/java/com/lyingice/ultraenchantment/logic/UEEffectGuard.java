package com.lyingice.ultraenchantment.logic;

import com.lyingice.ultraenchantment.UEConfig;
import java.util.Set;
import java.util.WeakHashMap;

/** 扩展效果的重入保护。 */
public final class UEEffectGuard {
    private UEEffectGuard() {}

    private static final ThreadLocal<WeakHashMap<Object, Integer>> ACTIVE =
            ThreadLocal.withInitial(WeakHashMap::new);

    public static boolean enter(Object entity) {
        WeakHashMap<Object, Integer> active = ACTIVE.get();
        int depth = active.getOrDefault(entity, 0);
        if (depth >= UEConfig.MAX_EFFECT_RECURSION.get()) {
            return false;
        }
        active.put(entity, depth + 1);
        return true;
    }

    public static void exit(Object entity) {
        WeakHashMap<Object, Integer> active = ACTIVE.get();
        Integer depth = active.get(entity);
        if (depth == null) {
            return;
        }
        if (depth <= 1) {
            active.remove(entity);
        } else {
            active.put(entity, depth - 1);
        }
    }

    public static boolean isActive(Object entity) {
        return ACTIVE.get().containsKey(entity);
    }

    public static boolean run(Object entity, Runnable action) {
        if (!enter(entity)) {
            return false;
        }
        try {
            action.run();
            return true;
        } finally {
            exit(entity);
        }
    }

    public static void clear() {
        ACTIVE.get().clear();
    }

    public static int activeCount() {
        Set<Object> keys = ACTIVE.get().keySet();
        return keys.size();
    }
}
