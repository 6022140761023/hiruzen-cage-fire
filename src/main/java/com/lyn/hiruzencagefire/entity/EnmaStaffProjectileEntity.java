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
 * 猿魔金箍棒投射物：命中生物或落地后分裂生成 AdamantineCageEntity（金刚牢壁）。
 */
public class EnmaStaffProjectileEntity extends Entity {
    private static final int MAX_LIFE_TICKS = 35;
    private static final float HIT_DAMAGE = 6.0F;
    private static final double HIT_RADIUS = 1.4D;

    @Nullable
    private UUID ownerUUID;

    public EnmaStaffProjectileEntity(EntityType<? extends EnmaStaffProjectileEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public EnmaStaffProjectileEntity(Level level, LivingEntity owner, Vec3 startPos, Vec3 velocity) {
        this(ModEntities.ENMA_STAFF.get(), level);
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

        Entity owner = ownerUUID != null ? serverLevel.getEntity(ownerUUID) : null;
        AABB box = this.getBoundingBox().inflate(HIT_RADIUS);
        List<LivingEntity> targets = serverLevel.getEntitiesOfClass(LivingEntity.class, box,
                e -> e.isAlive() && e != owner && !(e instanceof Player p && owner instanceof Player && p.getUUID().equals(owner.getUUID())));

        if (!targets.isEmpty()) {
            LivingEntity primary = targets.get(0);
            for (LivingEntity target : targets) {
                if (owner instanceof Player p) {
                    target.hurt(serverLevel.damageSources().playerAttack(p), HIT_DAMAGE);
                } else {
                    target.hurt(serverLevel.damageSources().generic(), HIT_DAMAGE);
                }
            }
            deployCage(serverLevel, owner, primary.position());
            return;
        }

        if (this.tickCount >= MAX_LIFE_TICKS || !serverLevel.getBlockState(this.blockPosition()).isAir()) {
            deployCage(serverLevel, owner, this.position());
        }
    }

    private void deployCage(ServerLevel serverLevel, @Nullable Entity owner, Vec3 center) {
        AdamantineCageEntity cage = new AdamantineCageEntity(serverLevel, ownerUUID, center);
        serverLevel.addFreshEntity(cage);

        if (owner instanceof ServerPlayer sp) {
            sp.getCapability(HiruzenCapability.HIRUZEN_DATA).ifPresent(data -> {
                int oldId = data.getActiveCageEntityId();
                if (oldId != -1) {
                    Entity old = serverLevel.getEntity(oldId);
                    if (old instanceof AdamantineCageEntity oldCage && oldCage.isAlive()) {
                        oldCage.discard();
                    }
                }
                data.setActiveCageEntityId(cage.getId());
                ModNetwork.syncToPlayer(sp, data);
            });
        }

        serverLevel.sendParticles(ParticleTypes.EXPLOSION, center.x, center.y + 1.2, center.z, 2, 0.6, 0.6, 0.6, 0);
        serverLevel.sendParticles(ParticleTypes.END_ROD, center.x, center.y + 1.2, center.z, 24, 1.5, 1.2, 1.5, 0.08);
        serverLevel.playSound(null, center.x, center.y, center.z, SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.9F, 0.75F);
        this.discard();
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
