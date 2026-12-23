package com.lyingice.ultraenchantment.registry;

import com.google.common.collect.ImmutableSet;
import com.lyingice.ultraenchantment.Ultraenchantment;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class UEProfessions {
    private UEProfessions() {}

    public static final DeferredRegister<PoiType> POI_TYPES =
            DeferredRegister.create(ForgeRegistries.POI_TYPES, Ultraenchantment.MODID);

    public static final DeferredRegister<VillagerProfession> PROFESSIONS =
            DeferredRegister.create(ForgeRegistries.VILLAGER_PROFESSIONS, Ultraenchantment.MODID);

    public static final RegistryObject<PoiType> ADVANCED_ENCHANTER_POI =
            POI_TYPES.register("advanced_enchanter", () -> new PoiType(
                    ImmutableSet.copyOf(Blocks.ENCHANTING_TABLE.getStateDefinition().getPossibleStates()),
                    1, 1));

    public static final RegistryObject<VillagerProfession> ADVANCED_ENCHANTER =
            PROFESSIONS.register("advanced_enchanter", () -> new VillagerProfession(
                    "advanced_enchanter",
                    holder -> holder.is(ADVANCED_ENCHANTER_POI.getKey()),
                    holder -> holder.is(ADVANCED_ENCHANTER_POI.getKey()),
                    ImmutableSet.of(),
                    ImmutableSet.of(),
                    SoundEvents.VILLAGER_WORK_LIBRARIAN));
}
