package com.lyn.hiruzencagefire.client;

import com.lyn.hiruzencagefire.entity.*;
import com.lyn.hiruzencagefire.capability.HiruzenCapability;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import java.util.ArrayList;
import java.util.List;
import com.lyn.hiruzencagefire.network.CastVisual.Kind;
import com.lyn.hiruzencagefire.network.CastSkillC2SPacket;
import com.lyn.hiruzencagefire.network.ModNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.world.Difficulty;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import java.util.Random;
import net.minecraft.world.level.*;
import net.minecraft.world.level.levelgen.*;
import net.minecraft.world.level.levelgen.flat.FlatLevelGeneratorSettings;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Standalone flat test world. Compiled only with -PvisualProbe. */
@Mod.EventBusSubscriber(modid="hiruzencagefire",value=Dist.CLIENT)
public class VisualProbe {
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
    static int ticks, shot;
    private static String trial="STAFF";
    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event) {
        if(event.phase!=TickEvent.Phase.END)return;
        if("fan".equals(System.getProperty("probe.mode","default")))return;
        Minecraft mc=Minecraft.getInstance();
        if(!launched && mc.screen instanceof TitleScreen && mc.getOverlay()==null){
            launched=true;
            // This automated preview owns its window. Avoid interrupting the desktop while recording.
            mc.options.pauseOnLostFocus=false;mc.options.save();
            org.lwjgl.glfw.GLFW.glfwHideWindow(mc.getWindow().getWindow());
            var ra=net.minecraft.core.RegistryAccess.BUILTIN.get();
            var settings=new LevelSettings("FX",GameType.CREATIVE,false,Difficulty.PEACEFUL,true,new GameRules(),net.minecraft.world.level.DataPackConfig.DEFAULT);
            var flat=new net.minecraft.world.level.levelgen.FlatLevelSource(ra.registryOrThrow(net.minecraft.core.Registry.STRUCTURE_SET_REGISTRY),FlatLevelGeneratorSettings.getDefault(ra.registryOrThrow(net.minecraft.core.Registry.BIOME_REGISTRY),ra.registryOrThrow(net.minecraft.core.Registry.STRUCTURE_SET_REGISTRY)));
            var emptyStems=new net.minecraft.core.MappedRegistry<net.minecraft.world.level.dimension.LevelStem>(net.minecraft.core.Registry.LEVEL_STEM_REGISTRY,com.mojang.serialization.Lifecycle.stable(),null);
            var stems=net.minecraft.world.level.levelgen.WorldGenSettings.withOverworld(emptyStems,ra.registryOrThrow(net.minecraft.core.Registry.DIMENSION_TYPE_REGISTRY).getHolderOrThrow(net.minecraft.world.level.dimension.BuiltinDimensionTypes.OVERWORLD),flat);
            mc.createWorldOpenFlows().createFreshLevel("FX-"+System.currentTimeMillis(),settings,ra,new net.minecraft.world.level.levelgen.WorldGenSettings(9823L,false,false,stems));
        }
        if(!launched||mc.level==null||mc.player==null||mc.getSingleplayerServer()==null)return;
        forceUnpause(mc);
        // A minimized GLFW window can report a 1x1 framebuffer. Keep the probe's offscreen
        // render target at capture resolution without restoring or focusing the window.
        if(mc.getWindow().getWidth()<320 || mc.getWindow().getHeight()<200) {
            mc.getWindow().setWidth(1152);
            mc.getWindow().setHeight(648);
            mc.resizeDisplay();
        }
        int n=++ticks;
        if(n==25){mc.player.setXRot(1);mc.player.setYRot(-21);mc.options.hideGui=true;}
        if(n==135){mc.player.setXRot(-7);mc.player.setYRot(0);}
        if(n==215)mc.player.setXRot(7);
        if(n==285)mc.player.setXRot(-3);
        if(n==416){mc.player.setXRot(7);mc.options.hideGui=false;}
        if(n==475)mc.options.hideGui=true;
        if(n==518)mc.player.setXRot(0);
        if(n==600)mc.player.setXRot(-7);
        if(n==713){mc.options.hideGui=false;mc.player.setXRot(4);ModNetwork.sendToServer(new CastSkillC2SPacket(CastSkillC2SPacket.Slot.C));}
        if(n==731)ModNetwork.sendToServer(new CastSkillC2SPacket(CastSkillC2SPacket.Slot.C));
        if(n==815)ModNetwork.sendToServer(new CastSkillC2SPacket(CastSkillC2SPacket.Slot.Z));
        if(n==828)ModNetwork.sendToServer(new CastSkillC2SPacket(CastSkillC2SPacket.Slot.X));
        if(n==877){mc.options.hideGui=true;mc.player.setXRot(-7);mc.player.setYRot(0);}
        if(n==1150)mc.stop();
        var server=mc.getSingleplayerServer();
        var id=mc.player.getUUID();
        if(n<1145)server.execute(()->{
            var p=server.getPlayerList().getPlayer(id);
            if(p!=null)scene(p,n);
        });
    }

    private static final List<Entity> bodies=new ArrayList<>();
    private static IronGolem primary,other;
    private static long start;
    private static long timingZGameTime=-1;
    private static boolean timingStaffSeen, timingCageSeen;


    private static IronGolem dummy(ServerLevel w,Vec3 pos) {
        var mob=EntityType.IRON_GOLEM.create(w);
        mob.setNoAi(true);
        mob.setPos(pos);
        w.addFreshEntity(mob);
        bodies.add(mob);
        return mob;
    }

    private static void launch(ServerPlayer p,Kind k,Vec3 a,Vec3 b){
        trial=k.name();
        start=p.level.getGameTime();
        p.getCapability(HiruzenCapability.HIRUZEN_DATA).orElseThrow(IllegalStateException::new).casts.launch(p,k,a,b);
        System.out.println("PROBE launch "+k+" tick="+start+" impact="+k.impact);
    }

    @SubscribeEvent public static void hit(LivingDamageEvent event){
        if(event.getEntity().level.isClientSide || !bodies.contains(event.getEntity()))return;
        System.out.println("PROBE damage "+trial+" age="+(event.getEntity().level.getGameTime()-start)
                +" who="+(event.getEntity()==primary?"primary":"other")+" source="+event.getSource().getMsgId()+" hpLoss="+event.getAmount());
    }

    @SubscribeEvent public static void join(EntityJoinLevelEvent event){
        if(!event.getLevel().isClientSide && event.getEntity() instanceof ElectrifiedPuddleEntity){
            System.out.println("PROBE puddle "+trial+" age="+(event.getLevel().getGameTime()-start));
            bodies.add(event.getEntity());
        }
        if(!event.getLevel().isClientSide && timingZGameTime>=0){
            long age=event.getLevel().getGameTime()-timingZGameTime;
            if(event.getEntity() instanceof EnmaStaffProjectileEntity && !timingStaffSeen){
                timingStaffSeen=true;
                System.out.println("PROBE staffTiming launchTicks="+age);
            }
            if(event.getEntity() instanceof AdamantineCageEntity && !timingCageSeen){
                timingCageSeen=true;
                System.out.println("PROBE staffTiming cageTicks="+age);
            }
        }
    }

    private static void clear(){
        for(Entity e:bodies)e.discard();
        bodies.clear();
        if(primary!=null&&primary.level instanceof ServerLevel sl)
            for(var cage:sl.getEntitiesOfClass(AdamantineCageEntity.class,primary.getBoundingBox().inflate(64)))cage.discard();
    }

    private static void scene(ServerPlayer p,int n){
        var w=((ServerLevel) p.level);
        var server=w.getServer();
        Vec3 center=new Vec3(.5,-60,10);
        Vec3 from=center.add(6,1.24,0),to=center.add(-6,1.24,0);
        if(n==5) {
            p.teleportTo(w,.5,-60,.5,0,0);
            w.setDayTime(2300);
            Random rng=new Random(1561);
            for(int i=0;i<960;i++){
                int x=rng.nextInt(65)-32,z=6+rng.nextInt(29);
                if(z<15 && Math.abs(x)<13)continue;
                BlockPos b=new BlockPos(x,-60,z);
                w.setBlock(b,(i%21==0?Blocks.DANDELION:Blocks.GRASS).defaultBlockState(),2);
                if(i%19!=0||z<19)continue;
                int h=4+rng.nextInt(5);
                for(int dy=0;dy<h;dy++)w.setBlock(b.above(dy),Blocks.OAK_LOG.defaultBlockState(),2);
                for(int a=-2;a<=2;a++)for(int c=-2;c<=2;c++)for(int d=-1;d<=2;d++){
                    if(a*a+c*c+d*d>7||a==0&&c==0&&d<0)continue;
                    w.setBlock(b.offset(a,h+d,c),Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT,true),2);
                }
            }
            w.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,server);
        }
        if(n==48)primary=dummy(w,center.add(4,0,-1));
        if(n==58)w.addFreshEntity(new EnmaStaffProjectileEntity(w,p,center.add(-4,1.22,-1),new Vec3(1,0,0)));
        if(n==87)launch(p,Kind.CAGE_FIRE,center.add(-4,1.22,-1),center.add(4,1.2,-1));
        if(n==127) {
            clear();
            for(var cage:w.getEntitiesOfClass(AdamantineCageEntity.class,p.getBoundingBox().inflate(34)))cage.discard();
        }
        if(n==145)primary=dummy(w,center.add(-4.5,0,0));
        if(n==155)launch(p,Kind.STORM,center.add(4,0,0),center.add(-4.5,0,0));
        if(n==273)clear();
        if(n==294)primary=dummy(w,center.add(-4,0,0));
        if(n==297){trial="EARTH_Z";start=w.getGameTime();}
        if(n==327)clear();
        if(n==337)primary=dummy(w,center.add(-4,0,0));
        if(n==340){trial="WATER_Z";start=w.getGameTime();}
        if(n==369)clear();
        if(n==297)w.addFreshEntity(new EarthDragonProjectileEntity(w,p,center.add(7,1.55,0),new Vec3(-.65,0,0)));
        if(n==340)w.addFreshEntity(new WaterDragonProjectileEntity(w,p,center.add(7,1.55,0),new Vec3(-.65,0,0)));
        if(n==375){
            primary=dummy(w,center.add(3,0,0));
            other=dummy(w,center.add(-4,0,0));
            launch(p,Kind.FIRE,from,to);
        }
        if(n==410)clear();
        if(n==423) {
            var data=p.getCapability(HiruzenCapability.HIRUZEN_DATA).orElseThrow(IllegalStateException::new);
            data.setStance(1);
            com.lyn.hiruzencagefire.skill.HiruzenSkillManager.castSkill(p,CastSkillC2SPacket.Slot.Z);
        }
        if(n==431)com.lyn.hiruzencagefire.skill.HiruzenSkillManager.castSkill(p,CastSkillC2SPacket.Slot.X);
        if(n==482) {
            primary=dummy(w,center.add(2,0,0));
            other=dummy(w,center.add(-6,0,0));
            launch(p,Kind.GUST,center,center);
        }
        if(n==506)clear();
        if(n==509){
            primary=dummy(w,center);
            launch(p,Kind.BOLT,from,to);
        }
        if(n==524)clear();
        if(n==537) {
            primary=dummy(w,center.add(2,0,0));
            other=dummy(w,center.add(-4,0,0));
            launch(p,Kind.MAGMA,from,to);
        }
        if(n==584)clear();
        if(n==609){
            primary=dummy(w,center.add(0,0,4));
            other=dummy(w,center.add(10,0,4));
            launch(p,Kind.FIVE,center.add(0,0,-5),center.add(0,.75,4));
        }
        if(n==700) {
            trial="INPUT_C"; start=w.getGameTime();
            clear();
            primary=dummy(w,center);
            p.getCapability(HiruzenCapability.HIRUZEN_DATA).orElseThrow(IllegalStateException::new).setStance(0);
        }
        if(n==766){
            clear();
            primary=dummy(w,center);
        }
        if(n==794)clear();
        if(n==805){trial="INPUT_ZX";start=w.getGameTime();primary=dummy(w,center.add(0,0,1));}
        if(n==862){
            clear();
            primary=dummy(w,center);
            launch(p,Kind.FIRE,from,to);
            p.getCapability(HiruzenCapability.HIRUZEN_DATA).orElseThrow(IllegalStateException::new).casts.cancel(p);
        }
        if(n==880){
            System.out.println("PROBE cancelled health="+primary.getHealth());
            clear();
            primary=dummy(w,center.add(-4.5,0,0));
            other=dummy(w,center.add(-4.5,0,7));
            launch(p,Kind.STORM,center.add(4,0,0),center.add(-4.5,0,0));
            trial="DODGE";
        }
        if(n==896){
            primary.teleportTo(center.x-4.5,center.y,center.z+9);
            other.teleportTo(center.x-4.5,center.y,center.z);
        }
        if(n==968){
            clear();
            trial="REPEAT_ZX";start=w.getGameTime();
            var data=p.getCapability(HiruzenCapability.HIRUZEN_DATA).orElseThrow(IllegalStateException::new);
            var legacy=new net.minecraft.nbt.CompoundTag();
            for(String key:List.of("zCooldown","xCooldown","cCooldown"))legacy.putInt(key,200);
            data.loadNBTData(legacy);
            System.out.println("PROBE legacy remaining="+(data.getZCooldown()+data.getXCooldown()+data.getCCooldown()));
            p.setXRot(4); p.setYRot(0);
            primary=dummy(w,center);
        }
        if(n==969||n==988){
            if(n==988){clear();primary=dummy(w,center);}
            for(var slot:List.of(CastSkillC2SPacket.Slot.Z, CastSkillC2SPacket.Slot.X))
                com.lyn.hiruzencagefire.skill.HiruzenSkillManager.castSkill(p,slot);
        }
        if(n==1010){
            var data=p.getCapability(HiruzenCapability.HIRUZEN_DATA).orElseThrow(IllegalStateException::new);
            var source=p.createCommandSourceStack();
            for(String mode:List.of("on","off")){
                server.getCommands().performPrefixedCommand(source,"hiruzen cooldown "+mode);
                if(mode.equals("on")){
                    data.setZCooldown(70);data.setXCooldown(90);data.setCCooldown(300);
                }
                var tag=new net.minecraft.nbt.CompoundTag();
                data.saveNBTData(tag);
                data.loadNBTData(tag);
                System.out.println("PROBE cooldown "+mode+" saved="+data.getZCooldown()+","+data.getXCooldown()+","+data.getCCooldown());
            }
        }
        if(n==1015){
            clear();
            for(var c:w.getEntitiesOfClass(AdamantineCageEntity.class,p.getBoundingBox().inflate(64)))c.discard();
            var data=p.getCapability(HiruzenCapability.HIRUZEN_DATA).orElseThrow(IllegalStateException::new);
            data.setStance(1);
            data.setZCooldown(0);data.setXCooldown(0);data.setCCooldown(0);
            p.teleportTo(w,.5,-60,.5,0,0);
            p.setXRot(0);p.setYRot(0);
            primary=dummy(w,center.add(0,0,2));
            trial="TIMING_ZX";start=w.getGameTime();
            timingZGameTime=w.getGameTime();timingStaffSeen=false;timingCageSeen=false;
            com.lyn.hiruzencagefire.skill.HiruzenSkillManager.castSkill(p,CastSkillC2SPacket.Slot.Z);
        }
        if(n==1045){
            var data=p.getCapability(HiruzenCapability.HIRUZEN_DATA).orElseThrow(IllegalStateException::new);
            System.out.println("PROBE timingReady cageId="+data.getActiveCageEntityId()+" windup="+data.getStaffWindupTicks());
            trial="AIM_FIRE_CAGE";start=w.getGameTime();
            data.setXCooldown(0);
            com.lyn.hiruzencagefire.skill.HiruzenSkillManager.castSkill(p,CastSkillC2SPacket.Slot.X);
        }
        if(n==1065){
            clear();
            for(var c:w.getEntitiesOfClass(AdamantineCageEntity.class,p.getBoundingBox().inflate(64)))c.discard();
            var data=p.getCapability(HiruzenCapability.HIRUZEN_DATA).orElseThrow(IllegalStateException::new);
            timingZGameTime=-1;
            Vec3 offCenter=center.add(-7,0,2);
            var offCage=new AdamantineCageEntity(w,p.getUUID(),offCenter);
            w.addFreshEntity(offCage);
            data.setActiveCageEntityId(offCage.getId());
            other=dummy(w,offCenter);
            primary=dummy(w,center.add(0,0,2));
            p.teleportTo(w,.5,-60,.5,0,0);
            p.setXRot(0);p.setYRot(0);
            data.setXCooldown(0);data.setZCooldown(0);
            trial="AIM_FIRE_NOLOCK";start=w.getGameTime();
            com.lyn.hiruzencagefire.skill.HiruzenSkillManager.castSkill(p,CastSkillC2SPacket.Slot.X);
        }
        if(n==1088){
            System.out.println("PROBE aimNoLock otherHealth="+other.getHealth());
            clear();
            for(var c:w.getEntitiesOfClass(AdamantineCageEntity.class,p.getBoundingBox().inflate(64)))c.discard();
        }
        if(n==1105){
            clear();
            for(var c:w.getEntitiesOfClass(AdamantineCageEntity.class,p.getBoundingBox().inflate(64)))c.discard();
            // Line along -X from center+(6,1.24,0) to center+(-6,1.24,0); near dummy 2.8m lateral, far dummy 6.0m lateral.
            primary=dummy(w,center.add(2,0,2.8));
            other=dummy(w,center.add(2,0,6.0));
            launch(p,Kind.MAGMA,center.add(6,1.24,0),center.add(-6,1.24,0));
            trial="MAGMA_WIDTH";start=w.getGameTime();
        }
        if(n==1140){
            System.out.println("PROBE magmaWidth farHealth="+other.getHealth());
            clear();
        }
        if(n==919)System.out.println("PROBE moved out="+primary.getHealth()+" entered="+other.getHealth());
    }

    @SubscribeEvent public static void render(TickEvent.RenderTickEvent event) {
        if("fan".equals(System.getProperty("probe.mode","default")))return;
        if(event.phase!=TickEvent.Phase.END||ticks==shot)return;
        shot=ticks;
        if(shot>=604&&shot<=807){
            Minecraft mc=Minecraft.getInstance();
            Screenshot.grab(mc.gameDirectory,"multi4-"+shot+".png",mc.getMainRenderTarget(),c->{});
        }
    }
}
