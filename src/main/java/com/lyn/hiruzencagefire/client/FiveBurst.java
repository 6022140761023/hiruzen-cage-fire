package com.lyn.hiruzencagefire.client;

import net.minecraft.world.phys.Vec3;
import static com.lyn.hiruzencagefire.client.FxMesh.*;
import static java.lang.Math.*;

/** One server impact, with overlapping expanding and rising fireballs in cast space. */
final class FiveBurst {
    private record Plume(int shadow, int body, int flame, int hot) {
        int shade(double h) {
            if(h<.36) return mix(shadow,body,h/.36);
            if(h<.73) return mix(body,flame,(h-.36)/.37);
            return mix(flame,hot,(h-.73)/.27);
        }
    }
    private static final Plume SUN = new Plume(0xed3610,0xff9700,0xffed49,0xfffee9);
    private static final Plume FIRE = new Plume(0x9f1434,0xff4212,0xffaa13,0xffff99);
    private static final Plume WIND = new Plume(0x007f96,0x16d9af,0xabffdc,0xfffffe);
    private static final Plume WATER = new Plume(0x123bb8,0x008fff,0x3eefff,0xeaffff);
    private static final Plume THUNDER = new Plume(0x421899,0x8452ff,0xc4acff,0xf6ffff);
    private static final Plume[] ELEMENTS={FIRE, WATER, SUN, WIND, THUNDER};

    private static final Plume[] CROWN={THUNDER, SUN, WIND, FIRE, SUN};

    static void draw(FxMesh m,Vec3 center,double age,Vec3 forward,long start,boolean crowded) {
        double q=sat(age/45), fade=1-smooth((q-.65)/.35);
        Vec3 ground=center.add(0,-.45,0), right=side(forward);
        double spin=.21*sin(start*1.38);
        if(age<4) Finisher.star(m,center,5.1*(1-age/5),0xfff2ba);
        double open=1-pow(1-sat((age+.5)/10),3);
        Vec3 core=ground.add(0,.42+open*1.36+q*2.2,0);
        ball(m,core,3.26*(.34+.66*open)*(1-.64*smooth((q-.5)/.5)),SUN,age,0,fade,crowded);
        for(int i=0;i<5;i++){
            double a=(i+1)*TAU/5+spin;
            Plume element=ELEMENTS[i];
            // The lower lobes spread out first, then lift to expose the hot interior.
            plume(m,ground,forward,right,a,3.52,1.32+.65*sin(7.2*i),2.44+.42*cos(9*i),
                    age-.62*(i*3%5),i+1,element,fade,crowded);
            plume(m,ground,forward,right,a+.57,3.0,4.02+.5*cos(i*3.6),1.74+.27*sin(4*i),
                    age-3-i%3,6+i,CROWN[i],fade,crowded);
            plume(m,ground,forward,right,a+.64,5.29,.64+.25*sin(i*8),1.36+.26*sin(8*i),
                    age-5-(i*3%5),11+i,i%2==0?FIRE:SUN,fade,true);
        }
        debris(m,ground,age,q,fade,crowded);
        shock(m,ground,age,open,fade,crowded);
    }

    private static void plume(FxMesh m,Vec3 ground,Vec3 forward,Vec3 right,double angle,double distance,
                              double height,double radius,double age,int seed,Plume palette,double fade,boolean low) {
        if(age<=0)return;
        double t=sat(age/(38+4*sin(seed*9.3)));
        double bloom=1-pow(1-sat(age/(10+2*cos(seed))),3);
        double lift=smooth((t-.24)/.76);
        double size=radius*bloom*(1+.1*sin(PI*t)-.74*lift);
        double alpha=fade*(1-smooth((t-.7)/.3));
        if(alpha<.01 || size<.08)return;
        Vec3 dir=radial(forward,right,angle+.19*t);
        Vec3 p=ground.add(dir.scale(distance*(.17+.83*sqrt(bloom))+.46*lift))
                .add(0,height*bloom+lift*(1.1+.65*sin(seed*3.6)),0);
        ball(m,p,size,palette,age,seed,alpha,low);
        if(low)return;
        // Hot tongues follow each individual lobe as it rolls up and cools.
        Vec3 u=dir.cross(UP);
        for(int i=0;i<5;i++){
            double k=(age*.057+i*.2+seed*.31)%1;
            double a=i*2.4+seed;
            Vec3 n=radial(dir,u,a);
            Vec3 prev=p.add(n.scale(.88*size));
            for(int j=1;j<=6;j++){
                double f=j/6., v=(k+f*.53);
                Vec3 next=p.add(radial(dir,u,a+.63*f).scale(size*(.94+.16*sin(f*PI)-.37*v*v)))
                        .add(0,size*(v*1.45-.38),0);
                double w=size*.095*(1-f)*sin(k*PI);
                m.stroke(prev,next,w,w*.6,palette.flame,alpha*(1-k));
                prev=next;
            }
        }
    }

