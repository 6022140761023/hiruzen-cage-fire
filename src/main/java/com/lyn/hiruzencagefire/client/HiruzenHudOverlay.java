package com.lyn.hiruzencagefire.client;

import com.lyn.hiruzencagefire.entity.AdamantineCageEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiComponent;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;

import static com.lyn.hiruzencagefire.client.HiruzenClientState.*;
import static com.lyn.hiruzencagefire.capability.HiruzenData.*;

public final class HiruzenHudOverlay {
    private static final ResourceLocation ATLAS = new ResourceLocation("hiruzencagefire", "textures/fx/skills.png");
    private static final String[] NAMES = {"土龙弹","火龙炎弹","金刚牢壁","风遁","水龙弹","雷遁","五遁","大风车","土龙炎流","雷水龙弹","笼子加火"};

    public static final IGuiOverlay HUD_OVERLAY = (gui, pose, partial, width, height) -> {
        Minecraft mc = Minecraft.getInstance();
        if (!enabled || mc.player == null || mc.options.hideGui || mc.player.isSpectator()) return;
        int z = stance * 2, x = z + 1;
        int window = 0;
        if (staffWindupTicks > 0) { x = 7; window = staffWindupTicks * 40 / com.lyn.hiruzencagefire.skill.HiruzenSkillManager.STAFF_WINDUP_TICKS; }
        else if (stance == STANCE_EARTH_FIRE && comboEarthTicks > 0) { x = 8; window = comboEarthTicks; }
        else if (stance == STANCE_WATER_LIGHT && comboWaterTicks > 0) { x = 9; window = comboWaterTicks; }
        else if (stance != STANCE_WATER_LIGHT && mc.level.getEntity(activeCageEntityId) instanceof AdamantineCageEntity cage
                && cage.distanceToSqr(mc.player) <= 1024) { x = 10; }
        int left = width / 2 - 91 - (mc.player.getOffhandItem().isEmpty() ? 0 : 30);
        boolean compact = left < 87;
        int px = compact ? 5 : left - 83, py = height - (compact ? 78 : 29);
        slot(pose, mc.font, px, py, ModKeyBindings.SKILL_Z, z, zCooldown, false);
        slot(pose, mc.font, px + 26, py, ModKeyBindings.SKILL_X, x, xCooldown, x >= 7 && xCooldown == 0);
        slot(pose, mc.font, px + 52, py, ModKeyBindings.SKILL_C, 6, cCooldown, false);
        if (x >= 7 && xCooldown == 0) {
            String name = NAMES[x];
            int w = mc.font.width(name) + 8;
            GuiComponent.fill(pose, px + 38 - w / 2, py - 16, px + 38 + w / 2, py - 3, 0xdd160f19);
            mc.font.draw(pose, name, px + 42 - w / 2, py - 14, 0xfff3c5);
            if (window > 0) GuiComponent.fill(pose, px + 38 - w / 2, py - 4, px + 38 - w / 2 + w * window / 40, py - 3, 0xffffc356);
        }
    };

    private static void slot(PoseStack pose, Font font, int x, int y, KeyMapping key, int icon, int cd, boolean combo) {
        if (combo) GuiComponent.fill(pose, x - 1, y - 1, x + 25, y + 25, 0xffffdb63);
        RenderSystem.enableBlend();
        RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
                GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0, ATLAS);
        GuiComponent.blit(pose, x, y, 0, icon * 32f, 0f, 24, 24, 352, 32);
        if (cd > 0) {
            GuiComponent.fill(pose, x + 2, y + 2, x + 22, y + 22, 0xc0090917);
            int t = (cd + 1) / 2;
            String text = t >= 100 ? Integer.toString((t + 9) / 10) : t / 10 + "." + t % 10;
            font.draw(pose, text, x + 12 - font.width(text) / 2, y + 7, 0xfff0c9);
        }
        String label = key.getTranslatedKeyMessage().getString();
        if (font.width(label) > 24) label = font.plainSubstrByWidth(label, 22);
        pose.pushPose();
        pose.translate(x + 1, y + 18, 0);
        pose.scale(.75f, .75f, 1f);
        GuiComponent.fill(pose, -1, -1, font.width(label) + 3, 9, combo ? 0xffffd659 : 0xfff8e7c0);
        font.draw(pose, label, 1, 1, 0x20172c);
        pose.popPose();
    }
}
