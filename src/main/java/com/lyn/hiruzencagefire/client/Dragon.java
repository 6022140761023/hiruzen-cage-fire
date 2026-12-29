package com.lyn.hiruzencagefire.client;

import net.minecraft.world.phys.Vec3;
import java.util.function.DoubleFunction;
import static com.lyn.hiruzencagefire.client.FxMesh.*;
import static java.lang.Math.*;

/** Articulated spine and a jaw in the tangent frame of its leading segment. */
final class Dragon {
    private final FxMesh m;
    private final boolean ice;
    private final int shadow, mid, light, rim;
    Dragon(FxMesh mesh, boolean water) {
        m=mesh; ice=water;
        shadow=water?0x104ed5:0x351524;
        mid=water?0x17acff:0x8c4429;
        light=water?0x94f6ff:0xe49151;
        rim=water?0xffffff:0xffce80;
    }

    void draw(DoubleFunction<Vec3> spine,double time,double scale,boolean charged) {
        Vec3 head=spine.apply(0);
        Vec3 front=head.subtract(spine.apply(.018)).normalize();
        if(front.lengthSqr()<.5) front=Z;
        Vec3 right=side(front), up=right.cross(front);
        Vec3 prev=head, lastEdge=null;
        int steps=ice?34:24;
        Vec3[] last=new Vec3[9];
        for(int i=0;i<=steps;i++){
            double t=(double)i/steps;
            Vec3 p=spine.apply(t);
            Vec3 dir=i==0?front:prev.subtract(p).normalize();
            if(dir.lengthSqr()<.5) dir=front;
            right=right.subtract(dir.scale(dir.dot(right))).normalize();
            Vec3 top=right.cross(dir);
            double r=scale*(.53+.045*sin(t*29-time*.68))*(1-pow(t,1.65))*(ice?1:(i%2==0?1.12:.9));
            Vec3[] ring=new Vec3[9];
            for(int j=0;j<9;j++){
                double angle=j*TAU/9+.16*sin(7*t-.28*time);
                ring[j]=p.add(radial(right,top,angle).scale(r));
            }
            if(i>0){
                for(int j=0;j<9;j++){
                    int k=(j+1)%9;
                    double y=sin((j+.5)*TAU/9);
                    int c=y<0?mix(shadow,mid,1+y):mix(mid,light,y);
                    if(j==0||j==4||j==2) c=mix(c,rim,ice?.64:.24);
                    if(!ice&&i%2==0)c=mix(c,shadow,.38);
                    m.quad(last[j],last[k],ring[k],ring[j],c,ice?.89:1);
                }
                if(i%2==1) {
                    Vec3 root=p.add(top.scale(r*.62));
                    m.spike(root,root.add(top.scale(r*(ice?1.18:.83))).subtract(dir.scale(r*1.6)),r*.57,mid,ice?rim:light,1);
                }
                if(charged && i%5==0) {
                    for(int j=0;j<2;j++){
                        double a=9.5*t-time*.26+j*PI;
                        Vec3 p1=spine.apply((i-5.)/steps).add(radial(right,top,a-9.5*5/steps).scale(r+.5));
                        Vec3 p2=p.add(radial(right,top,a).scale(r+.5));
                        m.bolt(p1,p2,(int)(time*.55)+i+j,.063,.29,.97);
                    }
                    m.halo(p,r*2.16,0x3abaff,.47);
                }
                for(int j=0;j<2;j++){
                    int edge=j==0?0:4;
                    m.stroke(last[edge],ring[edge],r*.061,r*.048,rim,.94);
                    if(i%3==1){
                        Vec3 scaleBase=ring[edge];
                        Vec3 point=scaleBase.subtract(dir.scale(r*1.34)).add(top.scale(r*.52))
                                .add(right.scale((j==0?1:-1)*r*.23));
                        m.spike(scaleBase,point,r*.26,mid,ice?rim:light,.94);
                    }
                }
            }
            Vec3 edge=p.add(radial(right,top,13*t-time*.41).scale(r*1.18));
            if(lastEdge!=null) m.stroke(lastEdge,edge,r*.123,r*.082,rim,.94);
            lastEdge=edge;
            last=ring; prev=p;
        }
        face(head,front,side(front),up,scale,time);
    }

