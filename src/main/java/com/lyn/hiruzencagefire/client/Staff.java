package com.lyn.hiruzencagefire.client;

import net.minecraft.world.phys.Vec3;
import static com.lyn.hiruzencagefire.client.FxMesh.*;
import static java.lang.Math.*;

final class Staff {
    static void rod(FxMesh m,Vec3 center,Vec3 axis,double half,double radius,double flash){
        Vec3 u=side(axis),v=u.cross(axis);
        int dark=mix(0x100f23,0xffbd3c,flash), edge=mix(0x474461,0xffffb4,flash);
        Vec3 d=axis.scale(half);
        m.prism(center.subtract(d),center.add(d),u.scale(radius*1.414),v.scale(radius*1.414),1,dark,edge,4,1);
        for(int sign:new int[]{-1,1}){
            Vec3 end=center.add(d.scale(sign));
            Vec3 dir=axis.scale(radius*sign);
            Vec3 a=end.subtract(dir.scale(1.75)), b=end.subtract(dir.scale(1.43));
            Vec3 bind=a.subtract(dir.scale(.54));
            m.prism(bind,bind.add(dir.scale(.14)),u.scale(radius*1.46),v.scale(radius*1.46),1,0x82532c,0xffe9a7,4,1);
            m.prism(a,b,u.scale(radius*1.49),v.scale(radius*1.49),1,0x8b4e20,0xffdb7e,4,1);
            m.prism(b,end,u.scale(radius*1.55),v.scale(radius*1.55),1,0xc28d44,0xfff1b0,4,1);
            for(int j=0;j<3;j++){
                Vec3 c=end.add(dir.scale(j*.025));
                Vec3 x=u.scale(radius*(1.1-j*.18)), y=v.scale(radius*(1.1-j*.18));
                int paint=j==0?0x70421d:j==1?0xeab052:0xffedab;
                m.quad(c.add(x).add(y),c.add(x).subtract(y),c.subtract(x).subtract(y),c.subtract(x).add(y),paint,1);
            }
        }
    }

    static void cage(FxMesh m,double t,double r,double h) {
        double flash=pow(max(0,1-abs(t-6)*.35),2);
        Vec3 center=UP.scale(h*.5);
        for(int i=0;i<6;i++){
            double q=i/5., y=.08+(h-.16)*q;
            double k=smooth((t-q*2)/4);
            for(int sign:new int[]{1,-1}){
                Vec3 a=new Vec3(0,y,sign*r), b=new Vec3(sign*r,y,0);
                rod(m,center.lerp(a,k),radial(X,UP,(1-k)*sign*1.1),r+.2,.17,flash);
                rod(m,center.lerp(b,k),radial(Z,UP,(k-1)*sign*1.1),r+.2,.17,flash);
                if(i>0 && i<5) rod(m,center.lerp(new Vec3((q-.5)*r*2,sign==1?h:.04,0),k),Z,r+.19,.155,flash);
            }
        }
        if(t<11) for(int i=0;i<3;i++) m.arc(center,X,Z,r*.8+t*.17,t*.26+i*2,1.85,.078,0xffdf73,1-t/11);
    }

    static void spin(FxMesh m,Vec3 at,Vec3 axis,double age,boolean mill) {
        Vec3 u=side(axis),v=u.cross(axis);
        double phase=age*(mill?PI*1.6/5:.64),r=mill?1.52:1.28;
        rod(m,at,radial(u,v,phase),r,.116,0);
        for(int i=0;i<2;i++){
            double a=phase+i*PI;
            m.arc(at,u,v,r,a-2.5,2.5,.053,0xffd256,.95);
            m.arc(at,u,v,r+.08,a-1.9,1.9,.016,0xfffee4,1);
            m.arc(at,u,v,r-.14,a-2.8,2.8,.16,0xffecb1,.21);
        }
        if(!mill)return;
        double beat=(age%5)/5;
        m.arc(at,u,v,r*(1+.38*beat),age*.32,TAU,.087,0xfff9c9,1-beat);
        for(int j=0;j<15;j++){
            double t=1-((age*.07+j*.618)%1);
            double a=j*2.39+age*.29;
            Vec3 p=at.add(axis.scale(7*t)).add(radial(u,v,a).scale(1+2.1*t));
            m.stroke(p,p.add(axis.scale(-.41-t*.5)),.028,0,0xfffaef,sin(PI*t));
        }
        for(int j=0;j<8;j++){
            Vec3 prev=null;
            for(int i=0;i<=21;i++){
                double q=i/21.,a=j*TAU/8+age*.34+q*4;
                Vec3 p=at.add(axis.scale(q*(5.3+j*.33))).add(radial(u,v,a).scale(1+q*(1.8+.5*sin(j*42))));
                if(i>0){
                    double w=(.045+.15*pow(cos(j*3.9),2))*sin(PI*q);
                    m.stroke(prev,p,w,w*.96,0xfffad0,.42*(1-q));
                    m.stroke(prev,p,w*.22,w*.16,0xfaffed,.94*(1-q));
                }
                prev=p;
            }
        }
    }
}
