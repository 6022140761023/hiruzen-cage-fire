package com.lyn.hiruzencagefire;

import com.lyn.hiruzencagefire.network.ModNetwork;
import com.lyn.hiruzencagefire.registry.ModEntities;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

@Mod(HiruzenCageFireMod.MOD_ID)
public class HiruzenCageFireMod {
    public static final String MOD_ID = "hiruzencagefire";
    public static final Logger LOGGER = LogManager.getLogger(MOD_ID);

    public HiruzenCageFireMod() {
        IEventBus modEventBus = FMLJavaModLoadingContext.get().getModEventBus();
        ModEntities.ENTITIES.register(modEventBus);
        modEventBus.addListener(this::commonSetup);

        MinecraftForge.EVENT_BUS.register(this);
        LOGGER.info("[HiruzenCageFire] Code-layer mod initialized (no NPC/storyline gate; skills enabled by default).");
    }

    private void commonSetup(final FMLCommonSetupEvent event) {
        event.enqueueWork(ModNetwork::register);
    }
}
