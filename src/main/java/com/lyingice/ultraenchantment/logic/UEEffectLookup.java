package com.lyingice.ultraenchantment.logic;

import com.lyingice.ultraenchantment.content.StageDefinition;
import com.lyingice.ultraenchantment.content.UEEffect;
import com.lyingice.ultraenchantment.registry.UEComponents;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** ue:* 扩展效果解析层。 */
public final class UEEffectLookup {
    private UEEffectLookup() {}

    public record Resolved(ResourceLocation root, UEEffect effect, int level,
                           ItemStack stack, EquipmentSlot slot) {}

    public static List<Resolved> fromEquipment(LivingEntity entity) {
        List<Resolved> out = new ArrayList<>();
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ItemStack stack = entity.getItemBySlot(slot);
            if (!stack.isEmpty()) {
                out.addAll(fromStack(stack, slot));
            }
        }
        return out;
    }

    public static List<Resolved> fromWeapon(LivingEntity entity) {
        ItemStack main = entity.getMainHandItem();
        if (!main.isEmpty()) {
            return fromStack(main, EquipmentSlot.MAINHAND);
        }
        ItemStack off = entity.getOffhandItem();
        return off.isEmpty() ? List.of() : fromStack(off, EquipmentSlot.OFFHAND);
    }

    public static List<Resolved> fromOffhand(LivingEntity entity) {
        ItemStack off = entity.getOffhandItem();
        return off.isEmpty() ? List.of() : fromStack(off, EquipmentSlot.OFFHAND);
    }

    public static List<Resolved> fromSlots(Iterable<ItemStack> stacks) {
        List<Resolved> out = new ArrayList<>();
        for (ItemStack stack : stacks) {
            if (!stack.isEmpty()) {
                out.addAll(fromStack(stack, null));
            }
        }
        return out;
    }

    public static List<Resolved> fromStack(ItemStack stack) {
        return fromStack(stack, null);
    }

    public static List<Resolved> fromStack(ItemStack stack, EquipmentSlot slot) {
        if (stack == null || stack.isEmpty()) {
            return List.of();
        }
        var data = UEComponents.ascensionOf(stack);
        Map<ResourceLocation, ResourceLocation> recorded = data.stages();
        if (recorded.isEmpty()) {
            return List.of();
        }
        List<Resolved> out = new ArrayList<>();
        recorded.forEach((root, stageId) -> {
            StageDefinition stage = StageStore.byId(stageId);
            if (stage == null || stage.ueEffects().isEmpty()) {
                return;
            }
            int level = Math.max(1, data.tierLevelOf(root));
            for (UEEffect effect : stage.ueEffects()) {
                out.add(new Resolved(root, effect, level, stack, slot));
            }
        });
        return out;
    }

    public static <T extends UEEffect> Optional<T> find(List<Resolved> resolved, Class<T> type) {
        for (Resolved entry : resolved) {
            if (type.isInstance(entry.effect())) {
                return Optional.of(type.cast(entry.effect()));
            }
        }
        return Optional.empty();
    }

    public static <T extends UEEffect> List<Resolved> findAll(List<Resolved> resolved, Class<T> type) {
        List<Resolved> out = new ArrayList<>();
        for (Resolved entry : resolved) {
            if (type.isInstance(entry.effect())) {
                out.add(entry);
            }
        }
        return out;
    }

    public static boolean serverSide(LivingEntity entity) {
        return entity != null && !entity.level().isClientSide();
    }

    public static boolean active(LivingEntity entity) {
        return entity != null && entity.isAlive() && !entity.isRemoved();
    }

    public static boolean opposing(LivingEntity a, LivingEntity b) {
        return a != null && b != null && a != b && a.isAlive() && b.isAlive();
    }

    public static boolean usablePlayer(Player player) {
        return player != null && player.isAlive() && !player.isSpectator();
    }
}
