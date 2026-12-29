package com.lyn.hiruzencagefire.network;

import com.lyn.hiruzencagefire.client.HiruzenClientState;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class SyncHiruzenStateS2CPacket {
    private final boolean enabled;
    private final int stance;
    private final int zCooldown;
    private final int xCooldown;
    private final int cCooldown;
    private final int staffWindupTicks;
    private final int windmillTicks;
    private final int comboEarthTicks;
    private final int comboWaterTicks;
    private final int activeCageEntityId;

    public SyncHiruzenStateS2CPacket(boolean enabled, int stance, int zCooldown, int xCooldown, int cCooldown,
                                     int staffWindupTicks, int windmillTicks, int comboEarthTicks,
                                     int comboWaterTicks, int activeCageEntityId) {
        this.enabled = enabled;
        this.stance = stance;
        this.zCooldown = zCooldown;
        this.xCooldown = xCooldown;
        this.cCooldown = cCooldown;
        this.staffWindupTicks = staffWindupTicks;
        this.windmillTicks = windmillTicks;
        this.comboEarthTicks = comboEarthTicks;
        this.comboWaterTicks = comboWaterTicks;
        this.activeCageEntityId = activeCageEntityId;
    }

    public static void encode(SyncHiruzenStateS2CPacket msg, FriendlyByteBuf buf) {
        buf.writeBoolean(msg.enabled);
        buf.writeVarInt(msg.stance);
        buf.writeVarInt(msg.zCooldown);
        buf.writeVarInt(msg.xCooldown);
        buf.writeVarInt(msg.cCooldown);
        buf.writeVarInt(msg.staffWindupTicks);
        buf.writeVarInt(msg.windmillTicks);
        buf.writeVarInt(msg.comboEarthTicks);
        buf.writeVarInt(msg.comboWaterTicks);
        buf.writeInt(msg.activeCageEntityId);
    }

    public static SyncHiruzenStateS2CPacket decode(FriendlyByteBuf buf) {
        return new SyncHiruzenStateS2CPacket(
                buf.readBoolean(),
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readInt()
        );
    }

    public static void handle(SyncHiruzenStateS2CPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> HiruzenClientState.applySync(
                msg.enabled, msg.stance, msg.zCooldown, msg.xCooldown, msg.cCooldown,
                msg.staffWindupTicks, msg.windmillTicks, msg.comboEarthTicks,
                msg.comboWaterTicks, msg.activeCageEntityId
        ));
        ctx.setPacketHandled(true);
    }
}
