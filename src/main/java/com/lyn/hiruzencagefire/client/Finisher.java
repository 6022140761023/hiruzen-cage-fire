package com.lyn.hiruzencagefire.client;

import com.lyn.hiruzencagefire.network.CastVisual.Kind;
import net.minecraft.world.phys.Vec3;
import static com.lyn.hiruzencagefire.client.FxMesh.*;
import static java.lang.Math.*;

/** Contact frames, curved water sheets and the five-element implosion / detonation. */
final class Finisher {
    static void star(FxMesh m,Vec3 p,double r,int color) {
        m.halo(p,r*1.72,color,.79);
        m.orb(p,r*.18,color,0xffffff,1);
        for(int i=0;i<8;i++) {
            Vec3 dir=radial(X,Z,i*TAU/8+.13).add(0,.69*sin(i*2.23),0);
            m.stroke(p,p.add(dir.scale(r*(i%2==0?1.63:.88))),.065*r,0,0xfffdec,.96);
        }
        m.stroke(p,p.add(0,r,0),r*.07,0,0xffffff,1);
        m.stroke(p,p.add(0,-r,0),r*.07,0,0xffffff,1);
    }

    static void contact(FxMesh m,Kind kind,double age) {
        double q=sat(age/7),f=1-q;
        int color=switch(kind) {
            case BOLT -> 0x75cdff;
            case GUST -> 0xc8fff7;
            default -> 0xffb21a;
        };
        if(q<.49) star(m,Vec3.ZERO,.69*(1-q),color);
        for(int i=0;i<9;i++) {
            Vec3 dir=radial(X,Z,i*2.4).add(0,.5+sin(i*17),0);
            Vec3 p=dir.scale(sqrt(q)*1.38).add(0,-q*q,0);
            m.stroke(p,p.add(dir.scale(.45*f)),.047*f,0,color,f);
        }
    }

    static void stream(FxMesh m,Vec3 p,Vec3 f,double r,double age,int color) {
        Vec3 u=side(f),v=u.cross(f);
        for(int i=0;i<5;i++) {
            double a=i*TAU/5+.23*age;
            Vec3 last=p.add(radial(u,v,a).scale(r*.65));
            for(int j=1;j<=11;j++) {
                double t=j/11.;
                Vec3 q=p.subtract(f.scale(t*r*(2.26+.73*sin(i*9.7)))).add(radial(u,v,a+2.36*t)
                        .scale(r*(.75+.45*sin(t*PI)-t*.26)));
                double w=.108*r*sin(PI*t);
                m.stroke(last,q,w,w*.89,color,.86);
                m.stroke(last,q,w*.31,w*.26,0xfffdee,.96);
                last=q;
            }
            m.orb(last,r*.055,color,0xffffff,.97);
        }
    }

    static void fireHead(FxMesh m,Vec3 nose,Vec3 dir,double r,double age) {
        Vec3 u=side(dir),v=u.cross(dir);
        Vec3 center=nose.subtract(dir.scale(2.38*r));
        Burst.flame(m,center,dir,r,age,false);
        stream(m,center,dir,r,age,0xffbf09);
        m.halo(center,r*2.63,0xffce00,.92);
        for(int sign:new int[]{-1,1}) {
            Vec3 wall=u.scale(sign*r);
            Vec3 brow=center.add(wall.scale(.54)).add(v.scale(.51*r));
            Vec3 chin=nose.subtract(dir.scale(.15*r)).subtract(v.scale(.32*r));
            Vec3 lip=nose.subtract(dir.scale(.24*r)).add(v.scale(.065*r));
            m.spike(brow,nose,r*.59,0xe01900,0xffdc1a,1);
            m.spike(center.subtract(v.scale(.36*r)),chin,r*.45,0xbf1200,0xffce09,1);
            m.stroke(brow.add(wall.scale(.14)),nose.add(v.scale(.12*r)),r*.106,0,0xfffbc0,1);
            Vec3 eye=brow.add(dir.scale(r*.72)).subtract(v.scale(.24*r));
            m.stroke(eye,lip,r*.14,0,0x9c1700,1);
            m.stroke(eye.add(wall.scale(.032)),lip.add(wall.scale(.032)),r*.062,0,0xfffad7,1);
            for(int j=0;j<6;j++){
                Vec3 p=center.lerp(nose,.55+.071*j).add(wall.scale(.37-j*.051));
                m.spike(p,p.subtract(v.scale((.12+.035*(j%2))*r)),.066*r,0xff9c0b,0xffff95,1);
            }
            for(int j=0;j<3;j++){
                Vec3 prev=lip;
                for(int k=1;k<=12;k++){
                    double t=k/12.;
                    Vec3 q=lip.lerp(center.subtract(dir.scale(1.88*r)),t)
                        .add(wall.scale(.96*sin(PI*t)))
                        .add(v.scale((.43*(j-1)+.13*sin(8*t+age*.57+j))*r*sin(t*PI)));
                    m.stroke(prev,q,.052*r,.043*r,j==1?0xffffae:0xff8402,.98);
                    prev=q;
                }
            }
        }
        for(int i=0;i<14;i++) {
            double k=(age*.13+i*.618)%1;
            Vec3 p=center.subtract(dir.scale(r*4*k)).add(radial(u,v,i*2.399).scale(r*(.89+k)));
            m.stroke(p,p.subtract(dir.scale(.42*r)),.048*r,0,0xffff51,1-k);
        }
    }

