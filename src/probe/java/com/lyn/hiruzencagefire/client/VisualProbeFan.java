package com.lyn.hiruzencagefire.client;

import com.lyn.hiruzencagefire.capability.HiruzenCapability;
import com.lyn.hiruzencagefire.entity.*;
import com.lyn.hiruzencagefire.network.CastSkillC2SPacket;
import com.lyn.hiruzencagefire.network.ModNetwork;
import com.lyn.hiruzencagefire.skill.HiruzenSkillManager;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Marker;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.minecraft.world.level.levelgen.flat.FlatLevelGeneratorSettings;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

import java.util.Locale;

/** Showcase recorder for the MAGMA (土龙炎流) fire tornado. Only runs with -Dprobe.mode=fan. */
@Mod.EventBusSubscriber(modid="hiruzencagefire", value=Dist.CLIENT)
public class VisualProbeFan {
    private static void forceUnpause(Minecraft mc) {
        if (mc.screen != null) mc.setScreen(null);
        try {
            var of = Minecraft.class.getDeclaredField("overlay");
            of.setAccessible(true);
            if (of.get(mc) != null) of.set(mc, null);
            var pf = Minecraft.class.getDeclaredField("pause");
            pf.setAccessible(true);
            pf.setBoolean(mc, false);
        } catch (Throwable ignored) {}
    }
    static boolean launched;
    static int ticks, seq, lastCapTick = -1;
    static Marker marker;
    static Vec3 camPos = Vec3.ZERO, camTarget = Vec3.ZERO;
    static long startGameTime;

    static boolean enabled() {
        return "fan".equals(System.getProperty("probe.mode", "default"));
    }

    private static IronGolem dummy(ServerLevel w, Vec3 pos, String tag) {
        IronGolem mob = EntityType.IRON_GOLEM.create(w);
        mob.setNoAi(true);
        mob.setCustomName(Component.literal("TORN_" + tag));
        mob.setCustomNameVisible(false);
        mob.setPos(pos.x, pos.y, pos.z);
        w.addFreshEntity(mob);
        return mob;
    }

