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
    private int page;
    FieldDesk(List<Component> notes) {
        super(Component.translatable("field.it.title"));
        this.notes=notes;
    }

    @Override protected void init() {
        int left=width/2-136, y=height/2+62;
        for (int i=0;i<3;i++) {
            int index=i;
            addRenderableWidget(Button.builder(Component.translatable("field.it.tab"+i), b -> page=index)
                    .bounds(left+69*i,y,67,20).build());
        }
        addRenderableWidget(Button.builder(Component.translatable("field.it.notes"), b ->
                minecraft.setScreen(new BookViewScreen(new BookViewScreen.BookAccess(notes)))).bounds(left+207,y,65,20).build());
    }

    @Override public void render(GuiGraphics g,int mouseX,int mouseY,float partial) {
        super.renderBackground(g,mouseX,mouseY,partial);
        int l=width/2-136,t=height/2-84;
        g.fill(l,t,l+272,t+144,0xff24302b);
        g.drawString(font, title,l+9,t+8,0xffffdf9c,false);
        if (page==0 && minecraft.player.level().dimension()==ThresholdTravel.LEVEL_ZERO) {
            OfficeInstrument.map(g,l+66,t+82,18,3);
            g.drawWordWrap(font,Component.translatable("field.it.map_help"),l+131,t+36,132,0xffe1e5d4);
            var pos=minecraft.player.blockPosition();
            g.drawString(font,"X "+pos.getX()+"   Z "+pos.getZ(),l+131,t+117,0xffffdc82,false);
        } else if (page == 0) {
            g.drawWordWrap(font, Component.translatable("field.it.map_base"), l+14, t+45, 244, 0xffe1e5d4);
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
        for (var widget : renderables) widget.render(g,mouseX,mouseY,partial);
    }
    @Override public boolean isPauseScreen() { return false; }
}
