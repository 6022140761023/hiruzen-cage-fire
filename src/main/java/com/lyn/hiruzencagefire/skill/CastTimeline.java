package com.lyn.hiruzencagefire.skill;

import net.minecraft.world.damagesource.DamageSource;
import com.lyn.hiruzencagefire.entity.AdamantineCageEntity;
import com.lyn.hiruzencagefire.entity.ElectrifiedPuddleEntity;
import com.lyn.hiruzencagefire.network.CastVisual;
import com.lyn.hiruzencagefire.network.CastVisual.Kind;
import com.lyn.hiruzencagefire.network.CastVisual.Phase;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import static com.lyn.hiruzencagefire.skill.HiruzenSkillManager.*;

/** Player-owned, server-only casts. Never serialized or transferred to a respawned player. */
public final class CastTimeline {
    private final List<Attack> pending = new ArrayList<>();

    public void launch(ServerPlayer player, Kind kind, Vec3 origin, Vec3 target) {
        if (kind.impact <= 0) throw new IllegalArgumentException("Expected a timed attack");
        CastVisual cue = CastVisual.play(player, kind, origin, target);
        pending.add(new Attack(cue, player.level.dimension()));
    }

    public void cancel(ServerPlayer player) {
        for (Attack action : pending) action.cue.finish(player, Phase.CANCEL);
        pending.clear();
    }

    public void tick(ServerPlayer player, boolean enabled) {
        if (pending.isEmpty()) return;
        if (!enabled || !player.isAlive() || player.isSpectator()) {
            cancel(player);
            return;
        }
        for (int i = pending.size()-1; i >= 0; --i) {
            Attack attack = pending.get(i);
            if (attack.dimension != player.level.dimension()) {
                pending.remove(i);
                continue;
            }
            if (attack.advance(player)) pending.remove(i);
        }
    }

    private static final class Attack {
        final CastVisual cue;
        final ResourceKey<Level> dimension;
        final Set<UUID> hit = new HashSet<>();
        final Vec3 direction;
        final double length;
        int lastAge;

        Attack(CastVisual cue, ResourceKey<Level> dimension) {
            this.cue = cue;
            this.dimension = dimension;
            Vec3 delta = cue.target().subtract(cue.origin());
            direction = delta.normalize();
            length = delta.length();
        }

        boolean advance(ServerPlayer player) {
            ServerLevel level = ((ServerLevel) player.level);
            Kind kind = cue.kind();
            int age = (int)Math.min(kind.impact, level.getGameTime() - cue.start());
            if (age <= lastAge) return false;
            boolean impact = age == kind.impact;
            if (impact) cue.finish(player, Phase.IMPACT);
            switch (kind) {
                case STORM, FIVE -> {
                    if (impact) burst(player, level);
                }
                case GUST -> wave(player, level, age);
                case BOLT, FIRE, CAGE_FIRE, MAGMA -> {
                    if (kind != Kind.BOLT || impact) sweep(player, level, age);
                }
                default -> throw new IllegalStateException("Unexpected attack " + kind);
            }
            lastAge = age;
            if (impact) impactSound(level);
            return impact;
        }

        private void sweep(ServerPlayer player, ServerLevel level, int age) {
            Kind kind = cue.kind();
            double halfWidth = switch (kind) {
                case MAGMA -> 3.5; // 1.3.5: 土龙炎流横向判定加宽至 ±3.5 格（约 7 格总宽，原为 ±2.0 格）
                case BOLT -> 1.3;
                default -> 1.6;
            };
            double from = kind.front(lastAge)*length, to = kind.front(age)*length;
            Vec3 a = cue.origin().add(direction.scale(from));
            Vec3 b = cue.origin().add(direction.scale(to));
            AABB volume = new AABB(a,b).inflate(halfWidth, kind==Kind.MAGMA ? 1.8 : halfWidth, halfWidth);
            boolean cage = kind == Kind.CAGE_FIRE;
            boolean finalStep = age == kind.impact;
            for (LivingEntity target : targets(level, volume, player)) {
                if (cage && insideCage(target)) continue;
                // Use the target's current projection. Broad-phase padding must not
                // advance the hit by an entire attack radius along the travel axis.
                double at = target.getBoundingBox().getCenter().subtract(cue.origin()).dot(direction);
                if ((at < from && lastAge > 0) || (at > to && !finalStep)) continue;
                hitLine(player, level, target);
            }
            if (cage && finalStep) {
                AABB box = new AABB(cue.target(),cue.target()).inflate(2.45,2,2.45);
                for (LivingEntity target : targets(level,box,player)) {
                    if (insideCage(target)) hitLine(player,level,target);
                }
            }
        }