    @SubscribeEvent public static void hit(LivingDamageEvent event) {
        if (event.getEntity().level.isClientSide) return;
        Component name = event.getEntity().getCustomName();
        if (name == null || !name.getString().startsWith("TORN_")) return;
        System.out.println("TORNADO damage tag=" + name.getString().substring(5)
                + " age=" + (event.getEntity().level.getGameTime() - startGameTime)
                + " hpLoss=" + String.format(Locale.ROOT, "%.3f", event.getAmount())
                + " src=" + event.getSource().getMsgId());
    }

    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !enabled()) return;
        Minecraft mc = Minecraft.getInstance();
        if (!launched && mc.screen instanceof TitleScreen && mc.getOverlay() == null) {
            launched = true;
            mc.options.pauseOnLostFocus=false;mc.options.save();
            GLFW.glfwHideWindow(mc.getWindow().getWindow());
            mc.options.setSoundCategoryVolume(SoundSource.MASTER, 0.0f);
            mc.options.save();
            var ra=net.minecraft.core.RegistryAccess.BUILTIN.get();
            var settings=new LevelSettings("FXTornado",GameType.CREATIVE,false,Difficulty.PEACEFUL,true,new GameRules(),net.minecraft.world.level.DataPackConfig.DEFAULT);
            var flat=new net.minecraft.world.level.levelgen.FlatLevelSource(ra.registryOrThrow(net.minecraft.core.Registry.STRUCTURE_SET_REGISTRY),FlatLevelGeneratorSettings.getDefault(ra.registryOrThrow(net.minecraft.core.Registry.BIOME_REGISTRY),ra.registryOrThrow(net.minecraft.core.Registry.STRUCTURE_SET_REGISTRY)));
            var emptyStems=new net.minecraft.core.MappedRegistry<net.minecraft.world.level.dimension.LevelStem>(net.minecraft.core.Registry.LEVEL_STEM_REGISTRY,com.mojang.serialization.Lifecycle.stable(),null);
            var stems=net.minecraft.world.level.levelgen.WorldGenSettings.withOverworld(emptyStems,ra.registryOrThrow(net.minecraft.core.Registry.DIMENSION_TYPE_REGISTRY).getHolderOrThrow(net.minecraft.world.level.dimension.BuiltinDimensionTypes.OVERWORLD),flat);
            mc.createWorldOpenFlows().createFreshLevel("FXTornado-"+System.currentTimeMillis(),settings,ra,new net.minecraft.world.level.levelgen.WorldGenSettings(9823L,false,false,stems));
            return;
        }
        if (!launched || mc.level == null || mc.player == null || mc.getSingleplayerServer() == null) return;
        forceUnpause(mc);
        if (mc.getWindow().getWidth() < 320 || mc.getWindow().getHeight() < 200) {
            mc.getWindow().setWidth(1152);
            mc.getWindow().setHeight(648);
            mc.resizeDisplay();
        }
        mc.options.setCameraType(CameraType.FIRST_PERSON);

        int n = ++ticks;
        var server = mc.getSingleplayerServer();
        var id = mc.player.getUUID();
        if (n < 300) {
            server.execute(() -> {
                ServerPlayer p = server.getPlayerList().getPlayer(id);
                if (p != null) sceneStep(p, n);
            });
        }
        clientCamera(mc, n);
        if (n >= 302) mc.stop();
    }

    private static void placePlayer(ServerPlayer p, Vec3 feet, float yaw, float pitch) {
        p.teleportTo(((ServerLevel) p.level), feet.x, feet.y, feet.z, yaw, pitch);
        p.setYRot(yaw);
        p.setXRot(pitch);
        p.setYHeadRot(yaw);
        p.setDeltaMovement(Vec3.ZERO);
        p.hurtMarked = true;
    }

    private static void faceServer(ServerPlayer p, float yaw, float pitch) {
        p.setYRot(yaw);
        p.setXRot(pitch);
        p.setYHeadRot(yaw);
    }

    private static void cleanStage(ServerLevel w, ServerPlayer p) {
        for (Entity e : w.getAllEntities()) {
            if (e instanceof IronGolem || e instanceof EarthDragonProjectileEntity || e instanceof WaterDragonProjectileEntity
                    || e instanceof EnmaStaffProjectileEntity || e instanceof AdamantineCageEntity
                    || e instanceof ElectrifiedPuddleEntity) {
                e.discard();
            }
        }
        var data = p.getCapability(HiruzenCapability.HIRUZEN_DATA).orElseThrow(IllegalStateException::new);
        data.resetCooldowns();
        data.casts.cancel(p);
        data.setComboEarthTicks(0);
        data.setActiveCageEntityId(-1);
    }

    private static void sceneStep(ServerPlayer p, int n) {
        ServerLevel w = ((ServerLevel) p.level);
        Vec3 home = new Vec3(0.5, -60, 0.5);

        if (n == 5) {
            w.setDayTime(12800);
            java.util.Random rng = new java.util.Random(7712);
            for (int i = 0; i < 800; i++) {
                int x = rng.nextInt(90) - 35, z = rng.nextInt(80) - 34;
                if (Math.abs(z) < 18 || (x > -4 && x < 28)) continue;
                BlockPos b = new BlockPos(x, -60, z);
                w.setBlock(b, Blocks.GRASS.defaultBlockState(), 2);
                if (i % 25 != 0 || Math.abs(z) < 23) continue;
                int h = 4 + rng.nextInt(4);
                for (int dy = 0; dy < h; dy++) w.setBlock(b.above(dy), Blocks.OAK_LOG.defaultBlockState(), 2);
                for (int a = -2; a <= 2; a++) for (int c = -2; c <= 2; c++) for (int d = -1; d <= 2; d++) {
                    if (a * a + c * c + d * d > 7 || (a == 0 && c == 0 && d < 0)) continue;
                    w.setBlock(b.offset(a, h + d, c), Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true), 2);
                }
            }
            w.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, w.getServer());
        }

        // Scene 1: 3/4 side view matching reference (caster left, tornado expanding right).
        if (n == 10) {
            cleanStage(w, p);
            p.getCapability(HiruzenCapability.HIRUZEN_DATA).ifPresent(d -> d.setStance(0));
            placePlayer(p, home, -90f, 0f);
        }
        if (n == 14) {
            dummy(w, new Vec3(7.5, -60, 0.5), "axis1");
            dummy(w, new Vec3(12.5, -60, 0.5), "axis2");
            dummy(w, new Vec3(16.5, -60, -3.5), "flankR");
            dummy(w, new Vec3(16.5, -60, 4.5), "flankL");
        }
        if (n == 20) {
            faceServer(p, -90f, 0f);
            startGameTime = w.getGameTime();
            HiruzenSkillManager.castSkill(p, CastSkillC2SPacket.Slot.Z);
        }
        if (n == 32) {
            faceServer(p, -90f, 0f);
            HiruzenSkillManager.castSkill(p, CastSkillC2SPacket.Slot.X);
        }

        // Scene 2: First-person Z -> X via real network packets.
        if (n == 182) {
            cleanStage(w, p);
            p.getCapability(HiruzenCapability.HIRUZEN_DATA).ifPresent(d -> d.setStance(0));
            placePlayer(p, home, -90f, 1f);
        }
        if (n == 186) {
            dummy(w, new Vec3(7.5, -60, 0.5), "fp1");
            dummy(w, new Vec3(12.0, -60, -1.2), "fp2");
            dummy(w, new Vec3(14.0, -60, 1.8), "fp3");
        }
        if (n == 196) {
            faceServer(p, -90f, 1f);
            ModNetwork.sendToServer(new CastSkillC2SPacket(CastSkillC2SPacket.Slot.Z));
        }
        if (n == 210) {
            faceServer(p, -90f, 1f);
            ModNetwork.sendToServer(new CastSkillC2SPacket(CastSkillC2SPacket.Slot.X));
        }
        if (n == 298) System.out.println("TORNADO DONE frames=" + seq);
    }

    private static void updateMarker(Minecraft mc, Vec3 pos, Vec3 target) {
        if (marker == null) marker = new Marker(EntityType.MARKER, mc.level);
        double dx = target.x - pos.x, dy = target.y - pos.y, dz = target.z - pos.z;
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)));
        double eyeOffset = marker.getEyePosition(1.0f).y - marker.getY();
        marker.setPos(pos.x, pos.y - eyeOffset, pos.z);
        marker.xo = marker.getX();
        marker.yo = marker.getY();
        marker.zo = marker.getZ();
        marker.setYRot(yaw);
        marker.yRotO = yaw;
        marker.setXRot(pitch);
        marker.xRotO = pitch;
        marker.setInvisible(true);
        marker.setNoGravity(true);
        if (mc.getCameraEntity() != marker) mc.setCameraEntity(marker);
    }

    private static void clientCamera(Minecraft mc, int n) {
        if (n >= 182) {
            mc.options.fov().set(72);
            mc.options.hideGui = false;
            if (mc.getCameraEntity() != mc.player) mc.setCameraEntity(mc.player);
            if (n <= 190) {
                mc.player.setYRot(-90f);
                mc.player.setXRot(1f);
                mc.player.setYHeadRot(-90f);
            }
        } else {
            mc.options.fov().set(56);
            mc.options.hideGui = true;
            // Side-on from South (z=+): caster on left (+X screen right), vortex widening to the right.
            if (n < 76) {
                camPos = new Vec3(9.5, -53.2, 23.5);
                camTarget = new Vec3(9.0, -56.8, 0.5);
            } else {
                camPos = new Vec3(20.5, -52.2, 15.0);
                camTarget = new Vec3(8.8, -56.6, 0.5);
            }
            updateMarker(mc, camPos, camTarget);
        }
    }

    @SubscribeEvent public static void renderTick(TickEvent.RenderTickEvent event) {
        if (!enabled() || !launched) return;
        Minecraft mc = Minecraft.getInstance();
        if (event.phase == TickEvent.Phase.START) {
            if (ticks < 182 && ticks >= 1 && mc.level != null) updateMarker(mc, camPos, camTarget);
            return;
        }
        if (ticks < 12 || ticks > 297 || ticks == lastCapTick || mc.level == null || mc.screen != null) return;
        lastCapTick = ticks;
        seq++;
        Screenshot.grab(mc.gameDirectory, String.format(Locale.ROOT, "fan-%05d.png", seq),
                mc.getMainRenderTarget(), c -> {});
        String keyName = switch (ticks) {
            case 40 -> "tornado-grow.png";
            case 66 -> "hiruzencagefire-1.3.4-magma.png";
            case 88 -> "tornado-three-quarter.png";
            case 94 -> "tornado-side-late.png";
            case 108 -> "tornado-dissolve.png";
            case 228 -> "hiruzencagefire-1.3.4-firstperson.png";
            case 254 -> "tornado-fp-late.png";
            case 297 -> "tornado-gone.png";
            default -> null;
        };
        if (keyName != null) Screenshot.grab(mc.gameDirectory, keyName, mc.getMainRenderTarget(), c -> {});
    }
}
