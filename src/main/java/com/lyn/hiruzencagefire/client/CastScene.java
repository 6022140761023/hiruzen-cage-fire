package com.lyn.hiruzencagefire.client;

import com.lyn.hiruzencagefire.network.CastVisual;
import com.lyn.hiruzencagefire.network.CastVisual.Kind;
import com.lyn.hiruzencagefire.network.CastVisual.Phase;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Vector3f;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayDeque;
import java.util.Deque;

import static com.lyn.hiruzencagefire.client.FxMesh.*;
import static java.lang.Math.*;

@Mod.EventBusSubscriber(modid="hiruzencagefire",value=Dist.CLIENT)
public final class CastScene {
    private static long clock;
    private record Cue(CastVisual cast, long received, double offset) {
        boolean matches(CastVisual other) {
            return cast.caster()==other.caster() && cast.start()==other.start()
                    && cast.kind()==other.kind() && cast.phase()==Phase.LAUNCH;
        }
        double age(float partial) {
            double elapsed=clock-received+partial+offset;
            if(cast.phase()==Phase.LAUNCH && cast.kind().impact>0)
                return min(cast.kind().impact-.01,elapsed);
            return elapsed;
        }
        boolean expired() {
            if(cast.phase()==Phase.CONTACT) return clock-received>=7;
            if(cast.phase()==Phase.LAUNCH && cast.kind().impact>0)
                return clock-received>cast.kind().impact+35;
            return age(0)>=cast.kind().life;
        }
    }
    private static final Deque<Cue> active=new ArrayDeque<>();
    private static final MultiBufferSource.BufferSource batch=MultiBufferSource.immediate(new BufferBuilder(524288));
    private static ClientLevel world;
    private static PlayerModel<AbstractClientPlayer> normal, slim;
    private static final int[] COLORS={0xd9fff5,0xff5808,0xffb35c,0x38daff,0xb5b3ff};

    private static void checkWorld(ClientLevel level) {
        if(level!=world) {
            active.clear();
            normal=slim=null;
            world=level;
        }
    }

