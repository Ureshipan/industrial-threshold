package dev.industrialthreshold.client;

import dev.industrialthreshold.core.IndustrialThreshold;
import dev.industrialthreshold.expedition.ThresholdTravel;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import net.minecraft.network.chat.Component;

final class FieldDesk extends Screen {
    private final List<Component> notes;
    private int page = 4;
    private final int guideStage;
    private int missionSlice;
    private Button nextMission;
    private Button recall;
    private Button evacuate;

    private Button objectiveButton;
    FieldDesk(List<Component> notes, int guideStage) {
        super(Component.translatable("field.it.title"));
        this.notes=notes;
        this.guideStage=guideStage;
    }

    static void open(dev.industrialthreshold.expedition.JournalPages payload) {
        var mc = net.minecraft.client.Minecraft.getInstance();
        var desk = new FieldDesk(payload.pages(),payload.guideStage());
        var manual = new FieldManual(desk,payload.guideStage());
        mc.setScreen(mc.player != null && manual.selectHeld(mc.player.getOffhandItem()) ? manual : desk);
    }

    @Override protected void init() {
        int left=width/2-136, y=height/2+62;
        objectiveButton = addRenderableWidget(Button.builder(Component.translatable("mission.it.title"), b -> page=4)
                .bounds(left+158,height/2-81,108,18).build());
        nextMission = addRenderableWidget(Button.builder(Component.translatable("manual.it.more"), b -> missionSlice++)
                .bounds(left+162,height/2-63,101,16).build());
        recall = addRenderableWidget(Button.builder(Component.translatable("field.it.recall"), b -> requestReturn(false))
                .bounds(left+8, height/2+37, 124, 20).build());
        evacuate = addRenderableWidget(Button.builder(Component.translatable("field.it.evacuate"), b ->
                minecraft.setScreen(new net.minecraft.client.gui.screens.ConfirmScreen(confirmed -> {
                    if (confirmed) requestReturn(true);
                    else minecraft.setScreen(this);
                }, Component.translatable("field.it.evacuate"), Component.translatable("field.it.evac_cost"))))
                .bounds(left+140, height/2+37, 124, 20).build());
        for (int i=0;i<3;i++) {
            int index=i;
            addRenderableWidget(Button.builder(Component.translatable("field.it.tab"+i), b -> {
                if (index == 1) minecraft.setScreen(new FieldManual(this,guideStage));
                else page=index;
            })
                    .bounds(left+69*i,y,67,20).build());
        }
        addRenderableWidget(Button.builder(Component.translatable("field.it.notes"), b ->
                minecraft.setScreen(new BookViewScreen(new BookViewScreen.BookAccess(notes)))).bounds(left+207,y,65,20).build());
    }

    private void requestReturn(boolean emergency) {
        net.neoforged.neoforge.network.PacketDistributor.sendToServer(new dev.industrialthreshold.expedition.JournalRecall(emergency));
        onClose();
    }

    @Override public void render(GuiGraphics g,int mouseX,int mouseY,float partial) {
        super.renderBackground(g,mouseX,mouseY,partial);
        int l=width/2-136,t=height/2-84;
        g.fill(l,t,l+272,t+144,0xff24302b);
        g.drawString(font, title,l+9,t+8,0xffffdf9c,false);
        var mission = notes.getLast();
        var lines = font.split(mission,244);
        int rows = Math.max(1,52/font.lineHeight);
        int slices = Math.max(1,(lines.size()+rows-1)/rows);
        nextMission.visible = page == 4 && slices>1;
        missionSlice = Math.floorMod(missionSlice,slices);
        if (page == 4) {
            g.renderItem(IndustrialThreshold.JOURNAL.toStack(), l+12,t+34);
            g.drawString(font,Component.translatable("mission.it.title"),l+35,t+39,0xffffdc82,false);
            for (int row=0;row<rows && row+missionSlice*rows<lines.size();row++)
                g.drawString(font,lines.get(row+missionSlice*rows),l+14,t+58+row*font.lineHeight,0xffe6e7d3,false);
        } else if (page==0 && OfficeInstrument.mapped(minecraft.player.level())) {
            OfficeInstrument.map(g,l+66,t+82,18,3);
            g.drawWordWrap(font,Component.translatable("field.it.map_help"),l+131,t+23,132,0xffe1e5d4);
        } else if (page == 0) {
            g.drawWordWrap(font, Component.translatable("field.it.map_base"), l+14, t+45, 244, 0xffe1e5d4);

        } else {
            boolean encountered=notes.stream().anyMatch(c -> c.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents label
                    && label.getKey().equals("field.it.encountered"));
            g.renderItem(IndustrialThreshold.JOURNAL.toStack(),l+10,t+32);
            g.drawWordWrap(font,Component.translatable("field.it.safety"),l+36,t+32,220,0xffe6e7d3);
            g.drawWordWrap(font,Component.translatable(encountered ? "field.it.encountered" : "field.it.unknown"),
                    l+36,t+82,220,0xffe6e7d3);
        }
        if (page == 0) {
            String facing = minecraft.player.getDirection().getSerializedName();
            g.drawString(font,Component.translatable("bearing.it.facing",Component.translatable("bearing.it."+facing)),
                    l+131,t+128,0xffffdc82,false);
        }
        var dimension = minecraft.player.level().dimension();
        boolean inField = dimension == ThresholdTravel.LEVEL_ZERO || dimension == ThresholdTravel.LEVEL_ONE
                || dimension == dev.industrialthreshold.expedition.OriginOperation.ORIGIN
                || dev.industrialthreshold.expedition.DeepSurvey.of(dimension) != null;
        recall.visible = page == 4 && inField && dimension != ThresholdTravel.LEVEL_ONE;
        evacuate.visible = page == 4 && inField;
        objectiveButton.visible = page == 0 || page == 2;
        for (var widget : renderables) widget.render(g,mouseX,mouseY,partial);
    }
    @Override public boolean isPauseScreen() { return false; }
}
