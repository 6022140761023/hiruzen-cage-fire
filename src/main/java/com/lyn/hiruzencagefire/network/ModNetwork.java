package com.lyn.hiruzencagefire.network;

import com.lyn.hiruzencagefire.HiruzenCageFireMod;
import com.lyn.hiruzencagefire.capability.HiruzenCapability;
import com.lyn.hiruzencagefire.capability.HiruzenData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public class ModNetwork {
    private static final String PROTOCOL_VERSION = "3";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(HiruzenCageFireMod.MOD_ID, "main"),
            () -> PROTOCOL_VERSION,
            PROTOCOL_VERSION::equals,
            PROTOCOL_VERSION::equals
    );

    private static int packetId = 0;

    public static void register() {
        CHANNEL.messageBuilder(CastVisual.class, packetId++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(CastVisual::encode)
                .decoder(CastVisual::decode)
                .consumerMainThread(CastVisual::handle)
                .add();

        CHANNEL.messageBuilder(SwitchStanceC2SPacket.class, packetId++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(SwitchStanceC2SPacket::encode)
                .decoder(SwitchStanceC2SPacket::decode)
                .consumerMainThread(SwitchStanceC2SPacket::handle)
                .add();

        CHANNEL.messageBuilder(CastSkillC2SPacket.class, packetId++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(CastSkillC2SPacket::encode)
                .decoder(CastSkillC2SPacket::decode)
                .consumerMainThread(CastSkillC2SPacket::handle)
                .add();

        CHANNEL.messageBuilder(SyncHiruzenStateS2CPacket.class, packetId++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(SyncHiruzenStateS2CPacket::encode)
                .decoder(SyncHiruzenStateS2CPacket::decode)
                .consumerMainThread(SyncHiruzenStateS2CPacket::handle)
                .add();
    }

    public static void sendToServer(Object packet) {
        CHANNEL.sendToServer(packet);
    }

    public static void syncToPlayer(ServerPlayer player, HiruzenData data) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new SyncHiruzenStateS2CPacket(
                data.isEnabled(),
                data.getStance(),
                data.getZCooldown(),
                data.getXCooldown(),
                data.getCCooldown(),
                data.getStaffWindupTicks(),
                data.getWindmillTicks(),
                data.getComboEarthTicks(),
                data.getComboWaterTicks(),
                data.getActiveCageEntityId()
        ));
    }

    public static void syncToPlayer(ServerPlayer player) {
        player.getCapability(HiruzenCapability.HIRUZEN_DATA).ifPresent(data -> syncToPlayer(player, data));
    }
}
