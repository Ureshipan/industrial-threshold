package dev.industrialthreshold.client;

import dev.industrialthreshold.core.IndustrialThreshold;
import dev.industrialthreshold.expedition.ThresholdTravel;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

final class FieldDesk extends Screen {
    private final List<Component> notes;
    private int page = 4;
    private int diagram;
    private Button recall;
    private Button evacuate;
    private Button diagrams;
    private Button objectiveButton;
    FieldDesk(List<Component> notes) {
        super(Component.translatable("field.it.title"));
        this.notes=notes;
    }

    @Override protected void init() {
        int left=width/2-136, y=height/2+62;
        objectiveButton = addRenderableWidget(Button.builder(Component.translatable("mission.it.title"), b -> page=4)
                .bounds(left+158,height/2-81,108,18).build());
        diagrams = addRenderableWidget(Button.builder(Component.translatable("field.it.assembly"), b -> {
            if (page == 3) diagram = (diagram+1)%4;
            page = 3;
        }).bounds(left+158,height/2-81,108,18).build());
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
            addRenderableWidget(Button.builder(Component.translatable("field.it.tab"+i), b -> page=index)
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
        if (page == 4) {
            g.renderItem(IndustrialThreshold.JOURNAL.toStack(), l+12,t+34);
            g.drawString(font,Component.translatable("mission.it.title"),l+35,t+39,0xffffdc82,false);
            g.drawWordWrap(font,mission,l+14,t+60,244,0xffe6e7d3);
        } else if (page==0 && OfficeInstrument.mapped(minecraft.player.level())) {
            OfficeInstrument.map(g,l+66,t+82,18,3);
            g.drawWordWrap(font,Component.translatable("field.it.map_help"),l+131,t+23,132,0xffe1e5d4);
            var pos=minecraft.player.blockPosition();
            g.drawString(font,"X "+pos.getX()+"   Z "+pos.getZ(),l+131,t+131,0xffffdc82,false);
        } else if (page == 0) {
            g.drawWordWrap(font, Component.translatable("field.it.map_base"), l+14, t+45, 244, 0xffe1e5d4);
        } else if (page == 3) {
            drawAssembly(g, l, t);
        } else {
            boolean danger=page==2;
            boolean encountered=notes.stream().anyMatch(c -> c.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents label
                    && label.getKey().equals("field.it.encountered"));
            ItemStack[] icons=danger?new ItemStack[]{IndustrialThreshold.ANCHOR.toStack(),IndustrialThreshold.JOURNAL.toStack()}
                    :new ItemStack[]{IndustrialThreshold.THRESHOLD.toStack(),IndustrialThreshold.SCANNER.toStack(),IndustrialThreshold.LAB.toStack()};
            for (int i=0;i<icons.length;i++) {
                int y=t+27+i*39;
                if (!danger && i == 0) {
                    for (int row = 0; row < 3; row++) {
                        for (int offset : new int[]{0, 14})
                            g.fill(l+8+offset, y+row*7, l+14+offset, y+row*7+6, 0xffc1c4c2);
                    }
                    g.fill(l+15,y,l+21,y+6,0xffc78154);
                    g.fill(l+15,y+21,l+21,y+27,0xff4e9094);
                } else g.renderItem(icons[i],l+10,y);
                String key=danger?(i==0?"safety":encountered?"encountered":"unknown"):"step"+i;
                g.drawWordWrap(font,Component.translatable("field.it."+key),l+34,y,228,0xffe6e7d3);
            }
        }
        var dimension = minecraft.player.level().dimension();
        boolean inField = dimension == ThresholdTravel.LEVEL_ZERO || dimension == ThresholdTravel.LEVEL_ONE
                || dimension == dev.industrialthreshold.expedition.OriginOperation.ORIGIN
                || dev.industrialthreshold.expedition.DeepSurvey.of(dimension) != null;
        recall.visible = page == 4 && inField && dimension != ThresholdTravel.LEVEL_ONE;
        evacuate.visible = page == 4 && inField;
        objectiveButton.visible = page == 0 || page == 2;
        diagrams.visible = page == 1 || page == 3;
        diagrams.setMessage(Component.translatable(page == 3 ? "field.it.next_plan" : "field.it.assembly"));
        for (var widget : renderables) widget.render(g,mouseX,mouseY,partial);
    }
    private void drawAssembly(GuiGraphics g, int left, int top) {
        int x = left + 17, y = top + 47;
        g.drawString(font, Component.translatable(diagram == 3 ? "origin.it.plan" : diagram == 2 ? "deep.it.pump" : diagram == 1 ? "field.it.bench" : "field.it.arch"),
                left+10, top+28, 0xffffdc82, false);
        if (diagram == 3) {
            for (int col = 0; col < 3; col++) {
                int xx = x + col*18;
                g.renderItem(IndustrialThreshold.CROWN.toStack(),xx,y);
                g.renderItem((col == 1 ? IndustrialThreshold.DRILL.toStack() : IndustrialThreshold.COIL.toStack()),xx,y+18);
                g.renderItem(IndustrialThreshold.BUS.toStack(),xx,y+36);
            }
        } else if (diagram == 2) {
            g.renderItem(IndustrialThreshold.STRAINER.toStack(),x+18,y);
            g.renderItem(IndustrialThreshold.RELAY.toStack(),x+18,y+18);
            g.renderItem(new ItemStack(net.minecraft.world.item.Items.WATER_BUCKET),x+18,y+36);
        } else if (diagram == 1) {
            g.renderItem(IndustrialThreshold.LAB.toStack(), x, y);
            g.renderItem(IndustrialThreshold.SAMPLE_BENCH.toStack(), x+18, y);
        } else {
            var support = IndustrialThreshold.BUS.toStack();
            for (int row = 0; row < 3; row++) {
                g.renderItem(support, x, y+row*18);
                g.renderItem(support, x+36, y+row*18);
            }
            g.renderItem(IndustrialThreshold.COIL.toStack(), x+18, y);
            g.renderItem(IndustrialThreshold.THRESHOLD.toStack(), x+18, y+54);
        }
        g.drawWordWrap(font, Component.translatable(diagram == 3 ? "origin.it.plan_help" : diagram == 2 ? "deep.it.pump_help" : diagram == 1 ? "field.it.bench_help_plan" : "field.it.arch_help"),
                left+89, y+2, 171, 0xffe6e7d3);
    }

    @Override public boolean isPauseScreen() { return false; }
}
