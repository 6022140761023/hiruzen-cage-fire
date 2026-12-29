package com.lyn.hiruzencagefire.skill;

import net.minecraft.world.damagesource.DamageSource;
import com.lyn.hiruzencagefire.capability.HiruzenCapability;
import com.lyn.hiruzencagefire.capability.HiruzenData;
import com.lyn.hiruzencagefire.entity.AdamantineCageEntity;
import com.lyn.hiruzencagefire.entity.EarthDragonProjectileEntity;
import com.lyn.hiruzencagefire.entity.EnmaStaffProjectileEntity;
import com.lyn.hiruzencagefire.entity.WaterDragonProjectileEntity;
import com.lyn.hiruzencagefire.network.CastSkillC2SPacket;
import com.lyn.hiruzencagefire.network.ModNetwork;
import com.lyn.hiruzencagefire.network.CastVisual;
import com.lyn.hiruzencagefire.network.CastVisual.Kind;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.List;

/**
 * 三代目（笼子 + 火）核心技能逻辑层。
 * 数值与触发规则严格对应 BV1ERUDzEEJw 演示：
 * - 普通火龙炎弹：15.84 伤害
 * - 笼子加火（目标处于金刚牢壁中）：22.18 伤害（+40%）
 * - 金箍棒“未脱手”按 X -> 大风车（旋转吸附持续伤害）
 * - 金箍棒“脱手成笼”后按 X -> 笼子加火（沿准星方向喷射，不锁定牢笼坐标，笼内目标仍 +40%）
 * - 土龙弹后按 X -> 土龙炎流
 * - 水龙弹后按 X -> 雷水龙弹（落地带电积水）
 * - C 键 -> 五遁大连弹之术（4 影分身 + 本体五属性汇聚爆炸）
 */
public class HiruzenSkillManager {
    public static final float FIRE_DRAGON_BASE_DAMAGE = 15.84F;
    public static final float CAGE_FIRE_BONUS_MULTIPLIER = 1.40F; // -> 22.176 ≈ 22.18

    public static final int CD_Z_DEFAULT = 70;     // 3.5s
    public static final int CD_X_DEFAULT = 60;     // 3.0s
    public static final int CD_X_COMBO = 90;       // 4.5s
    public static final int CD_C_ULTIMATE = 300;   // 15.0s
    public static final int STAFF_WINDUP_TICKS = 4; // 0.2s 未脱手窗口（1.3.3 由 0.6s 缩短，加快脱手成笼）
    public static final int WINDMILL_DURATION = 50;  // 2.5s 大风车持续
    public static final int COMBO_WINDOW_TICKS = 40; // 2.0s 组合技衔接窗口