    public static void start(CastVisual cast) {
        checkWorld(Minecraft.getInstance().level);
        if(world==null)return;
        if(cast.kind()==Kind.MILL||cast.kind()==Kind.READY)
            active.removeIf(c->c.cast.caster()==cast.caster() && (c.cast.kind()==Kind.READY ||
                    cast.kind()==Kind.MILL && c.cast.kind()==Kind.MILL));
        if(cast.phase()==Phase.CANCEL || cast.phase()==Phase.IMPACT)active.removeIf(c->c.matches(cast));
        if(cast.phase()==Phase.CANCEL)return;
        if(active.size()>=72){
            if(cast.phase()==Phase.CONTACT)return;
            active.removeFirst();
        }
        double offset=switch(cast.phase()){
            case IMPACT -> cast.kind().impact;
            case LAUNCH -> min(2,max(0,world.getGameTime()-cast.start()));
            default -> 0;
        };
        active.addLast(new Cue(cast,clock,offset));
    }

    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent e) {
        if(e.phase!=TickEvent.Phase.END)return;
        checkWorld(Minecraft.getInstance().level);
        if(world!=null && !Minecraft.getInstance().isPaused())clock++;
        if(!active.isEmpty())active.removeIf(Cue::expired);
    }

    @SubscribeEvent public static void render(RenderLevelStageEvent e){
        if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES||active.isEmpty())return;
        checkWorld(Minecraft.getInstance().level);
        if(world==null)return;
        for(Cue c:active){
            double age=c.age(e.getPartialTick());
            if(age<0||age>=c.cast.kind().life)continue;
            draw(e.getPoseStack(),e.getCamera().getPosition(),c.cast,age,e.getPartialTick());
        }
        batch.endBatch();
    }

    private static void draw(PoseStack pose,Vec3 camera,CastVisual cast,double age,float partial) {
        Entity owner=world.getEntity(cast.caster());
        Kind kind=cast.kind();
        boolean follows=kind==Kind.MILL||kind==Kind.READY;
        if(cast.phase()==Phase.CONTACT) {
            Vec3 eye=camera.subtract(cast.origin());
            if(eye.lengthSqr()>80*80)return;
            pose.pushPose();
            pose.translate(-eye.x,-eye.y,-eye.z);
            Finisher.contact(new FxMesh(pose,batch,eye,1),kind,age);
            pose.popPose();
            return;
        }
        if(cast.phase()==Phase.LAUNCH && (owner==null || !owner.isAlive()))return;
        if(follows&&(owner==null||!owner.isAlive()))return;
        Vec3 origin=follows?owner.getEyePosition(partial).add(0,-.46,0):cast.origin();
        Vec3 eye=camera.subtract(origin);
        if(eye.lengthSqr()>80*80)return;
        Vec3 target=follows?owner.getViewVector(partial):cast.target().subtract(origin);
        Vec3 dir=target.lengthSqr()<.0001?Z:target.normalize();
        Vec3 forward=new Vec3(dir.x,0,dir.z).normalize();
        if(forward.lengthSqr()<.1)forward=Z;
        Vec3 right=side(forward);
        double fade=sat((kind.life-age)/3);
        // Avoid filling the screen when a close-range ultimate detonates around the camera.
        if(kind==Kind.FIVE && age>=kind.impact)fade*=.35+.65*smooth((eye.distanceTo(target)-3)/4);
        pose.pushPose();
        pose.translate(-eye.x,-eye.y,-eye.z);
        Vec3[] sources=null;
        if(kind==Kind.FIVE||kind==Kind.STORM){
            sources=formation(kind,forward,right,target);
            if(owner instanceof AbstractClientPlayer player&&!player.isInvisible()){
                for(int i=1;i<sources.length;i++){
                    double vanish=kind==Kind.FIVE?1-smooth((age-kind.impact-8)/5):kind==Kind.STORM?1-smooth((age-22)/6):fade;
                    if(vanish>0)echo(pose,player,sources[i],target,smooth(age/4)*vanish,age);
                }
            }
        }
        FxMesh m=new FxMesh(pose,batch,eye,fade);
        switch(kind){
            case MILL,READY -> Staff.spin(m,dir.scale(kind==Kind.MILL?2.8:1.65),dir,age,kind==Kind.MILL);
            case GUST -> Burst.gust(m,age);
            case EARTH_HIT, WATER_HIT -> Finisher.dragonHit(m,kind==Kind.WATER_HIT,age);
            case BOLT -> {
                Vec3 source=dir.scale(.89);
                if(age<kind.impact) m.halo(source,.29,0x79dbff,.63);
                else for(int i=0;i<3;i++)m.bolt(source,target,(int)(age*1.3)+i*37,.078-i*.021,.42+i*.23,.99-i*.15);
            }
            case FIRE,CAGE_FIRE -> {
                double q=kind.front(age), after=age-kind.impact;
                double size=(.28+.69*smooth(q*2))*(1-smooth(after/3));
                if(size>.01) Finisher.fireHead(m,target.scale(q),dir,size,age);
                if(after>=0) {
                    Burst.explode(m,target,after/(kind.life-kind.impact),kind==Kind.CAGE_FIRE?2.83:1.86,false);
                    Finisher.ignition(m,target,after,kind==Kind.CAGE_FIRE);
                }
            }
            case MAGMA -> FireTornado.draw(pose,batch,eye,target,forward,age,groundLocalY(Vec3.ZERO,cast.origin()));
            case STORM -> storm(m,sources[1],forward,target,age);
            case FIVE -> five(m,sources,target,age,forward,cast.start());
        }
        pose.popPose();
    }

    private static double groundLocalY(Vec3 localRef,Vec3 originWorld){
        Vec3 w=originWorld.add(localRef);
        BlockPos.MutableBlockPos pos=new BlockPos.MutableBlockPos(w.x,Math.floor(w.y)+1,w.z);
        for(int i=0;i<26;i++){
            BlockState st=world.getBlockState(pos);
            if(st.isSolidRender(world, pos)) return pos.getY()+1-originWorld.y;
            pos.move(0,-1,0);
        }
        return -1.3;
    }

    private static Vec3[] formation(Kind kind,Vec3 f,Vec3 r,Vec3 end){
        if(kind!=Kind.FIVE)return new Vec3[]{Vec3.ZERO,r.scale(1.6).add(0,kind==Kind.MAGMA?-1.25:0,0)};
        return new Vec3[]{Vec3.ZERO,
            end.add(f.scale(4)).add(r.scale(-3.6)).add(0,3.9,0),
            end.add(f.scale(4)).add(r.scale(3.6)).add(0,3.6,0),
            end.add(r.scale(7)).subtract(f.scale(3)).add(0,1.6,0),
            end.add(r.scale(-7)).subtract(f.scale(3)).add(0,1.9,0)};
    }

    private static void storm(FxMesh m,Vec3 clone,Vec3 f,Vec3 end,double age){
        double after=age-Kind.STORM.impact;
        Vec3 base=f.scale(2.18).add(0,.11,0);
        double rise=smooth(age/10);
        double travel=sat((age-15)/(Kind.STORM.impact-15.0));
        double flight=travel*travel*(1.88-.88*travel);
        if(after<6 && age>0){
            Vec3 right=side(f);
            double span=base.distanceTo(end);
            // The jaw leads the spine. Pull the trailing loops into the splash after contact.
            new Dragon(m,true).draw(t->{
                double k=1-t;
                Vec3 coil=base.add(f.scale((1.39*sin(k*TAU)+.26*k)*rise))
                    .add(0,(k*4.25-.56*sin(k*TAU))*rise,0);
                double lag=t*.97;
                double u=flight*(1-lag)+smooth(after/6)*lag;
                double arc=(1-pow(u,3))*4.25 + .23*sin(PI*u);
                Vec3 head=base.lerp(end,u).add(0,arc+1.58*u,0).subtract(f.scale(min(.59,span*.12)*u));
                Vec3 tail=base.add(0,t*.12,0);
                double trail=smooth((t-.49)/.51)*(1-smooth((age-25)/9));
                Vec3 line=head.lerp(tail,trail).add(right.scale(.27*sin(t*8+age*.35)*t));
                return coil.lerp(line,smooth((age-14)/11));
            },age,1.03*rise*(1-smooth(after/6)),true);
            if(age<25){
                Finisher.surf(m,base,age,1-smooth((age-18)/7));
                if(age>4 && age<19){
                    Vec3 crown=base.add(0,3.72*rise,0);
                    m.bolt(clone.add(0,1.35,0),crown,(int)age,.061,.47,1);
                    m.bolt(base.add(0,13,0),crown,(int)(age*.61),.137,.71,.98);
                    m.halo(crown,1.74,0x4ba5ff,.59);
                }
            }
        }
        if(after>=0)Finisher.splash(m,end,after);
    }

    private static void five(FxMesh m,Vec3[] src,Vec3 end,double age,Vec3 forward,long start){
        double after=age-Kind.FIVE.impact;
        double t=smooth((age-15)/(Kind.FIVE.impact-18.0));
        double crush=1-smooth((after+5)/4);
        for(int i=0;i<5;i++){
            Vec3 o=src[i].add(0,1.36,0);
            Vec3 axis=end.subtract(o).normalize(),u=side(axis),v=u.cross(axis);
            if(i!=0){
                if(after<10)m.arc(src[i],X,Z,1.13,age*.15,TAU,.067,COLORS[i],1-smooth(after/10));
                if(after>=8 && after<18)Finisher.smoke(m,src[i].add(0,1,0),after-8);
                if(age<8)for(int j=0;j<5;j++){
                    Vec3 p=src[i].add(radial(X,Z,j*TAU/5).scale(.18*age)).add(0,.42+.15*age,0);
                    m.orb(p,.46,0x86b2bd,0xffffff,1-age/8);
                }
            }
            if(crush<.01)continue;
            Vec3 p=o.add(axis.scale(i==0?2.4:1.22)).lerp(end,t);
            double r=(.08+smooth((age-7)/10)*.9)*crush;
            Vec3 tail=p.lerp(o,.46);
            m.stroke(tail,p,0,r*.51,COLORS[i],.28);
            if(age>15)Finisher.stream(m,p,axis,r,age,COLORS[i]);
            m.halo(p,1.96*r,COLORS[i],.48);
            switch(i){
                case 0 -> {
                    for(int j=0;j<5;j++)m.arc(p.add(axis.scale((j-2)*r*.54)),u,v,r*(1.16-j*.13),age*.46+j,4.8,.056,0xdffff9,.83);
                }
                case 1,3 -> Burst.flame(m,p,axis,r,age,i==3);
                case 2 -> {
                    m.orb(p,r,0x5a271b,0xe09d62,1);
                    for(int j=0;j<8;j++)m.orb(p.add(radial(u,v,age*.22+j*.785).scale(r)),r*.36,0x512221,0xffc483,1);
                }
                case 4 -> {
                    m.orb(p,r*.79,0x146bff,0xe0ffff,1);
                    m.bolt(o,p,(int)age,.053,.49,1);
                    for(int j=0;j<6;j++)m.bolt(p,p.add(radial(u,v,j*TAU/6+age*.18).scale(1.46*r)),j+(int)age,.057,.3,1);
                }
            }
        }
        if(after>=-5 && after<0)Finisher.star(m,end,.3+.8*smooth((after+5)/5),0xffee9d);
        if(after>=0)FiveBurst.draw(m,end,after,forward,start,active.size()>6);
    }

    private static void echo(PoseStack pose,AbstractClientPlayer player,Vec3 p,Vec3 target,double a,double age){
        if(normal==null){
            var models=Minecraft.getInstance().getEntityModels();
            normal=new PlayerModel<>(models.bakeLayer(ModelLayers.PLAYER),false);
            slim=new PlayerModel<>(models.bakeLayer(ModelLayers.PLAYER_SLIM),true);
        }
        var body="slim".equals(player.getModelName())?slim:normal;
        Vec3 look=target.subtract(p);
        pose.pushPose();
        pose.translate(p.x,p.y+1.5,p.z);
        pose.mulPose(Vector3f.YP.rotation((float)(PI+atan2(look.x,look.z))));
        pose.scale(-1,-1,1);
        body.head.xRot=(float)-atan2(look.y-1.5,look.horizontalDistance());
        body.hat.copyFrom(body.head);
        body.rightArm.xRot=body.leftArm.xRot=(float)(-1.66+.41*smooth((age-8)/6));
        body.rightArm.yRot=-.39f;
        body.leftArm.yRot=.39f;
        body.rightLeg.xRot=.32f;
        body.leftLeg.xRot=-.39f;
        body.rightSleeve.copyFrom(body.rightArm);
        body.leftSleeve.copyFrom(body.leftArm);
        body.rightPants.copyFrom(body.rightLeg);
        body.leftPants.copyFrom(body.leftLeg);
        body.renderToBuffer(pose,batch.getBuffer(RenderType.entityTranslucent(player.getSkinTextureLocation())),
                LightTexture.FULL_BRIGHT,OverlayTexture.NO_OVERLAY,1,1,1,(float)a);
        pose.popPose();
    }
}
