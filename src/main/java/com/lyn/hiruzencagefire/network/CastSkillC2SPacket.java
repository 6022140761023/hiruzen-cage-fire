package com.lyn.hiruzencagefire.network;

import com.lyn.hiruzencagefire.skill.HiruzenSkillManager;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class CastSkillC2SPacket {
    public enum Slot {
        Z, X, C
    }

    private final Slot slot;

    public CastSkillC2SPacket(Slot slot) {
        this.slot = slot;
    }

    public static void encode(CastSkillC2SPacket msg, FriendlyByteBuf buf) {
        buf.writeEnum(msg.slot);
    }

    public static CastSkillC2SPacket decode(FriendlyByteBuf buf) {
        return new CastSkillC2SPacket(buf.readEnum(Slot.class));
    }

    public static void handle(CastSkillC2SPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ServerPlayer player = ctx.getSender();
        if (player != null) {
            HiruzenSkillManager.castSkill(player, msg.slot);
        }
        ctx.setPacketHandled(true);
    }
}
