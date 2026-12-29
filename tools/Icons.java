import java.awt.*;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import java.io.File;
import java.util.Random;
import static java.lang.Math.*;

// Draw original 32 px glyphs on an integer grid. Rebuild with java tools/Icons.java.
class Icons {
    static BufferedImage img=new BufferedImage(32*11,32,2);
    static Graphics2D g=img.createGraphics();
    static int[] ink={0xffb451,0xff5b13,0xffde83,0x62ffcf,0x32dfff,0x9da7ff,0xffe997,0xe7ffa2,0xffc855,0x97e3ff,0xff8644};
    static void box(int c,int x,int y,int w,int h){g.setColor(new Color(c));g.fillRect(x,y,w,h);}
    static void poly(int c,int...xy){
        Polygon p=new Polygon();
        for(int j=0;j<xy.length;j+=2)p.addPoint(xy[j],xy[j+1]);
        g.setColor(new Color(c));g.fillPolygon(p);
    }
    static void swirl(int x,int y,double a,double size,int c,double curl) {
        for(int i=0;i<90;i++){
            double t=i/90.,r=size*(1-t),u=a+t*curl;
            int w=(int)(size*.32*sin(t*PI));
            box(c,x+(int)round(r*cos(u))-w/2,y+(int)round(r*sin(u))-w/2,w+1,w+1);
        }
    }
    static void dragon(boolean sea){
        int a=sea?0x154cc4:0x83361d,b=sea?0x13a5ef:0xcc6929,c=sea?0x9dffff:0xffcf6a;
        swirl(17,18,3.67,12,a,-5.7);
        swirl(17,18,3.69,11,b,-5.3);
        poly(a,4,6,14,10,10,4,19,9,26,11,29,16,25,20,24,16,17,15,26,23,18,22,12,17,4,18,10,13);
        poly(b,5,7,17,11,13,6,20,10,26,12,28,16,22,14,15,15,10,18,14,13);
        poly(c,8,8,17,11,14,6,21,11,26,11,28,14,24,12,18,13);
        box(0x130d29,18,12,5,3);box(0xffde25,19,12,3,2);
        box(0xfffbe5,25,16,2,3);box(c,20,20,5,1);
        box(c,6,19,2,4);box(c,8,23,3,2);box(c,11,25,6,1);
        box(b,4,11,4,1);box(b,9,13,3,1);
    }
    static void flame(){
        poly(0xb51603,5,4,18,9,13,4,25,10,22,12,28,15,23,21,28,24,14,27,18,24,4,24,9,19,4,15,12,15);
        poly(0xff6403,7,6,24,11,17,12,28,15,24,19,17,19,26,23,9,26,14,21,5,16,18,18);
        poly(0xffd500,6,9,24,14,27,17,18,15,11,16,20,20,24,22,7,24,14,21,7,19,16,19);
        box(0xffffaf,19,14,5,2);box(0xffffaf,11,22,8,1);box(0xff9a0e,5,12,3,1);
    }
    static void bolt(){
        for(int i=0;i<7;i++){
            double a=i*PI*2/7;
            for(int j=0;j<12;j++){
                int x=15+(int)round(j*cos(a)-sin(a)*(j%4-2)),y=15+(int)round(j*sin(a)+cos(a)*(j%4-2));
                box(0x2452cc,x-1,y-1,4,4);box(0x67ecff,x,y,2,2);
            }
        }
        poly(0xffffff,17,4,10,17,15,17,12,27,23,13,17,13,21,4);
    }
    static void cage(){
        for(int i=0;i<5;i++){
            int y=7+i*4;
            box(0x997147,6,y,20,3);box(0xffca54,7,y,18,1);
            for(int x:new int[]{5,23}){box(0xffa536,x,y-1,4,4);box(0xffffbb,x,y-1,3,3);}
        }
        box(0xffed96,14,6,2,19);box(0xffed96,18,6,1,19);
    }
    static void wind(){
        for(int j=0;j<3;j++){
            swirl(15,15,2.1*j,12,0x15979c,4.4);
            swirl(15,15,2.1*j,11,0xabffe4,4.1);
        }
    }
    public static void main(String[] args)throws Exception{
        for(int i=0;i<11;i++){
            int c=ink[i];
            box(0x090819,0,0,32,32);box(c,2,2,28,28);
            box(0xfff5d4,2,2,10,1);box(0xfff5d4,27,29,3,1);
            g.setPaint(new GradientPaint(8,3,new Color(0x25203f),20,28,new Color(0x070715)));
            g.fillRect(3,3,26,26);
            Random rand=new Random(i);
            for(int j=0;j<43;j++)box(0x38304b,4+rand.nextInt(24),4+rand.nextInt(24),1,1);
            g.setClip(3,3,26,26);
            switch(i){
                case 0,4 -> dragon(i==4);
                case 1 -> flame();
                case 2 -> cage();
                case 3 -> wind();
                case 5 -> bolt();
                case 6 -> {
                    int[] colors={0xff6024,0xffcc5c,0x68ffe4,0x0daaff,0xbe95ff};
                    for(int j=0;j<5;j++)swirl(15,15,j*PI*.4,12,colors[j],2.8);
                    poly(0xfffddd,15,8,17,14,24,16,17,17,15,24,14,17,8,16,14,14);
                }
                case 7 -> {
                    wind();poly(0xffcc51,6,23,24,5,27,8,9,26);
                    box(0xffffff,23,5,4,4);box(0xffffff,6,23,4,4);
                }
                default -> {
                    if(i==10)cage();else dragon(i==9);
                    g.clip(new Polygon(new int[]{3,29,29},new int[]{29,3,29},3));
                    box(0x110a20,3,3,26,26);
                    if(i==9)bolt();else flame();
                    for(int j=3;j<29;j++)box(0xfff9cf,j,31-j,2,2);
                }
            }
            g.setClip(null);g.translate(32,0);
        }
        File d=new File("src/main/resources/assets/hiruzencagefire/textures/fx");
        d.mkdirs();
        ImageIO.write(img,"png",new File(d,"skills.png"));
        BufferedImage white=new BufferedImage(2,2,2);
        white.createGraphics().fillRect(0,0,2,2);
        ImageIO.write(white,"png",new File(d,"white.png"));
    }
}
