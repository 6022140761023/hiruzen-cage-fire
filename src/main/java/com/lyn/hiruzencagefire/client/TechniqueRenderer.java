package com.lyn.hiruzencagefire.client;

import com.lyn.hiruzencagefire.entity.*;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import static com.lyn.hiruzencagefire.client.FxMesh.*;
import static java.lang.Math.*;

public final class TechniqueRenderer<T extends Entity> extends EntityRenderer<T> {
    public TechniqueRenderer(EntityRendererProvider.Context context) { super(context); }

    @Override public ResourceLocation getTextureLocation(T entity) { return WHITE; }
    @Override public boolean shouldRender(T e,Frustum f,double x,double y,double z) {
        return e.distanceToSqr(x,y,z)<96*96 && f.isVisible(e.getBoundingBox().inflate(8));
    }

    @Override public void render(T entity,float yaw,float partial,PoseStack stack,MultiBufferSource buffer,int light) {
        Vec3 eye=entityRenderDispatcher.camera.getPosition().subtract(entity.getPosition(partial));
        double age=entity.tickCount+partial;
        FxMesh m=new FxMesh(stack,buffer,eye,1);
        if(entity instanceof AdamantineCageEntity) {
            Staff.cage(m,age,AdamantineCageEntity.CAGE_RADIUS,AdamantineCageEntity.CAGE_HEIGHT);
        } else if(entity instanceof ElectrifiedPuddleEntity) {
            pool(m,age);
        } else {
            Vec3 velocity=entity.getDeltaMovement();
            Vec3 axis=velocity.lengthSqr()<.0001?Z:velocity.normalize();
            if(entity instanceof EnmaStaffProjectileEntity) {
                Staff.spin(m,Vec3.ZERO,axis,age,false);
                return;
            }
            boolean ice=entity instanceof WaterDragonProjectileEntity;
            Vec3 right=side(axis),up=right.cross(axis);
            // Stop the tail short of the owner's camera during the first few ticks.
            double length=min(7.5,.6+age*velocity.length()*.82);
            new Dragon(m,ice).draw(t -> {
                double phase=t*length*.93+age*.48;
                return axis.scale(-t*length).add(right.scale(.28*sin(phase)*t))
                        .add(up.scale(ice?.78*sin(t*5.5)*smooth(length/5):-.77*smooth(t*3)));
            },age,.82,false);
        }
    }

    private static void pool(FxMesh m,double age) {
        double r=ElectrifiedPuddleEntity.RADIUS*(.42+.58*smooth(age/7));
        Vec3 o=UP.scale(.045);
        double pulse=age%10;
        m.arc(o.add(0,.024,0),X,Z,r*sqrt(pulse/10),-age*.13,TAU,.093,0xafffff,1-pulse/10);
        if(pulse<4) m.halo(o.add(0,.18,0),r*.81,0x258eff,.43*(1-pulse/4));
        for(int i=0;i<48;i++){
            double a=i*TAU/48,b=(i+1)*TAU/48;
            Vec3 p=radial(X,Z,a).scale(r*edge(a,age)),q=radial(X,Z,b).scale(r*edge(b,age));
            m.quad(o,o.add(p),o.add(q),o,0x0956c1,.61);
            m.quad(o.add(p),o.add(q),o.add(q.scale(.96)),o.add(p.scale(.96)),0x66eeff,.84);
        }
        for(int i=0;i<5;i++){
            double t=(age*.03+.2*i)%1;
            m.arc(o.add(0,.014,0),X,Z,r*t,i*3+age*.045,4.5,.052,0x9cffff,1-t);
            double a=i*TAU/5+.22*sin(floor(age/2)+i);
            Vec3 p=radial(X,Z,a).scale(.73*r).add(0,.14,0);
            m.bolt(o.add(0,.11,0),p,(int)(age/2)+i*21,.036,.36,.96);
            if((age+i*2)%10<4)m.bolt(p,p.add(0,.92,0),i+(int)age,.03,.24,1);
        }
    }

    private static double edge(double a,double t) {
        return .96+.033*sin(7*a+.12*t)+.026*sin(11*a-.16*t);
    }
}