    static void ignition(FxMesh m,Vec3 p,double t,boolean cage) {
        double s=cage?2.5:1.52;
        if(t<3)star(m,p,s*(1-t/4),0xffef81);
        if(!cage)return;
        if(t<11) {
            for(int j=0;j<5;j++){
                Vec3 v=radial(UP,Z,j*1.17);
                m.arc(p,X,v,s*(.64+.083*t),j*1.8+t*.24,4.42,.16,0xfffce0,1-t/11);
            }
        }
        for(int i=0;i<12;i++) {
            Vec3 n=radial(X,Z,TAU*(i+.5)/12);
            double k=sat((t-i%4)/21);
            if(k<=0 || k>=1)continue;
            Vec3 rim=p.add(n.scale(2.28)).add(0,-1.05,0);
            Burst.groundFlame(m,rim,n,sin(k*PI)*1.21,t,i);
            Vec3 c=rim.add(n.scale(.48*k)).add(0,3.46*k,0);
            if(k>.33)m.orb(c,.5*sin(k*PI),0x211224,0x8a4633,.87*(1-k*k));
        }
    }

    static void smoke(FxMesh m,Vec3 pos,double age) {
        double q=sat(age/10);
        for(int i=0;i<7;i++) {
            Vec3 p=pos.add(radial(X,Z,i*2.4).scale(.26+q)).add(0,.36*cos(i*19)+q*.55,0);
            m.orb(p,.64*(1-q*q),0x98bdcd,0xfffff3,1-q*q);
        }
    }

    // Two curved fans form a crest. The white lip rolls outwards ahead of the blue underside.
    static void surf(FxMesh m,Vec3 base,double age,double scale) {
        for(int i=0;i<11;i++) {
            double angle=i*TAU/11+.084*age;
            Vec3 n=radial(X,Z,angle),u=radial(X,Z,angle+PI/2);
            double height=scale*(.79+.45*sin(3.7*i+age*.44));
            Vec3 prev=base.add(n.scale(scale*.49)),a=prev.add(u.scale(.34*scale)),b=prev.subtract(u.scale(.34*scale));
            for(int j=1;j<=7;j++) {
                double t=j/7.;
                Vec3 q=base.add(n.scale(scale*(.49+1.25*t)))
                    .add(u.scale(.36*scale*t*t)).add(0,height*(t*t+.32*sin(PI*t)),0);
                Vec3 x=q.add(u.scale(.36*scale*(1-t*t))),y=q.subtract(u.scale(.36*scale*(1-t*t)));
                m.quad(a,b,y,x,mix(0x0861dd,0xeaffff,t),.88);
                m.stroke(a,x,.032*scale,.023*scale,0xf5ffff,.95);
                a=x;b=y;prev=q;
            }
            m.orb(prev.add(n.scale(.09)),.049*scale,0x74faff,0xffffff,1);
        }
        for(int j=0;j<4;j++)m.arc(base.add(0,.06*j,0),X,Z,(1.18+j*.16)*scale,
                age*.29+j*PI/2,4.76,.075*scale,j%2==0?0xeaffff:0x16baff,.93);
    }

    static void splash(FxMesh m,Vec3 p,double age) {
        double q=sat(age/23),fade=1-smooth((q-.44)/.56);
        if(age<4)star(m,p.add(0,.36,0),2.42*(1-age/5),0xb4ffff);
        surf(m,p,age,2.21*(.41+.59*sin(PI*sqrt(q)))*fade);
        for(int i=0;i<28;i++){
            double t=sat(q*(1+.38*cos(i*8)));
            Vec3 n=radial(X,Z,i*2.39996);
            Vec3 drop=p.add(n.scale((2.5+1.7*abs(sin(i*52)))*t)).add(0,(1.45+2.45*abs(cos(i*63)))*4*t*(1-t),0);
            m.spike(drop,drop.add(n.scale(-.19)).add(0,.46*(2*t-1),0),.11*fade,0x286dff,0xeaffff,fade);
            m.orb(drop,.087*fade,0x61dfff,0xffffff,fade);
        }
        for(int i=0;i<3;i++) {
            Vec3 top=p.add(radial(X,Z,i*2.1+age*.27).scale(.61)).add(0,(4-i*.48)*fade,0);
            m.bolt(top,p.add(0,.18,0),i+(int)(age*.62),.096,.61,fade);
            m.halo(top.lerp(p,.54),1.88,0x2ccfff,.55*fade);
        }
    }

    static void dragonHit(FxMesh m,boolean water,double age) {
        double t=sat(age/14);
        if(t<.26)star(m,Vec3.ZERO,1.23*(1-t),water?0x91ffff:0xffcd6b);
        if(water)surf(m,new Vec3(0,-.64,0),age,1.26*sin(PI*sqrt(t)));
        for(int j=0;j<17;j++){
            Vec3 axis=radial(X,Z,j*2.4);
            Vec3 p=axis.scale(sqrt(t)*(1.26+.66*sin(28*j))).add(0,(1.54+.81*cos(j*4))*4*t*(1-t)-1.2*t,0);
            double r=(1-t)*(.095+.123*abs(sin(j*5)));
            if(water) {
                m.orb(p,r*.71,0x218ef4,0xadffff,1-t*t);
                m.stroke(p,p.add(0,(t-.5)*.88,0),r*.67,0,0xf6ffff,1-t);
            } else {
                m.prism(p,p.add(axis.scale(r*1.68)),axis.cross(UP).scale(r),UP.scale(r),.28,0x42201a,0xf2a763,5,1-t*t);
                if(j%3==0) m.halo(p,.54,0xffbb77,.36*(1-t));
            }
        }
    }

}
