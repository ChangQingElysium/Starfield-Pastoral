package com.stardew.craft.client.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.stardew.craft.StardewCraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import java.util.Random;

/** The original always-front stage projection follows each spectator's own song clock. */
final class MermaidSongEffects {
    static final ResourceLocation SPRITES = ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID,
            "textures/gui/night_market/mermaid/temporary_sprites_1.png");
    private static final int[] SEA = {0x00ff00, 0x00ffff, 0xffa500, 0xff69b4};
    private static final int[] TAIL_COLORS = {SEA[2], SEA[1], SEA[0]};
    private static final int[] FISH = {177,161,129,145};
    private static final int[] PHASE = {0,4,3,2};
    private static final double[] RISE = {36.923,40,43.077,46.154};
    private final float[] bubbleX = new float[38];
    private final float[] sparkleX = new float[200], sparkleY = new float[200];

    MermaidSongEffects(long seed) {
        var random = new Random(seed);
        for (int i=0; i<bubbleX.length; i++) bubbleX[i]=random.nextFloat();
        for (int i=0; i<sparkleX.length; i++) {
            // Keep the centre free for the performers, like getRandomPositionOnScreenNotOnMap.
            float edge = random.nextFloat()*.25f;
            sparkleX[i]=random.nextBoolean() ? edge : 1-edge;
            sparkleY[i]=random.nextFloat();
        }
    }

    void render(GuiGraphics g, double t) {
        if (t<30 || t>=67.71) return;
        float scale=g.guiHeight()/180f;
        int h=180, w=Math.round(g.guiWidth()/scale);
        float dark=envelope(t,30,52.308);
        g.pose().pushPose();
        g.pose().scale(scale,scale,1);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        try {
            if (dark>0) {
                g.fill(0,0,w,h,Math.round(255*dark)<<24);
                for (int row=0;row<4;row++) {
                    int dir=(row&1)==0 ? -1 : 1;
                    int shift=(int)(t*1000/24%112)*dir;
                    int y=row*h/4+h/16;
                    for (int x=shift-224;x<w+112;x+=112) {
                        sprite(g,x,y,144,32,112,48,SEA[row],dark,false);
                        sprite(g,x+28,y+h/8+(int)(16*Math.sin(t+PHASE[row])),FISH[row],0,16,16,0xffffff,dark,dir>0);
                    }
                }
                int frame=(int)(t/.769)%2;
                sprite(g,w/2-28+(int)(32*Math.sin(t)),h/2-35+(int)(16*Math.cos(2*t+Math.PI/2)),
                        frame*57,0,57,70,0xffffff,dark,false);
                for (int i=0;i<RISE.length;i++) {
                    double age=t-RISE[i];
                    if (age<0 || age>(h+53)/60.0) continue;
                    int f=(int)(age/.192)%4;
                    sprite(g,((i&1)==0?w/4:3*w/4)+(int)(8*Math.sin(Math.PI*age)),
                            h-(int)(60*age),67+(f==3?1:f)*24,189,24,53,0xffffff,1,false);
                }
                for (int i=0;i<bubbleX.length;i++) {
                    double age=t-(27.692+.76923*i);
                    if (age<0 || age>(h+8)/25.0) continue;
                    int x=(int)(bubbleX[i]*(w-8));
                    sprite(g,x+(int)(6*Math.sin(4*t+x*4)),h-(int)(age*25),132,20,8,8,0xffffff,dark,false);
                }
            }
            for (int side=0;side<2;side++) {
                float alpha=envelope(t,side==0?58.462:60,64.615);
                if (alpha<=0) continue;
                for (int i=0;i<3;i++) {
                    int x=side==0?w/2-88-i*9:w/2+72+i*9;
                    int y=26+i*39;
                    sprite(g,x,y,192,0,16,32,0xffffff,alpha,side==1);
                    sprite(g,x,y,208,0,16,32,TAIL_COLORS[i],alpha,side==1);
                }
            }
            sprite(g,w/2-28,h-54,57*((int)(t/.769)%2),0,57,70,0xffffff,envelope(t,61.538,64.615),false);
            if (t>=64.808) {
                for (int i=0;i<sparkleX.length;i++) {
                    double age=t-64.808-i*.01;
                    if (age>=0 && age<.9) sprite(g,(int)(w*sparkleX[i])-8,(int)(h*sparkleY[i])-6,
                            (int)(age*10)*16,146,16,13,0xffffff,1,false);
                }
            }
        } finally {
            g.setColor(1,1,1,1);
            RenderSystem.disableBlend();
            g.pose().popPose();
        }
    }

    private static float envelope(double t,double in,double out) {
        return Mth.clamp((float)Math.min((t-in)*.6,1-(t-out)*.6),0,1);
    }

    private static void sprite(GuiGraphics g,int x,int y,int u,int v,int w,int h,int rgb,float alpha,boolean flip) {
        if (alpha<=0) return;
        g.setColor((rgb>>16&255)/255f,(rgb>>8&255)/255f,(rgb&255)/255f,alpha);
        // Mirror the sampled texels while retaining the front-facing GUI quad.
        g.blit(SPRITES, x, y, w, h, (float) (flip ? u+w : u), (float) v,
                flip ? -w : w, h, 512, 640);
    }
}
