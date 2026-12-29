package com.lyn.hiruzencagefire.command;

import com.lyn.hiruzencagefire.capability.HiruzenCapability;
import com.lyn.hiruzencagefire.network.ModNetwork;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * 方便调试的指令：
 * /hiruzen enable  —— 开启能力（默认已开启）
 * /hiruzen disable —— 关闭能力
 * /hiruzen cooldown on|off —— 只调整自己的技能冷却，默认关闭
 * /hiruzen reset   —— 重置全部冷却与组合技窗口
 */
public class HiruzenCommand {
    private static int cooldown(CommandSourceStack source, boolean enabled)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        player.getCapability(HiruzenCapability.HIRUZEN_DATA).ifPresent(data -> {
            data.setCooldownsEnabled(enabled);
            ModNetwork.syncToPlayer(player, data);
        });
        source.sendSuccess(() -> Component.literal(enabled ? "已开启忍术冷却" : "已关闭忍术冷却，可连续施法"), false);
        return 1;
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("hiruzen")
                .then(Commands.literal("enable").executes(ctx -> {
                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                    player.getCapability(HiruzenCapability.HIRUZEN_DATA).ifPresent(data -> {
                        data.setEnabled(true);
                        ModNetwork.syncToPlayer(player, data);
                    });
                    ctx.getSource().sendSuccess(() -> Component.literal("§a已开启三代目（笼子加火）能力！§r"), false);
                    return 1;
                }))
                .then(Commands.literal("disable").executes(ctx -> {
                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                    player.getCapability(HiruzenCapability.HIRUZEN_DATA).ifPresent(data -> {
                        data.casts.cancel(player);
                        data.setEnabled(false);
                        ModNetwork.syncToPlayer(player, data);
                    });
                    ctx.getSource().sendSuccess(() -> Component.literal("§e已关闭三代目（笼子加火）能力。§r"), false);
                    return 1;
                }))
                .then(Commands.literal("cooldown")
                        .then(Commands.literal("on").executes(ctx -> cooldown(ctx.getSource(), true)))
                        .then(Commands.literal("off").executes(ctx -> cooldown(ctx.getSource(), false))))
                .then(Commands.literal("reset").executes(ctx -> {
                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                    player.getCapability(HiruzenCapability.HIRUZEN_DATA).ifPresent(data -> {
                        data.casts.cancel(player);
                        data.resetCooldowns();
                        ModNetwork.syncToPlayer(player, data);
                    });
                    ctx.getSource().sendSuccess(() -> Component.literal("§b已重置全部忍术冷却。§r"), false);
                    return 1;
                }))
        );
    }
}
