package com.lyn.hiruzencagefire.network;

import com.lyn.hiruzencagefire.skill.HiruzenSkillManager;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class SwitchStanceC2SPacket {
    public SwitchStanceC2SPacket() {
    }

    public static void encode(SwitchStanceC2SPacket msg, FriendlyByteBuf buf) {
    }

    public static SwitchStanceC2SPacket decode(FriendlyByteBuf buf) {
        return new SwitchStanceC2SPacket();
    }

    public static void handle(SwitchStanceC2SPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ServerPlayer player = ctx.getSender();
        if (player != null) {
            HiruzenSkillManager.handlePunchSwitch(player);
        }
        ctx.setPacketHandled(true);
    }
}
