package com.lyingice.ultraenchantment.mixin;

import com.lyingice.ultraenchantment.logic.StageEffectRuntime;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** 抢夺的 equipment_drops：提升生物装备掉落概率。 */
@Mixin(Mob.class)
public abstract class MobMixin {

    @Shadow
    private float[] handDropChances;

    @Shadow
    private float[] armorDropChances;

    @Redirect(method = "dropCustomDeathLoot",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/Mob;getEquipmentDropChance(Lnet/minecraft/world/entity/EquipmentSlot;)F"))
    private float ue$equipmentDropChance(Mob mob, EquipmentSlot slot) {
        float base = switch (slot.getType()) {
            case HAND -> this.handDropChances[slot.getIndex()];
            case ARMOR -> this.armorDropChances[slot.getIndex()];
            default -> 0.0f;
        };
        return StageEffectRuntime.equipmentDropChance(mob, slot, base);
    }
}
