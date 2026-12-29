package com.lyn.hiruzencagefire.entity;

import com.lyn.hiruzencagefire.registry.ModEntities;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import com.lyn.hiruzencagefire.network.CastVisual;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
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
 * 水龙弹投射物实体。
 */
public class WaterDragonProjectileEntity extends Entity {
    private static final int MAX_LIFE_TICKS = 45;
    private static final float DAMAGE = 9.0F;
    private static final double HIT_RADIUS = 1.65D;

    @Nullable
    private UUID ownerUUID;

    public WaterDragonProjectileEntity(EntityType<? extends WaterDragonProjectileEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public WaterDragonProjectileEntity(Level level, LivingEntity owner, Vec3 startPos, Vec3 velocity) {
        this(ModEntities.WATER_DRAGON.get(), level);
        this.ownerUUID = owner.getUUID();
        this.setPos(startPos.x, startPos.y, startPos.z);
        this.setDeltaMovement(velocity);
    }

    @Override
    protected void defineSynchedData() {
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            return;
        }
        ServerLevel serverLevel = (ServerLevel) this.level();
        Vec3 motion = this.getDeltaMovement();
        Vec3 next = this.position().add(motion);
        this.setPos(next.x, next.y, next.z);

        serverLevel.sendParticles(ParticleTypes.SPLASH, getX(), getY(), getZ(), 3, 0.5, 0.4, 0.5, 0.12);

        Entity owner = ownerUUID != null ? serverLevel.getEntity(ownerUUID) : null;
        AABB box = this.getBoundingBox().inflate(HIT_RADIUS);
        List<LivingEntity> targets = serverLevel.getEntitiesOfClass(LivingEntity.class, box,
                e -> e.isAlive() && e != owner && !(e instanceof Player p && owner instanceof Player && p.getUUID().equals(owner.getUUID())));

        if (!targets.isEmpty()) {
            if (owner instanceof ServerPlayer caster) {
                Vec3 contact = targets.get(0).getBoundingBox().getCenter();
                CastVisual.play(caster, CastVisual.Kind.WATER_HIT, contact, contact);
            }
            for (LivingEntity target : targets) {
                if (owner instanceof Player p) {
                    target.hurt(serverLevel.damageSources().playerAttack(p), DAMAGE);
                } else {
                    target.hurt(serverLevel.damageSources().generic(), DAMAGE);
                }
                Vec3 kb = motion.normalize().scale(1.15).add(0, 0.32, 0);
                target.setDeltaMovement(target.getDeltaMovement().add(kb));
                target.hurtMarked = true;
                target.clearFire();
            }
            spawnSplash(serverLevel);
            this.discard();
            return;
        }

        if (this.tickCount >= MAX_LIFE_TICKS || !serverLevel.getBlockState(this.blockPosition()).isAir()) {
            spawnSplash(serverLevel);
            this.discard();
        }
    }

    private void spawnSplash(ServerLevel serverLevel) {
        serverLevel.sendParticles(ParticleTypes.SPLASH, getX(), getY(), getZ(), 32, 1.0, 0.7, 1.0, 0.25);
        serverLevel.sendParticles(ParticleTypes.CLOUD, getX(), getY(), getZ(), 8, 0.6, 0.4, 0.6, 0.04);
        serverLevel.playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_SPLASH, SoundSource.PLAYERS, 1.2F, 0.9F);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.hasUUID("Owner")) {
            this.ownerUUID = tag.getUUID("Owner");
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        if (this.ownerUUID != null) {
            tag.putUUID("Owner", this.ownerUUID);
        }
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