    public static void handlePunchSwitch(ServerPlayer player) {
        player.getCapability(HiruzenCapability.HIRUZEN_DATA).ifPresent(data -> {
            if (!data.isEnabled()) {
                return;
            }
            if (player.tickCount - data.getLastPunchSwitchTick() < 5) {
                return;
            }
            data.setLastPunchSwitchTick(player.tickCount);
            data.cycleStance();

            String stanceName = switch (data.getStance()) {
                case HiruzenData.STANCE_EARTH_FIRE -> "§6[土 · 火]§r 土龙弹 / 火龙炎弹";
                case HiruzenData.STANCE_ENMA_WIND -> "§e[猿魔 · 风]§r 金箍棒·牢壁 / 风遁";
                default -> "§b[水 · 雷]§r 水龙弹 / 雷遁";
            };
            player.displayClientMessage(Component.literal("切换忍术形态 → " + stanceName), true);
            player.level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.UI_BUTTON_CLICK, SoundSource.PLAYERS, 0.65F, 1.25F);
            ModNetwork.syncToPlayer(player, data);
        });
    }

    public static void castSkill(ServerPlayer player, CastSkillC2SPacket.Slot slot) {
        player.getCapability(HiruzenCapability.HIRUZEN_DATA).ifPresent(data -> {
            if (!data.isEnabled()) {
                player.displayClientMessage(Component.literal("§c能力已禁用，使用 /hiruzen enable 重新开启§r"), true);
                return;
            }
            ServerLevel level = ((ServerLevel) player.level);
            switch (slot) {
                case Z -> handleCastZ(player, level, data);
                case X -> handleCastX(player, level, data);
                case C -> handleCastC(player, level, data);
            }
            ModNetwork.syncToPlayer(player, data);
        });
    }

    public static void tickPlayer(ServerPlayer player) {
        player.getCapability(HiruzenCapability.HIRUZEN_DATA).ifPresent(data -> {
            ServerLevel level = ((ServerLevel) player.level);

            data.casts.tick(player, data.isEnabled());
            if (data.getZCooldown() > 0) data.setZCooldown(data.getZCooldown() - 1);
            if (data.getXCooldown() > 0) data.setXCooldown(data.getXCooldown() - 1);
            if (data.getCCooldown() > 0) data.setCCooldown(data.getCCooldown() - 1);
            if (data.getComboEarthTicks() > 0) data.setComboEarthTicks(data.getComboEarthTicks() - 1);
            if (data.getComboWaterTicks() > 0) data.setComboWaterTicks(data.getComboWaterTicks() - 1);

            // 验证当前记录的金刚牢壁是否依然存活
            if (data.getActiveCageEntityId() != -1) {
                Entity cage = level.getEntity(data.getActiveCageEntityId());
                if (!(cage instanceof AdamantineCageEntity) || !cage.isAlive()) {
                    data.setActiveCageEntityId(-1);
                }
            }

            // 猿魔金箍棒“未脱手”窗口：结束时自动甩出金箍棒
            if (data.getStaffWindupTicks() > 0) {
                int remaining = data.getStaffWindupTicks() - 1;
                data.setStaffWindupTicks(remaining);
                if (remaining == 0) {
                    launchEnmaStaff(player, level);
                }
            }

            // 大风车旋转吸附持续 tick
            if (data.getWindmillTicks() > 0) {
                int remaining = data.getWindmillTicks() - 1;
                data.setWindmillTicks(remaining);
                tickWindmill(player, level, remaining);
            }

            // 仅在状态变化时，或每 10 tick 定时同步一次（避免带宽浪费）
            if (data.consumeDirty() && (player.tickCount % 2 == 0 || data.getZCooldown() == 0 || data.getXCooldown() == 0 || data.getCCooldown() == 0)) {
                ModNetwork.syncToPlayer(player, data);
            } else if (player.tickCount % 10 == 0 && (data.getZCooldown() > 0 || data.getXCooldown() > 0 || data.getCCooldown() > 0)) {
                ModNetwork.syncToPlayer(player, data);
            }
        });
    }

    private static void handleCastZ(ServerPlayer player, ServerLevel level, HiruzenData data) {
        if (data.getZCooldown() > 0) {
            return;
        }
        switch (data.getStance()) {
            case HiruzenData.STANCE_EARTH_FIRE -> {
                Vec3 start = player.getEyePosition().add(player.getLookAngle().scale(1.2)).subtract(0, 0.25, 0);
                Vec3 vel = player.getLookAngle().normalize().scale(1.15);
                level.addFreshEntity(new EarthDragonProjectileEntity(level, player, start, vel));
                level.playSound(null, player.getX(), player.getY(), player.getZ(),
                        SoundEvents.RAVAGER_ROAR, SoundSource.PLAYERS, 0.7F, 0.85F);
                data.setComboEarthTicks(COMBO_WINDOW_TICKS);
                data.setZCooldown(CD_Z_DEFAULT);
                player.displayClientMessage(Component.literal("§6土遁·土龙弹！§r (再按 X 释放土龙炎流)"), true);
            }
            case HiruzenData.STANCE_ENMA_WIND -> {
                // 先进入“未脱手”蓄力态，STAFF_WINDUP_TICKS 内按 X 可变招大风车，否则甩出变金刚牢壁
                // 连按 Z 时先甩出上一根，避免反复刷新蓄力导致一直无法脱手。
                if (data.getStaffWindupTicks() > 0) launchEnmaStaff(player, level);
                data.setStaffWindupTicks(STAFF_WINDUP_TICKS);
                CastVisual.play(player, Kind.READY, player.position(), player.getLookAngle());
                data.setZCooldown(CD_Z_DEFAULT + 20);
                level.playSound(null, player.getX(), player.getY(), player.getZ(),
                        SoundEvents.TRIDENT_RIPTIDE_1, SoundSource.PLAYERS, 0.9F, 1.1F);
                player.displayClientMessage(Component.literal("§e通灵·猿魔金箍棒！§r (0.2秒内按 X 变招大风车)"), true);
            }
            case HiruzenData.STANCE_WATER_LIGHT -> {
                Vec3 start = player.getEyePosition().add(player.getLookAngle().scale(1.2)).subtract(0, 0.2, 0);
                Vec3 vel = player.getLookAngle().normalize().scale(1.2);
                level.addFreshEntity(new WaterDragonProjectileEntity(level, player, start, vel));
                level.playSound(null, player.getX(), player.getY(), player.getZ(),
                        SoundEvents.GENERIC_SPLASH, SoundSource.PLAYERS, 1.0F, 0.85F);
                data.setComboWaterTicks(COMBO_WINDOW_TICKS);
                data.setZCooldown(CD_Z_DEFAULT);
                player.displayClientMessage(Component.literal("§b水遁·水龙弹！§r (再按 X 释放雷水龙弹)"), true);
            }
        }
    }

    private static void handleCastX(ServerPlayer player, ServerLevel level, HiruzenData data) {
        if (data.getXCooldown() > 0) {
            return;
        }
        // 特判 1：金箍棒“未脱手”期间按 X -> 强制触发「大风车」
        if (data.getStaffWindupTicks() > 0) {
            data.setStaffWindupTicks(0);
            data.setWindmillTicks(WINDMILL_DURATION);
            CastVisual.play(player, Kind.MILL, player.position(), player.getLookAngle());
            data.setXCooldown(CD_X_COMBO);
            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.TRIDENT_THROW, SoundSource.PLAYERS, 1.1F, 0.7F);
            player.displayClientMessage(Component.literal("§e组合技·大风车！§r"), true);
            return;
        }

        switch (data.getStance()) {
            case HiruzenData.STANCE_EARTH_FIRE -> {
                if (data.getComboEarthTicks() > 0) {
                    data.setComboEarthTicks(0);
                    castEarthFireStream(player, level);
                    data.setXCooldown(CD_X_COMBO);
                } else {
                    castFireDragonFlame(player, level, findActiveCage(level, data, player));
                    data.setXCooldown(CD_X_DEFAULT);
                }
            }
            case HiruzenData.STANCE_ENMA_WIND -> {
                // 特判 2：金箍棒已脱手形成金刚牢壁后按 X -> 触发「笼子加火」（1.3.3 起沿准星喷射，不再锁定笼子坐标）
                AdamantineCageEntity activeCage = findActiveCage(level, data, player);
                if (activeCage != null) {
                    castCageFireAimed(player, level);
                    data.setXCooldown(CD_X_DEFAULT);
                } else {
                    castWindRelease(player, level);
                    data.setXCooldown(CD_X_DEFAULT);
                }
            }
            case HiruzenData.STANCE_WATER_LIGHT -> {
                if (data.getComboWaterTicks() > 0) {
                    data.setComboWaterTicks(0);
                    castThunderWaterDragon(player, level);
                    data.setXCooldown(CD_X_COMBO);
                } else {
                    castLightningRelease(player, level);
                    data.setXCooldown(CD_X_DEFAULT);
                }
            }
        }
    }

    private static void handleCastC(ServerPlayer player, ServerLevel level, HiruzenData data) {
        if (data.getCCooldown() > 0) {
            return;
        }
        data.setCCooldown(CD_C_ULTIMATE);
        castFiveElementsUltimate(player, level);
    }

    private static void launchEnmaStaff(ServerPlayer player, ServerLevel level) {
        Vec3 start = player.getEyePosition().add(player.getLookAngle().scale(1.1)).subtract(0, 0.2, 0);
        Vec3 vel = player.getLookAngle().normalize().scale(1.35);
        level.addFreshEntity(new EnmaStaffProjectileEntity(level, player, start, vel));
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.TRIDENT_THROW, SoundSource.PLAYERS, 1.2F, 0.9F);
    }

    private static void tickWindmill(ServerPlayer player, ServerLevel level, int remaining) {
        Vec3 look = player.getLookAngle().normalize();
        Vec3 center = player.getEyePosition().add(look.scale(2.8)).subtract(0, 0.5, 0);

        // 持续将前方 8 格内敌人吸附向身前
        AABB pullBox = new AABB(center.x - 8, center.y - 3, center.z - 8, center.x + 8, center.y + 3.5, center.z + 8);
        List<LivingEntity> targets = level.getEntitiesOfClass(LivingEntity.class, pullBox,
                e -> e.isAlive() && e != player);
        for (LivingEntity target : targets) {
            Vec3 toCenter = center.subtract(target.position());
            double dist = toCenter.length();
            if (dist > 0.6 && dist <= 8.5) {
                Vec3 pull = toCenter.normalize().scale(0.32);
                target.setDeltaMovement(target.getDeltaMovement().scale(0.6).add(pull));
                target.hurtMarked = true;
            }
            if (remaining % 5 == 0 && dist <= 4.6) {
                if (target.hurt(DamageSource.playerAttack(player), 3.0F)) {
                    level.sendParticles(ParticleTypes.SWEEP_ATTACK,target.getX(),target.getY()+1,target.getZ(),1,0,0,0,0);
                }
            }
        }
        if (remaining % 5 == 0) {
            level.playSound(null, center.x, center.y, center.z, SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.85F, 1.35F);
        }
    }

    @Nullable
    private static AdamantineCageEntity findActiveCage(ServerLevel level, HiruzenData data, ServerPlayer player) {
        int id = data.getActiveCageEntityId();
        if (id != -1) {
            Entity e = level.getEntity(id);
            if (e instanceof AdamantineCageEntity cage && cage.isAlive() && cage.distanceToSqr(player) <= 32.0 * 32.0) {
                return cage;
            }
        }
        return null;
    }

    private static void castCageFireAimed(ServerPlayer player, ServerLevel level) {
        Vec3 origin = player.getEyePosition().subtract(0, .25, 0);
        Vec3 target = raycastTarget(player, level, 32.0);
        launch(player, Kind.CAGE_FIRE, origin, target, "§6火遁·火龙炎弹");
        level.playSound(null, origin.x, origin.y, origin.z, SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, .85f, .78f);
    }

    private static void castFireDragonFlame(ServerPlayer player, ServerLevel level, @Nullable AdamantineCageEntity cage) {
        Vec3 origin = player.getEyePosition().subtract(0,.25,0);
        Vec3 target = cage == null ? origin.add(player.getLookAngle().scale(14)) : cage.position().add(0,1.2,0);
        launch(player, cage == null ? Kind.FIRE : Kind.CAGE_FIRE, origin, target, "§6火遁·火龙炎弹");
        level.playSound(null,origin.x,origin.y,origin.z,SoundEvents.BLAZE_SHOOT,SoundSource.PLAYERS,.85f,.78f);
    }

    private static void castEarthFireStream(ServerPlayer player, ServerLevel level) {
        Vec3 origin = player.getEyePosition().subtract(0,.35,0);
        launch(player, Kind.MAGMA, origin, origin.add(player.getLookAngle().scale(16)), "§c§l组合技·土龙炎流");
    }

    private static void castWindRelease(ServerPlayer player, ServerLevel level) {
        launch(player, Kind.GUST, player.position(), player.position(), "§f风遁·突破");
    }

    private static void castLightningRelease(ServerPlayer player, ServerLevel level) {
        Vec3 origin = player.getEyePosition().subtract(0,.15,0);
        launch(player, Kind.BOLT, origin, origin.add(player.getLookAngle().scale(14)), "§b雷遁·雷击");
    }

    private static void castThunderWaterDragon(ServerPlayer player, ServerLevel level) {
        launch(player, Kind.STORM, player.position(), raycastTarget(player,level,18), "§b§l组合技·雷水龙弹");
        level.playSound(null,player.getX(),player.getY(),player.getZ(),SoundEvents.TRIDENT_RIPTIDE_2,SoundSource.PLAYERS,.85f,.72f);
    }

    private static void castFiveElementsUltimate(ServerPlayer player, ServerLevel level) {
        launch(player, Kind.FIVE, player.position(), raycastTarget(player,level,20).add(0,.6,0), "§6§l奥义·五遁大连弹之术");
        level.playSound(null,player.getX(),player.getY(),player.getZ(),SoundEvents.ILLUSIONER_MIRROR_MOVE,SoundSource.PLAYERS,1f,.75f);
    }

    private static void launch(ServerPlayer player, Kind kind, Vec3 origin, Vec3 target, String title) {
        player.getCapability(HiruzenCapability.HIRUZEN_DATA).ifPresent(data -> {
            data.casts.launch(player,kind,origin,target);
            player.displayClientMessage(Component.literal(title),true);
        });
    }

    // Lock a point at cast time. Victims are selected only when the attack arrives.
    private static Vec3 raycastTarget(ServerPlayer player, ServerLevel level, double range) {
        Vec3 start = player.getEyePosition();
        Vec3 end = start.add(player.getLookAngle().scale(range));
        Vec3 point = level.clip(new ClipContext(start,end,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,player)).getLocation();
        var direct = ProjectileUtil.getEntityHitResult(level,player,start,point,new AABB(start,point).inflate(.6),
                e -> e != player && e instanceof LivingEntity && e.isAlive() && !e.isSpectator());
        if (direct != null) return direct.getEntity().position();
        var floor = level.clip(new ClipContext(point.add(0,.05,0),point.add(0,-4,0),
                ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,player));
        return floor.getType()==HitResult.Type.MISS ? point : floor.getLocation();
    }
}
