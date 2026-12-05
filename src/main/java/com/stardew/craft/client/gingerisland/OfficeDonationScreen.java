package com.stardew.craft.client.gingerisland;

import com.stardew.craft.inventory.FarmBackpack;

import com.stardew.craft.client.gui.common.BackpackSlotArt;

import com.stardew.craft.client.gui.common.sdv.SdvUi;
import com.stardew.craft.menu.SdvItemGrabLayout;
import com.stardew.craft.client.gui.common.*;
import com.stardew.craft.gingerisland.OfficeDonations;
import com.stardew.craft.gingerisland.OfficeDonations.Panel;
import com.stardew.craft.sound.ModSounds;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.client.event.ClientTickEvent;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid="stardewcraft", value=Dist.CLIENT)
public final class OfficeDonationScreen extends Screen implements StardewGuiContentSize {
    private static final ResourceLocation ART=new ResourceLocation("stardewcraft","textures/gui/field_office_donation.png");
    private static final int[] X={19,36,53,19,36,53,103,103,103,154,156};
    private static final int[] Y={45,45,45,28,28,28,12,32,52,9,39};
    private static Screen question;
    private static Panel menu;
    private Panel board;
    private int selected=-1, time, animationGroup=-1, animationUntil;

    private OfficeDonationScreen(Panel panel) {
        super(Component.translatable("stardewcraft.snail.choice.0"));
        board=panel;
    }
    static void action(Panel panel,int act,int index,int slot) {
        PacketDistributor.sendToServer(new OfficeDonations.Action(panel.token(),act,index,slot));
    }
    public static void show(Panel p) {
        var mc=Minecraft.getInstance();
        if(mc.player==null) return;
        if (p.page()==OfficeDonations.SURVEY_PROMPT || p.page()==OfficeDonations.SURVEY_QUESTION) {
            boolean flower = p.pieces()==0;
            boolean prompt = p.page()==OfficeDonations.SURVEY_PROMPT;
            String prefix = "stardewcraft.snail.survey.";
            String key = prompt ? (flower ? "Prompt_LeftPlant" : "Prompt_RightPlant")
                    : (flower ? "PurpleFlower_Question" : "PurpleStarfish_Question");
            List<Component> options = new ArrayList<>();
            int first = flower ? 18 : 11;
            if (prompt) {
                options.add(Component.translatable(prefix+"Yes"));
                options.add(Component.translatable(prefix+"Notyet"));
            } else {
                for (int i=first; i<=(flower ? 24 : 18); i++) options.add(Component.literal(Integer.toString(i)));
                options.add(Component.translatable(prefix+"cancel"));
            }
            menu=p;
            var dialog=StardewConfirmDialogScreen.createQuestionDialog(StardewQuestionDialogSpec.of(
                    Component.translatable(prefix+key),options,index -> {
                        menu=null;
                        question=null;
                        boolean cancel=index<0 || index>=options.size()-1;
                        action(p,cancel ? OfficeDonations.CLOSE : OfficeDonations.SURVEY_QUESTION,
                                prompt ? -1 : first+index,-1);
                    },-1));
            if (prompt) dialog.withIllustration(new ResourceLocation("stardewcraft",
                    "textures/gui/survey_"+(flower ? "flower" : "starfish")+".png"),16,flower ? 17 : 16);
            question=dialog;
            mc.setScreen(dialog);
        } else if(p.page()==OfficeDonations.TALK) {
            var actions=new ArrayList<Integer>();
            var labels=new ArrayList<Component>();
            for(int i=0;i<4;i++) {
                if(i==1 && p.rewards().isEmpty() || i==2 && p.pieces()==OfficeDonations.ALL) continue;
                actions.add(List.of(OfficeDonations.DONATE,OfficeDonations.COLLECT,OfficeDonations.HINT,OfficeDonations.CLOSE).get(i));
                labels.add(Component.translatable("stardewcraft.snail.choice."+i));
            }
            menu=p;
            question=StardewConfirmDialogScreen.createQuestionDialog(StardewQuestionDialogSpec.of(Component.empty(),labels,index->{
                menu=null;
                question=null;
                action(p,index>=0 && index<actions.size()?actions.get(index):OfficeDonations.CLOSE,-1,-1);
            },-1));
            mc.setScreen(question);
        } else if (p.page() == OfficeDonations.COLLECT) {
            if (mc.screen instanceof OfficeRewardScreen rewards && rewards.accepts(p)) rewards.update(p);
            else mc.setScreen(new OfficeRewardScreen(p));
        } else if(mc.screen instanceof OfficeDonationScreen open && open.board.token().equals(p.token())) {
            int previous=open.board.pieces();
            open.board=p;
            if(previous!=p.pieces()) {
                mc.player.playSound(ModSounds.NEW_ARTIFACT.get(),1,1);
                int[] masks={63,448,512,1024};
                for(int i=0;i<masks.length;i++) if((previous&masks[i])!=masks[i] && (p.pieces()&masks[i])==masks[i]) {
                    open.animationGroup=i;
                    open.animationUntil=open.time+30;
                }
            }
        } else {
            mc.setScreen(new OfficeDonationScreen(p));
            mc.player.playSound(ModSounds.BIG_SELECT.get(),1,1);
        }
    }
    @SubscribeEvent public static void questionTick(ClientTickEvent.Post event) {
        if(menu==null) return;
        var mc=Minecraft.getInstance();
        if(mc.player==null || mc.screen!=question) {
            if(mc.player!=null) action(menu,OfficeDonations.CLOSE,-1,-1);
            question=null;menu=null;
        } else if(mc.player.tickCount%20==0) action(menu,OfficeDonations.KEEP,-1,-1);
    }
    @Override public void tick() {
        if(selected>=0 && !wanted(minecraft.player.getInventory().getItem(selected))) selected=-1;
        if(++time%20==0) action(board,OfficeDonations.KEEP,-1,-1);
    }
    @Override public boolean isPauseScreen(){return false;}
    private static final SdvItemGrabLayout LAYOUT = SdvItemGrabLayout.inventoryOnly(118);
    private static final int ART_X = (SdvItemGrabLayout.MENU_WIDTH - 204) / 2, ART_Y = 25;
    @Override public int minimumCanvasWidth(){return LAYOUT.okX() + 16 + 12;}
    @Override public int minimumCanvasHeight(){return LAYOUT.height() + 12;}
    private int left(){return (width - LAYOUT.okX() - 16) / 2;}
    private int top(){return (height - LAYOUT.height()) / 2;}
    private static boolean hit(double x,double y,int left,int top,int size){
        return SdvUi.inside(x,y,left,top,size,size);
    }
    private boolean wanted(ItemStack stack){
        for(int i=0;i<11;i++) if((board.pieces()&(1<<i))==0 && stack.is(OfficeDonations.bone(i))) return true;
        return false;
    }
    // The shared grid draws the three backpack rows first and the Minecraft hotbar last.
    private static int inventorySlot(int cell){return (cell + 9) % 36;}

