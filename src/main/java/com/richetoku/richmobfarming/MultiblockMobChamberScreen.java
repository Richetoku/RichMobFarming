package com.richetoku.richmobfarming;

import com.richetoku.richcore.RichMobCaptureData;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/** Wide, non-overlapping control screen for the formed Big Mob Chamber. */
public final class MultiblockMobChamberScreen extends AbstractContainerScreen<MultiblockMobChamberMenu> {
    private Button powerButton;
    private int selectedSlot;
    public MultiblockMobChamberScreen(MultiblockMobChamberMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = MultiblockMobChamberMenu.WIDTH;
        imageHeight = MultiblockMobChamberMenu.HEIGHT;
        inventoryLabelX = 14;
        inventoryLabelY = 224;
    }
    @Override protected void init() {
        super.init();
        powerButton = addRenderableWidget(Button.builder(menu.powerMode().displayName(), button -> {
            if (minecraft != null && minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, 0);
        }).bounds(leftPos + 276, topPos + 8, 70, 20).build());
    }
    @Override protected void containerTick() { super.containerTick(); if (powerButton != null) powerButton.setMessage(menu.powerMode().displayName()); }
    @Override protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        g.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, 0xFF171A1E);
        g.fill(leftPos + 3, topPos + 3, leftPos + imageWidth - 3, topPos + imageHeight - 3, 0xFF2A2E34);
        panel(g, 8, 34, 340, 34);
        panel(g, 8, 76, 172, 70);
        panel(g, 8, 147, 172, 70);
        panel(g, 188, 76, 160, 141);
        for (int row=0;row<3;row++) for(int col=0;col<9;col++) {
            int lane=col+row*9, x=14+col*18, y=92+row*18;
            slot(g,x,y,lane==selectedSlot); renderLaneState(g,lane,x,y);
            slot(g,14+col*18,163+row*18,false);
        }
        for(int row=0;row<3;row++) for(int col=0;col<9;col++) slot(g,14+col*18,236+row*18,false);
        for(int col=0;col<9;col++) slot(g,14+col*18,294,false);
        int required=Math.max(1,menu.requiredRpm());
        int width=Math.min(328,328*Math.max(0,menu.availableRpm())/required);
        g.fill(leftPos+14,topPos+67,leftPos+342,topPos+72,0xFF0D0F12);
        if(width>0) g.fill(leftPos+14,topPos+67,leftPos+14+width,topPos+72,0xFFD12F36);
    }
    private void panel(GuiGraphics g,int x,int y,int width,int height){g.fill(leftPos+x,topPos+y,leftPos+x+width,topPos+y+height,0xFF111418);}
    private void slot(GuiGraphics g,int x,int y,boolean selected){g.fill(leftPos+x-1,topPos+y-1,leftPos+x+17,topPos+y+17,selected?0xFF76C893:0xFF454B55);g.fill(leftPos+x,topPos+y,leftPos+x+16,topPos+y+16,0xFF252A30);}
    private void renderLaneState(GuiGraphics g,int lane,int x,int y){
        ItemStack catcher=menu.chamber().getItem(lane); if(!RichMobCaptureData.isFilled(catcher))return;
        int progress=Math.min(14,menu.chamber().slotProgress(lane)*14/menu.cycleTicks());
        int color=menu.chamber().slotProcessing(lane)?0xFF78DC88:0xFFFF8C75;
        g.fill(leftPos+x+1,topPos+y+14,leftPos+x+15,topPos+y+16,0xFF111418);
        if(progress>0)g.fill(leftPos+x+1,topPos+y+14,leftPos+x+1+progress,topPos+y+16,color);
    }
    @Override protected void renderLabels(GuiGraphics g,int mouseX,int mouseY){
        g.drawString(font,title,10,10,0xFFF0F0F0,false);
        Component validation=Component.translatable(validationKey(menu.validationCode()));
        g.drawString(font,Component.translatable("gui.richmobfarming.multiblock.validation",validation),10,37,menu.formed()?0xFF74D680:0xFFFF7373,false);
        g.drawString(font,Component.translatable("gui.richmobfarming.multiblock.power",menu.powerSource().displayName(),menu.availableRpm(),menu.requiredRpm()),10,49,0xFFCCD2DA,false);
        Component load = Component.translatable("gui.richmobfarming.multiblock.stress_label").append(": ").append(String.valueOf(menu.stress()))
                .append(" · ").append(Component.translatable("gui.richmobfarming.multiblock.flux_rate_label")).append(": ").append(String.valueOf(menu.fePerTick())).append(" FE/t")
                .append(" · ").append(Component.translatable("gui.richmobfarming.multiblock.active_label")).append(": ").append(String.valueOf(menu.activeSlots()))
                .append(" · ").append(Component.translatable("gui.richmobfarming.multiblock.waiting_label")).append(": ").append(String.valueOf(menu.pausedSlots()));
        g.drawString(font,font.plainSubstrByWidth(load.getString(),334),10,59,0xFF9FA9B5,false);
        g.drawString(font,Component.translatable("gui.richmobfarming.multiblock.mob_slots"),14,80,0xFFE2E6EB,false);
        g.drawString(font,Component.translatable("gui.richmobfarming.multiblock.outputs"),14,151,0xFFE2E6EB,false);
        g.drawString(font,Component.translatable("container.inventory"),14,224,0xFFE2E6EB,false);
        renderSelected(g);
    }
    private void renderSelected(GuiGraphics g){
        ItemStack catcher=menu.chamber().getItem(selectedSlot); int x=196;
        g.drawString(font,Component.translatable("gui.richmobfarming.multiblock.selected",selectedSlot+1),x,82,0xFFE2E6EB,false);
        if(!RichMobCaptureData.isFilled(catcher)){g.drawString(font,Component.translatable("gui.richmobfarming.multiblock.empty_slot"),x,98,0xFF8E98A5,false);return;}
        Component name=RichMobCaptureData.displayName(catcher);
        g.drawString(font,font.plainSubstrByWidth(name.getString(),142),x,98,0xFFFFFFFF,false);
        g.drawString(font,Component.translatable("gui.richmobfarming.multiblock.requirement",menu.chamber().slotCost(selectedSlot)),x,114,0xFFFFC66D,false);
        int pct=Math.min(100,menu.chamber().slotProgress(selectedSlot)*100/menu.cycleTicks());
        g.drawString(font,Component.translatable("gui.richmobfarming.multiblock.progress",pct),x,128,0xFFB9C2CD,false);
        Component state=Component.translatable(menu.chamber().slotProcessing(selectedSlot)?"gui.richmobfarming.multiblock.processing":"gui.richmobfarming.multiblock.paused");
        g.drawString(font,state,x,142,menu.chamber().slotProcessing(selectedSlot)?0xFF78DC88:0xFFFF8C75,false);
        g.renderItem(catcher,x,160);
        g.drawString(font,Component.translatable("gui.richmobfarming.multiblock.cycles",menu.cycles()),x+22,164,0xFF9FA9B5,false);
        g.drawString(font,Component.translatable("gui.richmobfarming.multiblock.flux",menu.flux(),menu.fluxCapacity()),x,190,0xFF9FA9B5,false);
    }
    @Override public boolean mouseClicked(double mouseX,double mouseY,int button){
        if(button==1 && mouseX>=leftPos+14&&mouseX<leftPos+176&&mouseY>=topPos+92&&mouseY<topPos+146){
            int row=(int)((mouseY-(topPos+92))/18);
            int col=(int)((mouseX-(leftPos+14))/18);
            selectedSlot=col+row*9;
            return true;
        }
        return super.mouseClicked(mouseX,mouseY,button);
    }
    private static String validationKey(int code){return switch(code){case 0->"gui.richmobfarming.multiblock.valid";case 5->"gui.richmobfarming.multiblock.output_missing";case 6->"gui.richmobfarming.multiblock.too_many_outputs";case 7->"gui.richmobfarming.multiblock.output_on_front";default->"gui.richmobfarming.multiblock.incomplete";};}
    @Override public void render(GuiGraphics g,int mouseX,int mouseY,float partialTick){renderBackground(g,mouseX,mouseY,partialTick);super.render(g,mouseX,mouseY,partialTick);if(mouseX>=leftPos+14&&mouseX<leftPos+342&&mouseY>=topPos+67&&mouseY<topPos+72)g.renderTooltip(font,Component.translatable("gui.richmobfarming.multiblock.power_tooltip",menu.availableRpm(),menu.requiredRpm(),menu.fePerTick()),mouseX,mouseY);renderTooltip(g,mouseX,mouseY);}
}
