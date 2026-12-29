package com.lyn.hiruzencagefire.event;

import com.lyn.hiruzencagefire.HiruzenCageFireMod;
import com.lyn.hiruzencagefire.capability.HiruzenCapability;
import com.lyn.hiruzencagefire.capability.HiruzenData;
import com.lyn.hiruzencagefire.command.HiruzenCommand;
import com.lyn.hiruzencagefire.network.ModNetwork;
import com.lyn.hiruzencagefire.skill.HiruzenSkillManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.capabilities.RegisterCapabilitiesEvent;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = HiruzenCageFireMod.MOD_ID)
public class ModServerEvents {
    private static final ResourceLocation CAP_ID = new ResourceLocation(HiruzenCageFireMod.MOD_ID, "hiruzen_data");

    @SubscribeEvent
    public static void onAttachCapabilitiesPlayer(AttachCapabilitiesEvent<Entity> event) {
        if (event.getObject() instanceof Player) {
            if (!event.getObject().getCapability(HiruzenCapability.HIRUZEN_DATA).isPresent()) {
                HiruzenCapability provider = new HiruzenCapability();
                event.addCapability(CAP_ID, provider);
                event.addListener(provider::invalidate);
            }
        }
    }

    @SubscribeEvent
    public static void onPlayerCloned(PlayerEvent.Clone event) {
        event.getOriginal().reviveCaps();
        event.getOriginal().getCapability(HiruzenCapability.HIRUZEN_DATA).ifPresent(oldData ->
                event.getEntity().getCapability(HiruzenCapability.HIRUZEN_DATA).ifPresent(newData ->
                        newData.copyFrom(oldData)));
        event.getOriginal().invalidateCaps();
    }

    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            ModNetwork.syncToPlayer(sp);
        }
    }

    @SubscribeEvent
    public static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            ModNetwork.syncToPlayer(sp);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            sp.getCapability(HiruzenCapability.HIRUZEN_DATA).ifPresent(data -> data.casts.cancel(sp));
        }
    }

    @SubscribeEvent
    public static void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            ModNetwork.syncToPlayer(sp);
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.player instanceof ServerPlayer sp) {
            HiruzenSkillManager.tickPlayer(sp);
        }
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        HiruzenCommand.register(event.getDispatcher());
    }

    @Mod.EventBusSubscriber(modid = HiruzenCageFireMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static class ModBusEvents {
        @SubscribeEvent
        public static void onRegisterCapabilities(RegisterCapabilitiesEvent event) {
            event.register(HiruzenData.class);
        }
    }
}
