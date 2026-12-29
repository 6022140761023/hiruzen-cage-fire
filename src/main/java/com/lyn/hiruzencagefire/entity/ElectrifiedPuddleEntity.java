package com.lyn.hiruzencagefire.entity;

import net.minecraft.world.damagesource.DamageSource;
import com.lyn.hiruzencagefire.registry.ModEntities;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.server.level.ServerLevel;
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
 * 雷水龙弹落地后生成的带电积水区域（持续 5 秒，每 0.5 秒造成雷电伤害与减速）。
 */
public class ElectrifiedPuddleEntity extends Entity {
    public static final double RADIUS = 4.0D;
    public static final int DURATION_TICKS = 100; // 5 秒
    private static final float TICK_DAMAGE = 3.0F;

    @Nullable
    private UUID ownerUUID;

    public ElectrifiedPuddleEntity(EntityType<? extends ElectrifiedPuddleEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public ElectrifiedPuddleEntity(Level level, @Nullable UUID ownerUUID, Vec3 pos) {
        this(ModEntities.ELECTRIFIED_PUDDLE.get(), level);
        this.ownerUUID = ownerUUID;
        this.setPos(pos.x, pos.y, pos.z);
    }

    @Override
    protected void defineSynchedData() {
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level.isClientSide) {
            return;
        }
        ServerLevel serverLevel = (ServerLevel) this.level;

        if (this.tickCount % 10 == 0) {
            Entity owner = ownerUUID != null ? serverLevel.getEntity(ownerUUID) : null;
            AABB box = new AABB(getX() - RADIUS, getY() - 0.8, getZ() - RADIUS,
                    getX() + RADIUS, getY() + 2.2, getZ() + RADIUS);
            List<LivingEntity> targets = serverLevel.getEntitiesOfClass(LivingEntity.class, box,
                    e -> e.isAlive() && e != owner && !(e instanceof Player p && ownerUUID != null && p.getUUID().equals(ownerUUID)));

            for (LivingEntity target : targets) {
                if (target.position().distanceToSqr(this.position()) <= (RADIUS + 0.5) * (RADIUS + 0.5)) {
                    target.hurt(DamageSource.LIGHTNING_BOLT, TICK_DAMAGE);
                    target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 18, 1, false, true));
                    serverLevel.sendParticles(ParticleTypes.ELECTRIC_SPARK, target.getX(), target.getY() + 1.0, target.getZ(), 8, 0.3, 0.5, 0.3, 0.1);
                }
            }
            if (!targets.isEmpty()) {
                serverLevel.playSound(null, getX(), getY(), getZ(), SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 0.5F, 1.8F);
            }
        }

        if (this.tickCount >= DURATION_TICKS) {
            this.discard();
        }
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
    public Packet<?> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
