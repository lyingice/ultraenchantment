package com.lyingice.ultraenchantment.mixin;

import com.lyingice.ultraenchantment.logic.TableAscension;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.EnchantmentMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.block.EnchantmentTableBlock;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 原版附魔台的「进阶」注入点。 */
@Mixin(EnchantmentMenu.class)
public abstract class EnchantmentMenuMixin {

    @Shadow
    @Final
    private ContainerLevelAccess access;

    @Unique
    private Map<Enchantment, Integer> ue$before;

    @Inject(method = "clickMenuButton", at = @At("HEAD"))
    private void ue$snapshotBeforeEnchant(Player player, int buttonId, CallbackInfoReturnable<Boolean> cir) {
        this.ue$before = TableAscension.snapshot(((EnchantmentMenu) (Object) this).getSlot(0).getItem());
    }

    @Inject(method = "clickMenuButton", at = @At("RETURN"))
    private void ue$ascendAfterEnchant(Player player, int buttonId, CallbackInfoReturnable<Boolean> cir) {
        Map<Enchantment, Integer> before = this.ue$before;
        this.ue$before = null;
        if (before == null || !cir.getReturnValueZ()) {
            return;
        }
        ItemStack stack = ((EnchantmentMenu) (Object) this).getSlot(0).getItem();
        if (stack.isEmpty()) {
            return;
        }
        this.access.execute((level, pos) -> {
            double power = 0.0D;
            for (BlockPos offset : EnchantmentTableBlock.BOOKSHELF_OFFSETS) {
                if (EnchantmentTableBlock.isValidBookShelf(level, pos, offset)) {
                    BlockPos shelf = pos.offset(offset);
                    power += level.getBlockState(shelf).getEnchantPowerBonus(level, shelf);
                }
            }
            TableAscension.apply(level, stack, player, TableAscension.Params.vanilla(buttonId, power),
                    before, level.random);
        });
    }
}
