package com.lyn.hiruzencagefire.entity;

import com.lyn.hiruzencagefire.capability.HiruzenCapability;
import com.lyn.hiruzencagefire.network.ModNetwork;
import com.lyn.hiruzencagefire.registry.ModEntities;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

import javax.annotation.Nullable;
import java.util.List;
import java.util.UUID;

/**
 * 金刚牢壁实体：
 * 1. 将笼内（半径 2.2，高 3.0）非施法者生物拉回并牢牢困住；
 * 2. 提供 containsEntity / getTrappedEntities 接口，供「笼子加火」触发 +40% 增伤；
 */
public class AdamantineCageEntity extends Entity {
    public static final double CAGE_RADIUS = 2.2D;
    public static final double CAGE_HEIGHT = 3.0D;
    public static final int DEFAULT_DURATION_TICKS = 120; // 6 秒

    @Nullable
    private UUID ownerUUID;
    private int durationTicks = DEFAULT_DURATION_TICKS;

    public AdamantineCageEntity(EntityType<? extends AdamantineCageEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public AdamantineCageEntity(Level level, @Nullable UUID ownerUUID, Vec3 center) {
        this(ModEntities.ADAMANTINE_CAGE.get(), level);
        this.ownerUUID = ownerUUID;
        this.setPos(center.x, center.y, center.z);
    }

    @Nullable
    public UUID getOwnerUUID() {
        return ownerUUID;
    }

    @Override
    protected void defineSynchedData() {
    }

    public AABB getTrapBox() {
        return new AABB(
                getX() - CAGE_RADIUS, getY() - 0.5, getZ() - CAGE_RADIUS,
                getX() + CAGE_RADIUS, getY() + CAGE_HEIGHT, getZ() + CAGE_RADIUS
        );
    }

    public List<LivingEntity> getTrappedEntities(ServerLevel serverLevel) {
        Entity owner = ownerUUID != null ? serverLevel.getEntity(ownerUUID) : null;
        return serverLevel.getEntitiesOfClass(LivingEntity.class, getTrapBox().inflate(0.25),
                e -> e.isAlive() && e != owner && !(e instanceof Player p && ownerUUID != null && p.getUUID().equals(ownerUUID)));
    }

    public static boolean isEntityTrappedInAnyCage(ServerLevel serverLevel, LivingEntity target) {
        AABB search = target.getBoundingBox().inflate(CAGE_RADIUS + 1.0);
        List<AdamantineCageEntity> cages = serverLevel.getEntitiesOfClass(AdamantineCageEntity.class, search, Entity::isAlive);
        for (AdamantineCageEntity cage : cages) {
            if (cage.getTrapBox().inflate(0.35).intersects(target.getBoundingBox())) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            return;
        }
        ServerLevel serverLevel = (ServerLevel) this.level();

        // 持续禁锢笼内生物
        List<LivingEntity> trapped = getTrappedEntities(serverLevel);
        double maxR = CAGE_RADIUS - 0.55;
        for (LivingEntity e : trapped) {
            double dx = e.getX() - getX();
            double dz = e.getZ() - getZ();
            double distSq = dx * dx + dz * dz;
            if (distSq > maxR * maxR || e.getY() > getY() + CAGE_HEIGHT - 0.4 || e.getY() < getY() - 0.2) {
                double dist = Math.max(Math.sqrt(distSq), 0.001);
                double nx = distSq > maxR * maxR ? getX() + dx / dist * (maxR * 0.65) : e.getX();
                double nz = distSq > maxR * maxR ? getZ() + dz / dist * (maxR * 0.65) : e.getZ();
                double ny = Math.min(Math.max(e.getY(), getY()), getY() + CAGE_HEIGHT - 0.6);
                e.teleportTo(nx, ny, nz);
            }
            e.setDeltaMovement(0, Math.min(e.getDeltaMovement().y, 0), 0);
            e.hurtMarked = true;
            e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 10, 6, false, false));
            e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 10, 0, false, false));
        }

        if (this.tickCount >= durationTicks) {
            serverLevel.sendParticles(ParticleTypes.SMOKE, getX(), getY() + 1.5, getZ(), 20, 1.4, 1.2, 1.4, 0.04);
            serverLevel.playSound(null, getX(), getY(), getZ(), SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.PLAYERS, 1.0F, 0.6F);
            clearOwnerActiveCage(serverLevel);
            this.discard();
        }
    }

    private void clearOwnerActiveCage(ServerLevel serverLevel) {
        if (ownerUUID != null) {
            Entity owner = serverLevel.getEntity(ownerUUID);
            if (owner instanceof ServerPlayer sp) {
                sp.getCapability(HiruzenCapability.HIRUZEN_DATA).ifPresent(data -> {
                    if (data.getActiveCageEntityId() == this.getId()) {
                        data.setActiveCageEntityId(-1);
                        ModNetwork.syncToPlayer(sp, data);
                    }
                });
            }
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        if (!this.level().isClientSide && this.level() instanceof ServerLevel sl) {
            clearOwnerActiveCage(sl);
        }
        super.remove(reason);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.hasUUID("Owner")) {
            this.ownerUUID = tag.getUUID("Owner");
        }
        if (tag.contains("Duration")) {
            this.durationTicks = tag.getInt("Duration");
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        if (this.ownerUUID != null) {
            tag.putUUID("Owner", this.ownerUUID);
        }
        tag.putInt("Duration", this.durationTicks);
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
