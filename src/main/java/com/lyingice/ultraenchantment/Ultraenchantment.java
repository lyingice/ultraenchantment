package com.lyingice.ultraenchantment;

import com.lyingice.ultraenchantment.command.UECommands;
import com.lyingice.ultraenchantment.event.AnvilEvents;
import com.lyingice.ultraenchantment.event.AnvilTakeEvents;
import com.lyingice.ultraenchantment.event.BookTooltipEvents;
import com.lyingice.ultraenchantment.event.CreativeTabEvents;
import com.lyingice.ultraenchantment.event.GrindstoneEvents;
import com.lyingice.ultraenchantment.event.ReloadEvents;
import com.lyingice.ultraenchantment.event.TooltipEvents;
import com.lyingice.ultraenchantment.event.UEDataSyncEvents;
import com.lyingice.ultraenchantment.event.UECombatEvents;
import com.lyingice.ultraenchantment.event.UEMovementEvents;
import com.lyingice.ultraenchantment.event.UEPickupEvents;
import com.lyingice.ultraenchantment.event.UEProjectileEvents;
import com.lyingice.ultraenchantment.event.UEShieldEvents;
import com.lyingice.ultraenchantment.event.VillagerTradeEvents;
import com.lyingice.ultraenchantment.logic.StageEffectRuntime;
import com.lyingice.ultraenchantment.logic.StageStore;
import com.lyingice.ultraenchantment.logic.UEEnchantRegistry;
import com.lyingice.ultraenchantment.registry.UEMenus;
import com.lyingice.ultraenchantment.registry.UEMobEffects;
import com.lyingice.ultraenchantment.registry.UENetwork;
import com.lyingice.ultraenchantment.registry.UEBlockEntities;
import com.lyingice.ultraenchantment.registry.UEBlocks;
import com.lyingice.ultraenchantment.registry.UEItems;
import com.lyingice.ultraenchantment.registry.UELootModifiers;
import com.lyingice.ultraenchantment.registry.UEProfessions;
import com.mojang.logging.LogUtils;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

@Mod(Ultraenchantment.MODID)
public class Ultraenchantment {
    public static final String MODID = "ultraenchantment";
    public static final Logger LOGGER = LogUtils.getLogger();

    public Ultraenchantment() {
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, UEConfig.SPEC);
        var modBus = FMLJavaModLoadingContext.get().getModEventBus();

        UEItems.ITEMS.register(modBus);
        UEMobEffects.MOB_EFFECTS.register(modBus);
        UEBlocks.BLOCKS.register(modBus);
        UEBlockEntities.BLOCK_ENTITIES.register(modBus);
        UEMenus.MENUS.register(modBus);
        UEProfessions.POI_TYPES.register(modBus);
        UEProfessions.PROFESSIONS.register(modBus);
        UELootModifiers.SERIALIZERS.register(modBus);
        modBus.register(CreativeTabEvents.INSTANCE);
        modBus.addListener(UEEnchantRegistry::onCommonSetup);
        modBus.addListener(Ultraenchantment::onCommonSetup);

        UENetwork.register();

        MinecraftForge.EVENT_BUS.addListener(StageStore::onAddReloadListener);
        MinecraftForge.EVENT_BUS.register(UEDataSyncEvents.INSTANCE);
        MinecraftForge.EVENT_BUS.register(AnvilEvents.INSTANCE);
        MinecraftForge.EVENT_BUS.register(AnvilTakeEvents.INSTANCE);
        MinecraftForge.EVENT_BUS.register(GrindstoneEvents.INSTANCE);
        MinecraftForge.EVENT_BUS.register(TooltipEvents.INSTANCE);
        MinecraftForge.EVENT_BUS.register(BookTooltipEvents.INSTANCE);
        MinecraftForge.EVENT_BUS.register(VillagerTradeEvents.INSTANCE);
        MinecraftForge.EVENT_BUS.register(UECombatEvents.INSTANCE);
        MinecraftForge.EVENT_BUS.register(UEShieldEvents.INSTANCE);
        MinecraftForge.EVENT_BUS.register(UEMovementEvents.INSTANCE);
        MinecraftForge.EVENT_BUS.register(UEPickupEvents.INSTANCE);
        MinecraftForge.EVENT_BUS.register(UEProjectileEvents.INSTANCE);
        MinecraftForge.EVENT_BUS.addListener(UECommands::register);
        MinecraftForge.EVENT_BUS.addListener(StageEffectRuntime::applyItemAttributes);
        MinecraftForge.EVENT_BUS.register(ReloadEvents.INSTANCE);

        LOGGER.info("Ultra Enchantment loaded ({} items)", UEItems.ITEMS.getEntries().size());
    }

    private static void onCommonSetup(FMLCommonSetupEvent event) {
        ReloadEvents.refresh();
    }
}
