package com.lyn.hiruzencagefire.client;

import net.minecraft.world.phys.Vec3;
import static com.lyn.hiruzencagefire.client.FxMesh.*;
import static java.lang.Math.*;

final class Burst {
    static void flame(FxMesh m, Vec3 nose,Vec3 f,double r,double t,boolean blue) {
        Vec3 u=side(f),v=u.cross(f);
        int dark=blue?0x0934cc:0xb51408, body=blue?0x178eff:0xff6000, bright=blue?0x7cffff:0xffed19;
        m.halo(nose,r*2.23,body,.66);
        m.orb(nose,r,dark,bright,1);
        for(int i=0;i<11;i++) {
            double angle=i*TAU/11+t*.13;
            Vec3 radial=radial(u,v,angle);
            Vec3 p=nose.add(radial.scale(.6*r));
            double len=(2.26+sin(3.5*i+t*.61))*r;
            Vec3 end=p.subtract(f.scale(len)).add(radial(u,v,angle+1).scale(.49*r));
            Vec3 bend=p.lerp(end,.53).add(radial(u,v,angle-.61).scale(.36*r));
            m.spike(p,bend,r*.48,dark,i%2==0?body:bright,1);
            m.stroke(p,bend,r*.42,r*.23,body,.95);
            m.stroke(bend,end,r*.24,0,body,.95);
            m.stroke(p.add(radial.scale(r*.37)),bend,r*.13,r*.09,bright,1);
            m.stroke(bend,end,r*.09,0,bright,1);
            m.orb(end.add(radial.scale(r*.21)),r*.08,body,bright,.94);
        }
        m.orb(nose.add(f.scale(.31*r)),.77*r,body,0xffffdd,1);
        for(int i=0;i<3;i++) m.arc(nose,u,v,r*1.06,t*.33+i*2.09,1.75,r*.06,bright,1);
    }

    static void groundFlame(FxMesh m,Vec3 p,Vec3 dir,double strength,double time,int seed){
        Vec3 side=side(dir);
        double scale=strength*(.88+.21*sin(seed*7.53));
        Vec3 base=p.add(side.scale(.38*sin(seed*14.6))).add(0,.12,0);
        m.halo(base,1.62*scale,0xff6600,.79);
        m.orb(base,scale*.58,0xb61a04,0xffba03,1);
        for(int j=0;j<5;j++){
            double phase=j*2.4+seed*3.75;
            double h=scale*(1.22+.54*sin(phase+time*.56));
            Vec3 a=base.add(side.scale(.55*cos(phase)*scale)).add(dir.scale(.52*scale*sin(phase)));
            Vec3 b=a.add(0,h*.61,0).add(dir.scale(-.38*scale)).add(side.scale(.25*cos(time*.43+phase)));
            Vec3 c=b.add(0,h*.51,0).add(dir.scale(.63*scale)).add(side.scale(.23*sin(phase+time*.45)));
            m.spike(a,b,.44*scale,0xbb1a05,0xff9b0a,1);
            m.stroke(a,b,.34*scale,.19*scale,0xff7200,.98);
            m.stroke(b,c,.19*scale,0,0xff7000,1);
            m.stroke(a,b,.18*scale,.08*scale,0xffe21a,1);
            m.stroke(b,c,.087*scale,0,0xffec43,.95);
            Vec3 spark=c.add(0,.43+.31*sin(time+phase),0);
            m.stroke(spark,spark.add(.06,.23,0),.05*scale,0,0xffeb52,1);
        }
    }

    static void explode(FxMesh m,Vec3 c,double q,double size,boolean water) {
        if(q<0||q>=1)return;
        double front=1-pow(1-q,3),radius=size*front, fade=1-smooth((q-.38)/.62);
        int glow=water?0x70eeff:0xffdd29, low=water?0x0831bb:0xf43800;
        m.arc(c,X,Z,radius*1.57,q*2,TAU,.053*size*(1-q),0xfffddd,fade);
        m.arc(c,X,UP,radius*1.28,q*3,TAU,.076*size*(1-q),glow,fade);
        m.halo(c,size*2.14,glow,.66*fade);
        for(int i=0;i<23;i++){
            double a=i*2.39996,y=1.78*((i*13)%23)/23-.61;
            Vec3 n=radial(X,Z,a).scale(sqrt(max(0,1-y*y))).add(0,y,0);
            Vec3 p=c.add(n.scale(radius*(.75+.44*sin(i*41)))).add(0,q*q*size*.77,0);
            double r=size*(.23+.17*pow(cos(i*8),2))*(1-q*q);
            if(i%3==0&&!water&&q>.24)m.orb(p,r*.95,0x160f1e,0x66515a,fade*.93);
            else m.orb(p,r,low,mix(glow,0xffffff,1-front),fade);
            if(i%3!=0){
                Vec3 tip=p.add(0,r*(1.5+.55*sin(i*6+q*8)),0).add(n.scale(r*.8));
                m.spike(p,tip,r*.61,low,glow,fade);
                m.halo(p,r*1.63,glow,fade*.42);
            }
            Vec3 tip=c.add(n.scale(radius*(1.68+.77*cos(i*2))));
            m.stroke(c.lerp(tip,.45+q*.48),tip,.042*size*(1-q),.004,glow,fade);
            m.orb(tip,size*.036*(1-q),glow,0xfffffd,fade);
        }
        if(q<.51)m.orb(c,size*.66*(1-q),glow,0xfffff1,1-2*q);
    }

    static void gust(FxMesh m,double age) {
        double q=age/17;
        for(int i=0;i<9;i++){
            double k=sat(q*1.2-.09*(i%3));
            Vec3 p=UP.scale(.15+(i%3)*.36+k*k*2.4);
            double r=7*com.lyn.hiruzencagefire.network.CastVisual.Kind.GUST.front(age-(i%3)*.29);
            m.arc(p,X,Z,r,i*2.4+k*5,2.9,.094,0xafffef,(1-k)*.7);
            Vec3 n=radial(X,Z,i*2.4+k*5);
            m.stroke(p.add(n.scale(r-.92)),p.add(n.scale(r+.26)),.012,.055,0xffffff,.84*(1-k));
            m.arc(p,X,Z,r+.07,i*2.4+k*5,2.15,.033,0xfaffff,1-k*k);
        }
    }
}
