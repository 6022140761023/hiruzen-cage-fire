package com.lyn.hiruzencagefire.network;

import com.lyn.hiruzencagefire.client.CastScene;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;
import java.util.function.Supplier;

/** Shared clock for travel and impact. Only the server can release a burst. */
public record CastVisual(Kind kind, int caster, Vec3 origin, Vec3 target, long start, Phase phase) {
    public enum Phase { LAUNCH, IMPACT, CANCEL, CONTACT }

    public enum Kind {
        EARTH_HIT(0,14), WATER_HIT(0,14), READY(0,12), MILL(0,50), FIRE(10,26), CAGE_FIRE(12,39), MAGMA(14,84),
        GUST(10,17), BOLT(2,12), STORM(34,57), FIVE(44,89);

        public final int impact, life;
        Kind(int impact, int life) {
            this.impact = impact;
            this.life = life;
        }

        // Front of a travelling attack, measured along the cast segment.
        public double front(double age) {
            if (impact == 0) return 1;
            double t = Math.max(0, Math.min(1, age / impact));
            return switch (this) {
                case GUST -> 1 - (1-t)*(1-t);
                case BOLT -> t >= 1 ? 1 : 0;
                case MAGMA -> t*(1.35-.35*t);
                default -> t;
            };
        }
    }

    public static CastVisual play(ServerPlayer player, Kind kind, Vec3 origin, Vec3 target) {
        CastVisual cast = new CastVisual(kind, player.getId(), origin, target,
                player.level().getGameTime(), Phase.LAUNCH);
        cast.send(player);
        return cast;
    }

    public void finish(ServerPlayer player, Phase result) {
        new CastVisual(kind, caster, origin, target, start, result).send(player);
    }

    public void contact(ServerPlayer player, Vec3 at) {
        new CastVisual(kind, caster, at, at, start, Phase.CONTACT).send(player);
    }

    private void send(ServerPlayer player) {
        ModNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player), this);
    }

    private static void point(FriendlyByteBuf buf, Vec3 v) {
        buf.writeDouble(v.x).writeDouble(v.y).writeDouble(v.z);
    }

    private static Vec3 point(FriendlyByteBuf buf) {
        return new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble());
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeEnum(kind);
        buf.writeVarInt(caster);
        point(buf, origin);
        point(buf, target);
        buf.writeLong(start);
        buf.writeEnum(phase);
    }

    public static CastVisual decode(FriendlyByteBuf buf) {
        return new CastVisual(buf.readEnum(Kind.class), buf.readVarInt(), point(buf), point(buf),
                buf.readLong(), buf.readEnum(Phase.class));
    }

    public void handle(Supplier<NetworkEvent.Context> context) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> CastScene.start(this));
        context.get().setPacketHandled(true);
    }
}
