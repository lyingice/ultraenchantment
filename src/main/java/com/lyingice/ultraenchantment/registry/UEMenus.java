package com.lyingice.ultraenchantment.registry;

import com.lyingice.ultraenchantment.Ultraenchantment;
import com.lyingice.ultraenchantment.menu.AscensionTableMenu;
import com.lyingice.ultraenchantment.menu.LibraryMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class UEMenus {
    private UEMenus() {}

    public static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(ForgeRegistries.MENU_TYPES, Ultraenchantment.MODID);

    public static final RegistryObject<MenuType<LibraryMenu>> ENCHANTMENT_LIBRARY =
            MENUS.register("advanced_enchantment_library", () -> IForgeMenuType.create(
                    (windowId, inventory, data) -> new LibraryMenu(windowId, inventory, data.readBlockPos())));

    public static final RegistryObject<MenuType<AscensionTableMenu>> ASCENSION_TABLE =
            MENUS.register("ascension_table", () -> IForgeMenuType.create(
                    (windowId, inventory, data) -> new AscensionTableMenu(windowId, inventory, data.readBlockPos())));
}