    private void face(Vec3 h,Vec3 f,Vec3 r,Vec3 u,double s,double time){
        f=f.scale(s); r=r.scale(s); u=u.scale(s);
        Vec3 brow=h.add(f.scale(.54)).add(u.scale(.14));
        Vec3 nose=h.add(f.scale(1.44)).subtract(u.scale(.12));
        m.prism(h.subtract(f.scale(.46)),brow,r.scale(.55),u.scale(.56),.93,shadow,light,8,1);
        m.prism(brow,nose,r.scale(.5),u.scale(.38),.61,mid,light,8,1);
        m.spike(nose.subtract(f.scale(.02)),nose.add(f.scale(.24)),.26*s,shadow,light,1);
        Vec3 jaw=h.add(f.scale(.13)).subtract(u.scale(.21));
        Vec3 chin=jaw.add(f.scale(1.08)).subtract(u.scale(.65+.17*sin(.57*time)));
        m.prism(jaw,chin,r.scale(.37),u.scale(.24),.47,shadow,mid,6,1);
        m.spike(chin,chin.add(f.scale(.19)).add(u.scale(.21)),s*.14,light,rim,1);
        for(int sign:new int[]{-1,1}){
            Vec3 side=r.scale(sign);
            Vec3 cheek=brow.add(side.scale(.39));
            Vec3 eye=cheek.add(f.scale(.12)).add(u.scale(.075)).add(side.scale(.103));
            m.spike(cheek.subtract(f.scale(.38)).add(u.scale(.29)),eye.add(f.scale(.32)).subtract(u.scale(.09)),s*.205,shadow,shadow,1);
            m.stroke(eye.add(side.scale(.055)).subtract(f.scale(.27)).add(u.scale(.14)),eye.add(side.scale(.055)).add(f.scale(.22)).subtract(u.scale(.055)),s*.104,s*.018,0xffdf36,1);
            m.orb(eye.add(side.scale(.078)),s*.083,0xffb400,0xffffdb,1);
            m.halo(eye.add(side.scale(.14)),s*.28,0xffcc23,.61);
            Vec3 horn=h.add(side.scale(.29)).add(u.scale(.4));
            m.spike(horn,horn.add(side.scale(.46)).add(u.scale(.64)).subtract(f.scale(1.14)),s*.24,mid,rim,1);
            for(int i=0;i<3;i++){
                Vec3 a=cheek.subtract(f.scale(.27*i)).subtract(u.scale(.12*i));
                Vec3 b=a.subtract(f.scale(1.32+.27*i)).add(side.scale(.47+i*.085)).add(u.scale(.72-.42*i));
                m.spike(a,b,s*(.25-.036*i),mid,i==0?rim:light,1);
                m.stroke(a.add(u.scale(.17)),b,.043*s,0,rim,.96);
                Vec3 tooth=brow.lerp(nose,.36+i*.24).add(side.scale(.27)).subtract(u.scale(.12));
                m.spike(tooth,tooth.subtract(u.scale(i==2?.38:.24)).subtract(f.scale(.055)),.095*s,0xe6be92,0xffffff,1);
            }
            m.stroke(brow.add(u.scale(.19)),nose.add(u.scale(.21)),.065*s,.028*s,rim,.96);
            Vec3 tip=horn.add(side.scale(.94)).add(u.scale(.94)).subtract(f.scale(1.86));
            m.stroke(cheek.add(u.scale(.22)),tip,s*.105,0,rim,.94);
            m.stroke(cheek,eye.add(f.scale(.53)).subtract(u.scale(.12)),s*.043,0,rim,1);
            if(ice){
                Vec3 prev=nose.add(side.scale(.2));
                for(int j=1;j<=13;j++){
                    double t=j/13.;
                    Vec3 p=nose.add(side.scale(.2+.96*t)).add(f.scale(.55*sin(t*PI)-t*t*2.5)).add(u.scale(.48*sin(6*t-time*.23)*t+.36*t));
                    m.stroke(prev,p,.028*s,(1-t)*.032*s,rim,.96);
                    prev=p;
                }
            }
        }
        m.spike(brow.add(u.scale(.22)),h.add(u.scale(1.05)).subtract(f.scale(.64)),.22*s,mid,rim,1);
    }
}