    // Sample a continuous 3D field on the sphere, so the turbulent ridges meet at the seam and poles.
    private static void ball(FxMesh m,Vec3 p,double r,Plume color,double age,int seed,double alpha,boolean low) {
        int sides=low?10:18, rows=low?6:11;
        Vec3[] row=new Vec3[sides+1];
        int[] colors=new int[sides+1];
        double phase=seed*4.87+age*.19;
        double heat=1-smooth((age-11)/23);
        m.halo(p,1.48*r,color.body,.53*alpha);
        for(int j=0;j<=rows;j++){
            double lat=PI*(j/(double)rows-.5), y=sin(lat), width=cos(lat);
            Vec3 last=null,below=null;
            int previous=0,prior=0;
            for(int i=0;i<=sides;i++){
                double a=TAU*i/sides;
                double x=cos(a)*width,z=sin(a)*width;
                double roll=sin(4*x+2*z-3*y+phase)+cos(5*z-4*y+phase*.82);
                double vein=sin(7*y+3*x-5*z+roll-age*.28);
                double swell=r*(1+.069*roll+.041*vein);
                Vec3 point=p.add(x*swell,y*swell*1.07,z*swell);
                double light=.19+.23*heat+.23*roll+.16*vein-.16*y+.37*(1-smooth(age/7));
                int tint=color.shade(light+.43*smooth((vein-.41)*2.1));
                if(i>0&&j>0)m.shaded(below,row[i],point,last,prior,colors[i],tint,previous,alpha*.97);
                below=row[i];prior=colors[i];row[i]=last=point;colors[i]=previous=tint;
            }
        }
        if(!low) {
            // Thin hot seams and sparks run along the outside, catching light against darker lobes.
            for(int i=0;i<9;i++) {
                double a=i*2.4+seed;
                Vec3 n=radial(X,Z,a), tangent=n.cross(UP);
                double t=(age*.065+i*.618)%1;
                Vec3 prev=p.add(n.scale(1.09*r));
                for(int b=1;b<=8;b++) {
                    double f=b/8., lat=1.34*f;
                    Vec3 next=p.add(radial(n,UP,lat).scale(r*(1.09+.055*sin(11*f+phase))))
                            .add(tangent.scale(.24*r*sin(f*5+phase)));
                    double w=.021*r*sin(PI*f);
                    m.stroke(prev,next,w,w*.67,color.hot,.82*alpha);
                    prev=next;
                }
                Vec3 spark=p.add(n.scale(r*(1.05+.5*t))).add(0,(1.84*t-.4)*r,0);
                Vec3 tail=spark.subtract(n.scale(.11*r)).add(0,-.28*r,0);
                m.stroke(spark,tail,.032*r,0,color.hot,(1-t)*alpha);
                m.halo(spark,.137*r,color.flame,(1-t)*alpha);
            }
        }
        for(int j=0;j<(low?1:3);j++){
            Vec3 axis=radial(X,Z,j*2.09+seed);
            m.arc(p,axis,UP,r*1.089,phase*.79+j*2,1.79,.025*r,color.hot,.92*alpha);
        }
    }

    private static void debris(FxMesh m,Vec3 ground,double age,double q,double fade,boolean low){
        for(int i=0;i<32;i+=low?2:1){
            Vec3 dir=radial(X,Z,i*TAU/32);
            Plume tint=ELEMENTS[(i*3)%5];
            double t=sat((age-i%5)/36);
            double k=sat(t*(1.14+.25*cos(i*27)));
            Vec3 p=ground.add(dir.scale((5.22+.78*sin(i*9))*smooth(age/9)+1.26*q)).add(0,.1+.57*t*t,0);
            double puff=(.52+.27*sin(i*7.6))*smooth(t*4)*(1-.52*t);
            if(puff>.02) {
                m.orb(p,puff,0x191528,mix(0x654348,tint.body,.28),.93*fade);
                if(!low)m.orb(p.add(0,.4,0),puff*.54,0x211828,0x875240,.68*fade);
            }
            if(k<=0||k>=1)continue;
            double height=3.5+3.77*abs(sin(i*9.77));
            Vec3 rock=ground.add(dir.scale(1+7.4*k)).add(0,height*4*k*(1-k),0);
            Vec3 trail=rock.subtract(dir.scale(.7)).add(0,(k-.5)*height*.63,0);
            m.stroke(rock,trail,.102,0,tint.body,fade);
            m.stroke(rock,trail,.045,0,tint.hot,fade);
            if(i%3==0)m.orb(rock,.093+.085*abs(sin(i)),0x261526,0xe8853a,fade);
            else m.halo(rock,.37,tint.flame,fade);
        }
    }

    private static void shock(FxMesh m,Vec3 ground,double age,double open,double fade,boolean low){
        double radius=(1.7+5.45*open)*(1-.29*smooth((age-26)/19));
        for(int i=0;i<3;i++){
            Vec3 u=radial(X,Z,i*TAU/3+age*.035);
            Vec3 v=u.cross(UP).scale(.82).add(0,.575,0);
            m.arc(ground.add(0,2.25,0),u,v,radius,i+age*.25,4.8,.055,0xedffff,fade);
            Vec3 p=ground.add(u.scale(radius*.95));
            if(!low||i==0)m.bolt(ground.add(0,radius*1.07,0),p,i+(int)(age*.32),.052,.49,fade);
            if(!low&&(i==0||age<6))m.bolt(p.add(0,16,0),p,(int)(age/3)+i,.081,.76,fade);
        }
        m.arc(ground.add(0,.1,0),X,Z,7.5,age*.16,TAU,.064,0xffcb48,fade);
        for(int j=0;j<5;j++)m.arc(ground.add(0,.15,0),X,Z,7.32,j*TAU/5+age*.1,1.27,.076,ELEMENTS[j].flame,fade);
        if(age<12)m.arc(ground.add(0,.32,0),X,Z,4.5+age*.43,.12,TAU,.21,0xfff6dc,1-age/12);
    }
}
