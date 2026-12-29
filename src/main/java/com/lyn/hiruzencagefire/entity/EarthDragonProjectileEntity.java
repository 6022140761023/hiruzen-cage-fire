package com.lyn.hiruzencagefire.entity;

import com.lyn.hiruzencagefire.registry.ModEntities;
import net.minecraft.core.particles.BlockParticleOption;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

import javax.annotation.Nullable;
import java.util.List;
import java.util.UUID;

/**
 * 土龙弹投射物实体。
 */
public class EarthDragonProjectileEntity extends Entity {
    private static final int MAX_LIFE_TICKS = 45;
    private static final float DAMAGE = 8.0F;
    private static final double HIT_RADIUS = 1.6D;

    @Nullable
    private UUID ownerUUID;

    public EarthDragonProjectileEntity(EntityType<? extends EarthDragonProjectileEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public EarthDragonProjectileEntity(Level level, LivingEntity owner, Vec3 startPos, Vec3 velocity) {
        this(ModEntities.EARTH_DRAGON.get(), level);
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

        // 少量碎石与龙身分离。
        BlockParticleOption dirt = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.COARSE_DIRT.defaultBlockState());
        serverLevel.sendParticles(dirt, getX(), getY(), getZ(), 3, 0.45, 0.35, 0.45, 0.08);

        Entity owner = ownerUUID != null ? serverLevel.getEntity(ownerUUID) : null;
        AABB box = this.getBoundingBox().inflate(HIT_RADIUS);
        List<LivingEntity> targets = serverLevel.getEntitiesOfClass(LivingEntity.class, box,
                e -> e.isAlive() && e != owner && !(e instanceof Player p && owner instanceof Player && p.getUUID().equals(owner.getUUID())));

        if (!targets.isEmpty()) {
            if (owner instanceof ServerPlayer caster) {
                Vec3 contact = targets.get(0).getBoundingBox().getCenter();
                CastVisual.play(caster, CastVisual.Kind.EARTH_HIT, contact, contact);
            }
            for (LivingEntity target : targets) {
                if (owner instanceof Player p) {
                    target.hurt(serverLevel.damageSources().playerAttack(p), DAMAGE);
                } else {
                    target.hurt(serverLevel.damageSources().generic(), DAMAGE);
                }
                Vec3 kb = motion.normalize().scale(0.95).add(0, 0.38, 0);
                target.setDeltaMovement(target.getDeltaMovement().add(kb));
                target.hurtMarked = true;
            }
            spawnImpactEffects(serverLevel, dirt);
            this.discard();
            return;
        }

        if (this.tickCount >= MAX_LIFE_TICKS || !serverLevel.getBlockState(this.blockPosition()).isAir()) {
            spawnImpactEffects(serverLevel, dirt);
            this.discard();
        }
    }

    private void spawnImpactEffects(ServerLevel serverLevel, BlockParticleOption dirt) {
        serverLevel.sendParticles(dirt, getX(), getY(), getZ(), 24, 0.8, 0.6, 0.8, 0.16);
        serverLevel.sendParticles(ParticleTypes.EXPLOSION, getX(), getY(), getZ(), 2, 0.4, 0.4, 0.4, 0.0);
        serverLevel.playSound(null, getX(), getY(), getZ(), SoundEvents.STONE_BREAK, SoundSource.PLAYERS, 1.3F, 0.7F);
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
