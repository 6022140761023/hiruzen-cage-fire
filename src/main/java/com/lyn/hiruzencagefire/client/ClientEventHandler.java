package com.lyn.hiruzencagefire.client;

import com.lyn.hiruzencagefire.HiruzenCageFireMod;
import com.lyn.hiruzencagefire.network.CastSkillC2SPacket;
import com.lyn.hiruzencagefire.network.ModNetwork;
import com.lyn.hiruzencagefire.network.SwitchStanceC2SPacket;
import com.lyn.hiruzencagefire.registry.ModEntities;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

public class ClientEventHandler {

    @Mod.EventBusSubscriber(modid = HiruzenCageFireMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static class ModBusClientEvents {
        @SubscribeEvent
        public static void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
            event.register(ModKeyBindings.SKILL_Z);
            event.register(ModKeyBindings.SKILL_X);
            event.register(ModKeyBindings.SKILL_C);
        }

        @SubscribeEvent
        public static void onRegisterGuiOverlays(RegisterGuiOverlaysEvent event) {
            event.registerAbove(VanillaGuiOverlay.HOTBAR.id(), "hiruzen_skills", HiruzenHudOverlay.HUD_OVERLAY);
        }

        @SubscribeEvent
        public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
            event.registerEntityRenderer(ModEntities.EARTH_DRAGON.get(), TechniqueRenderer::new);
            event.registerEntityRenderer(ModEntities.WATER_DRAGON.get(), TechniqueRenderer::new);
            event.registerEntityRenderer(ModEntities.ENMA_STAFF.get(), TechniqueRenderer::new);
            event.registerEntityRenderer(ModEntities.ADAMANTINE_CAGE.get(), TechniqueRenderer::new);
            event.registerEntityRenderer(ModEntities.ELECTRIFIED_PUDDLE.get(), TechniqueRenderer::new);
        }
    }

    @Mod.EventBusSubscriber(modid = HiruzenCageFireMod.MOD_ID, value = Dist.CLIENT)
    public static class ForgeBusClientEvents {
        @SubscribeEvent
        public static void onClientTick(TickEvent.ClientTickEvent event) {
            if (event.phase != TickEvent.Phase.END) {
                return;
            }
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.screen != null) {
                return;
            }
            while (ModKeyBindings.SKILL_Z.consumeClick()) {
                ModNetwork.sendToServer(new CastSkillC2SPacket(CastSkillC2SPacket.Slot.Z));
            }
            while (ModKeyBindings.SKILL_X.consumeClick()) {
                ModNetwork.sendToServer(new CastSkillC2SPacket(CastSkillC2SPacket.Slot.X));
            }
            while (ModKeyBindings.SKILL_C.consumeClick()) {
                ModNetwork.sendToServer(new CastSkillC2SPacket(CastSkillC2SPacket.Slot.C));
            }
        }

        /**
         * 空手左键空气切换忍术形态（避免拿剑/镐挖矿打怪时误切换）。
         */
        @SubscribeEvent
        public static void onLeftClickEmpty(PlayerInteractEvent.LeftClickEmpty event) {
            if (event.getEntity().getMainHandItem().isEmpty()) {
                ModNetwork.sendToServer(new SwitchStanceC2SPacket());
            }
        }
    }
}