        private boolean insideCage(LivingEntity target) {
            Vec3 mid = cue.target();
            return target.getBoundingBox().intersects(new AABB(mid.x-2.45,mid.y-1.95,mid.z-2.45,
                    mid.x+2.45,mid.y+2.05,mid.z+2.45));
        }

        private void hitLine(ServerPlayer player, ServerLevel level, LivingEntity target) {
            if (!hit.add(target.getUUID())) return;
            boolean trapped = AdamantineCageEntity.isEntityTrappedInAnyCage(level,target);
            switch (cue.kind()) {
                case BOLT -> {
                    target.hurt(DamageSource.LIGHTNING_BOLT,10);
                    level.sendParticles(ParticleTypes.ELECTRIC_SPARK,target.getX(),target.getY()+1,target.getZ(),12,.4,.6,.4,.12);
                }
                case MAGMA -> {
                    target.hurt(DamageSource.playerAttack(player),trapped?26:20);
                    target.setSecondsOnFire(7);
                    target.setDeltaMovement(target.getDeltaMovement().add(direction.scale(.8)).add(0,.42,0));
                    target.hurtMarked = true;
                }
                default -> {
                    float damage = FIRE_DRAGON_BASE_DAMAGE*(trapped ? CAGE_FIRE_BONUS_MULTIPLIER : 1);
                    target.hurt(DamageSource.playerAttack(player),damage);
                    target.setSecondsOnFire(trapped ? 8 : 5);
                    if (trapped) player.displayClientMessage(Component.literal("§6笼子加火  §e+40%"),true);
                }
            }
            if (hit.size() <= 8) cue.contact(player,target.getBoundingBox().getCenter());
        }

        private void wave(ServerPlayer player, ServerLevel level, int age) {
            double radius = 7 * Kind.GUST.front(age);
            Vec3 o = cue.origin();
            AABB box = new AABB(o,o.add(0,1.8,0)).inflate(radius,3.5,radius);
            for (LivingEntity target : targets(level,box,player)) {
                Vec3 away = target.position().subtract(o);
                double dist = away.horizontalDistance();
                if (dist > radius || dist < 7 * Kind.GUST.front(lastAge)) continue;
                if (!hit.add(target.getUUID())) continue;
                if (away.lengthSqr() < .0001) away = player.getLookAngle();
                target.setDeltaMovement(away.normalize().scale(.95).add(0,.92,0));
                target.hurtMarked = true;
                target.hurt(DamageSource.playerAttack(player),6);
                if (hit.size() <= 8) cue.contact(player,target.getBoundingBox().getCenter());
            }
        }

        private void burst(ServerPlayer player, ServerLevel level) {
            Vec3 p = cue.target();
            if (cue.kind()==Kind.STORM) {
                level.addFreshEntity(new ElectrifiedPuddleEntity(level,player.getUUID(),p));
                AABB box = new AABB(p,p.add(0,2,0)).inflate(4.5,1.5,4.5);
                for (LivingEntity t : targets(level,box,player)) t.hurt(DamageSource.LIGHTNING_BOLT,14);
            } else {
                AABB box = new AABB(p,p.add(0,1,0)).inflate(7.5,3.5,7.5);
                for (LivingEntity t : targets(level,box,player)) {
                    Vec3 away = t.position().subtract(p);
                    if (away.lengthSqr() > 7.5*7.5) continue;
                    t.hurt(DamageSource.playerAttack(player),32);
                    t.setSecondsOnFire(8);
                    if (away.lengthSqr()<.0001) away = new Vec3(0,1,0);
                    t.setDeltaMovement(away.normalize().scale(1.1).add(0,.65,0));
                    t.hurtMarked = true;
                }
            }
        }

        private List<LivingEntity> targets(ServerLevel level,AABB box,ServerPlayer owner) {
            return level.getEntitiesOfClass(LivingEntity.class,box,
                    e -> e != owner && e.isAlive() && !e.isSpectator() && !hit.contains(e.getUUID()));
        }

        private void impactSound(ServerLevel level) {
            Vec3 p = cue.kind()==Kind.GUST ? cue.origin() : cue.target();
            var sound = switch (cue.kind()) {
                case BOLT -> SoundEvents.LIGHTNING_BOLT_THUNDER;
                case STORM -> SoundEvents.LIGHTNING_BOLT_IMPACT;
                case MAGMA -> SoundEvents.DRAGON_FIREBALL_EXPLODE;
                case GUST -> SoundEvents.ENDER_DRAGON_FLAP;
                default -> SoundEvents.GENERIC_EXPLODE;
            };
            level.playSound(null,p.x,p.y,p.z,sound,SoundSource.PLAYERS,
                    cue.kind()==Kind.FIVE ? 2f : 1.1f, cue.kind()==Kind.FIVE ? .65f : 1f);
        }
    }
}