    private void drawStack(GuiGraphics g, ItemStack stack, int x, int y, boolean faded) {
        if (stack.isEmpty()) return;
        g.enableScissor(x, y, x+16, y+16);
        try {
            g.pose().pushPose();
            g.pose().translate(x+1, y+1, 0);
            g.pose().scale(.875f, .875f, 1);
            g.renderItem(stack, 0, 0);
            g.pose().popPose();
            g.renderItemDecorations(font, stack, x, y);
            if (faded) g.fill(x, y, x+16, y+16, 350, 0xA6EAB57A);
        } finally {
            g.disableScissor();
        }
    }
    /** FieldOfficeMenu.drawHighlightedSquare source rectangles per held bone family. */
    private static int highlightU(int slot){
        int id=switch(slot){case 0,2->823;case 1->824;case 3->822;case 4->821;case 5->820;case 6,7->826;case 8->825;case 9->827;default->828;};
        return id<=824?119:id<=826?138:id==827?157:176;
    }
    @Override public void render(GuiGraphics g,int mx,int my,float dt) {
        super.render(g,mx,my,dt);
        int x=left(),y=top(); ItemStack tip=ItemStack.EMPTY;
        // dialogueBox reserves 16 units above its visible frame for the scroll.
        SdvUi.dialogueBox(g,x,y-4,LAYOUT.width(),LAYOUT.inventoryBoxY()+4-SdvItemGrabLayout.BOX_GAP);
        SdvUi.scrollTitle(g,getTitle(),x+LAYOUT.width()/2,y+4,LAYOUT.width()-16);
        int ax=x+ART_X, ay=y+ART_Y;
        g.blit(ART,ax,ay,0,0,204,80,204,110);
        SdvItemGrabArt.drawInventoryFrame(g,x,y,LAYOUT);
        SdvItemGrabArt.drawInventoryTiles(g,x,y,LAYOUT);
        int batY=animationGroup==2 && time<animationUntil?(int)(3*Math.sin((animationUntil-time)*.65)):0;
        g.blit(ART,ax+164,ay+3+batY,68,84,30,20,204,110);
        for(int i=0;i<11;i++){
            var stack=OfficeDonations.bone(i).getDefaultInstance();
            int sx=ax+X[i],sy=ay+Y[i];
            if((board.pieces()&(1<<i))!=0) g.renderItem(stack,sx,sy);
            else if(selected>=0 && minecraft.player.getInventory().getItem(selected).is(stack.getItem()))
                g.blit(ART,sx-1,sy-1,highlightU(i),86,18,18,204,110);
            if(hit(mx,my,sx,sy,16))tip=stack;
        }
        if(time<animationUntil) {
            if(animationGroup==0)g.blit(ART,ax+60,ay+9,0,81,37,29,204,110);
            if(animationGroup==1 && time%12<6)g.blit(ART,ax+121,ay+58,47,84,19,19,204,110);
            if(animationGroup==3)g.blit(ART,ax+177,ay+35,100,89,18,7,204,110);
        }
        for(int cell=0;cell<36;cell++){
            int i=inventorySlot(cell);
            int sx=x+LAYOUT.playerSlotX(cell),sy=y+LAYOUT.playerSlotY(cell);
            if (BackpackSlotArt.draw(g, i, sx, sy, 16)) continue;
            var stack=minecraft.player.getInventory().getItem(i);
            if(i==selected) continue; // lifted onto the cursor, like MenuWithInventory.heldItem
            drawStack(g,stack,sx,sy,!wanted(stack));
            if(hit(mx,my,sx,sy,16))tip=stack;
        }
        SdvItemGrabArt.drawOk(g,x+LAYOUT.okX(),y+LAYOUT.okY());
        if(selected>=0){
            var held=minecraft.player.getInventory().getItem(selected);
            g.pose().pushPose();
            g.pose().translate(0,0,300);
            drawStack(g,held,mx+3,my+3,false);
            g.pose().popPose();
        } else if(!tip.isEmpty())g.renderTooltip(font,tip,mx,my);
    }
    @Override public boolean mouseClicked(double mx,double my,int button){
        if(button!=0)return super.mouseClicked(mx,my,button);
        int x=left(),y=top();
        if(hit(mx,my,x+LAYOUT.okX(),y+LAYOUT.okY(),16)){onClose();return true;}
        for(int cell=0;cell<36;cell++)if(hit(mx,my,x+LAYOUT.playerSlotX(cell),y+LAYOUT.playerSlotY(cell),16)){
            int i=inventorySlot(cell);
            selected=!FarmBackpack.locked(minecraft.player,i) && wanted(minecraft.player.getInventory().getItem(i))?i:-1;
            return true;
        }
        for(int i=0;i<11;i++)if(selected>=0 && hit(mx,my,x+ART_X+X[i],y+ART_Y+Y[i],16)){
            action(board,OfficeDonations.DONATE,i,selected);return true;
        }
        return false;
    }
    @Override public void onClose(){action(board,OfficeDonations.CLOSE,-1,-1);super.onClose();}
}
