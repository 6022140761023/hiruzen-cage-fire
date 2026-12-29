package com.lyn.hiruzencagefire.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import com.mojang.math.Matrix4f;
import static java.lang.Math.*;

/** Small faceted meshes with hand-selected highlights. Points stay relative to the cast origin. */
final class FxMesh {
    static final ResourceLocation WHITE = new ResourceLocation("hiruzencagefire", "textures/fx/white.png");
    static final Vec3 UP = new Vec3(0,1,0), X = new Vec3(1,0,0), Z = new Vec3(0,0,1);
    static final double TAU = PI * 2;
    private final VertexConsumer out;
    private final Matrix4f matrix;
    private final Vec3 eye;
    private final double opacity;

    FxMesh(PoseStack stack, MultiBufferSource buffer, Vec3 eye, double opacity) {
        matrix = stack.last().pose();
        out = buffer.getBuffer(RenderType.entityTranslucent(WHITE, false));
        this.eye = eye;
        this.opacity = opacity;
    }

    static Vec3 side(Vec3 axis) {
        return abs(axis.y) > .995 ? X : axis.cross(UP).normalize();
    }
    static double sat(double x) { return max(0, min(1,x)); }
    static double smooth(double x) { x=sat(x); return x*x*(3-2*x); }
    static int mix(int a,int b,double x) {
        int t=(int)(sat(x)*256);
        return (((a&0xff00ff)*(256-t)+(b&0xff00ff)*t)>>>8 & 0xff00ff)
                | (((a&0xff00)*(256-t)+(b&0xff00)*t)>>>8 & 0xff00);
    }
    static Vec3 radial(Vec3 u,Vec3 v,double a) { return u.scale(cos(a)).add(v.scale(sin(a))); }
    private void vertex(Vec3 p,int color,int alpha) {
        out.vertex(matrix,(float)p.x,(float)p.y,(float)p.z)
                .color(color>>16&255,color>>8&255,color&255,alpha)
                .uv(.5f,.5f).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT)
                .normal(0,1,0).endVertex();
    }
    void shaded(Vec3 a,Vec3 b,Vec3 c,Vec3 d,int ca,int cb,int cc,int cd,double alpha) {
        int value=(int)(255*sat(alpha*opacity));
        if(value<2)return;
        vertex(a,ca,value); vertex(b,cb,value); vertex(c,cc,value); vertex(d,cd,value);
    }

    void quad(Vec3 a,Vec3 b,Vec3 c,Vec3 d,int color,double alpha) {
        int v=(int)(255*sat(alpha*opacity));
        if (v<2) return;
        vertex(a,color,v); vertex(b,color,v); vertex(c,color,v); vertex(d,color,v);
    }

    // Screen-facing tapered stroke. A zero width at one end produces a sharp brush tip.
    void stroke(Vec3 a,Vec3 b,double wa,double wb,int color,double alpha) {
        Vec3 n=b.subtract(a).cross(eye.subtract(a)).normalize();
        Vec3 l=n.scale(wa), r=n.scale(wb);
        quad(a.add(l),b.add(r),b.subtract(r),a.subtract(l),color,alpha);
    }
    void arc(Vec3 center,Vec3 u,Vec3 v,double radius,double start,double sweep,double width,int color,double alpha) {
        int count=max(8,(int)(abs(sweep)*7));
        Vec3 prev=center.add(radial(u,v,start).scale(radius)), offset=Vec3.ZERO;
        for(int i=1;i<=count;i++){
            double t=(double)i/count;
            Vec3 p=center.add(radial(u,v,start+sweep*t).scale(radius));
            Vec3 tangent=radial(u,v,start+sweep*t+PI*.5);
            Vec3 next=tangent.cross(eye.subtract(p)).normalize().scale(width*sin(PI*t));
            quad(prev.add(offset),p.add(next),p.subtract(next),prev.subtract(offset),color,alpha);
            prev=p; offset=next;
        }
    }

    /** Tapered prism with independent cross-section axes and flat, directional cel shading. */
    void prism(Vec3 a,Vec3 b,Vec3 u,Vec3 v,double taper,int low,int high,int sides,double alpha) {
        double offset = sides==4 ? PI/4 : 0;
        Vec3 last=radial(u,v,offset);
        for(int i=1;i<=sides;i++){
            double angle=offset+i*TAU/sides;
            Vec3 next=radial(u,v,angle);
            Vec3 n=last.add(next).normalize();
            double light=.42+.43*n.y+.19*n.x-.15*n.z;
            int shade=mix(low,high,light);
            Vec3 p=a.add(last), q=a.add(next), r=b.add(next.scale(taper)), s=b.add(last.scale(taper));
            quad(p,q,r,s,shade,alpha);
            last=next;
        }
    }
    void spike(Vec3 a,Vec3 b,double radius,int lo,int hi,double alpha) {
        Vec3 axis=b.subtract(a).normalize(), u=side(axis);
        prism(a,b,u.scale(radius),axis.cross(u).scale(radius),0,lo,hi,5,alpha);
    }
    void orb(Vec3 p,double r,int low,int high,double alpha) {
        Vec3 a=p.add(0,-r,0);
        for(int i=0;i<4;i++){
            double t=(i+1)*PI/4;
            Vec3 b=p.add(0,-r*cos(t),0);
            double ra=r*sin(i*PI/4), rb=r*sin(t);
            int c=mix(low,high,i*.24);
            if(i==0) prism(b,a,X.scale(rb),Z.scale(rb),0,c,mix(c,high,.32),7,alpha);
            else prism(a,b,X.scale(ra),Z.scale(ra),rb/ra,c,mix(c,high,.38),7,alpha);
            a=b;
        }
    }
    // Soft rim lights use vertex falloff, so they work with the vanilla render pipeline.
    void halo(Vec3 p,double size,int tint,double alpha){
        Vec3 axis=eye.subtract(p).normalize(),u=side(axis),v=u.cross(axis);
        int peak=(int)(255*sat(opacity*alpha));
        Vec3 prev=p.add(u.scale(size));
        for(int i=1;i<=16;i++){
            Vec3 next=p.add(radial(u,v,TAU*i/16).scale(size));
            vertex(p,tint,peak); vertex(prev,tint,0); vertex(next,tint,0); vertex(p,tint,peak);
            prev=next;
        }
    }
    private void glowLine(Vec3 a,Vec3 b,double width,int tint,double alpha) {
        Vec3 n=b.subtract(a).cross(eye.subtract(a)).normalize().scale(width);
        int peak=(int)(255*sat(opacity*alpha));
        vertex(a,tint,peak);vertex(b,tint,peak);vertex(b.add(n),tint,0);vertex(a.add(n),tint,0);
        vertex(a,tint,peak);vertex(b,tint,peak);vertex(b.subtract(n),tint,0);vertex(a.subtract(n),tint,0);
    }

    void bolt(Vec3 a,Vec3 b,int seed,double width,double chaos,double alpha) {
        Vec3 axis=b.subtract(a).normalize(),u=side(axis),v=axis.cross(u);
        Vec3 prev=a;
        int count=min(32,max(6,(int)(a.distanceTo(b)*2.5)));
        for(int i=1;i<=count;i++){
            double t=(double)i/count, phase=seed*4.7+i*1.79+sin(i*17.81+seed)*.64;
            Vec3 p=a.lerp(b,t).add(radial(u,v,phase+sin(phase*1.76)).scale(chaos*(.72+.28*cos(phase))*sin(t*PI)));
            double w=width*(1-.55*t);
            glowLine(prev,p,w*3.5,0x1647ff,.78*alpha);
            halo(p,w*3.5,0x217aff,.6*alpha);
            Vec3 overlap=p.subtract(prev).normalize().scale(.55*w);
            stroke(prev.subtract(overlap),p.add(overlap),w*1.45,w*1.25,0x297bff,.85*alpha);
            Vec3 lift=eye.subtract(prev).normalize().scale(.018);
            stroke(prev.subtract(overlap).add(lift),p.add(overlap).add(lift),w*.78,w*.68,0xf2ffff,alpha);
            if(i%5==2) {
                Vec3 fork=p.add(radial(u,v,phase+1).scale(chaos*.72)).add(axis.scale(chaos*.5));
                Vec3 end=p.add(radial(u,v,phase+1.42).scale(chaos*1.41)).add(axis.scale(chaos*1.25));
                stroke(p,fork,w*.56,w*.27,0xd4ffff,alpha);
                stroke(fork,end,w*.28,0,0xd4ffff,alpha);
            }
            prev=p;
        }
    }
}
