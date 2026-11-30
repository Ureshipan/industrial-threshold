package dev.industrialthreshold.client;

import dev.industrialthreshold.core.IndustrialThreshold;
import dev.industrialthreshold.core.ExpeditionSounds;
import net.minecraft.sounds.SoundEvent;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** Each row in a drawing is a physical row of blocks, viewed from the side. */
final class FieldManual extends Screen {
    private static final String ARCH = "power_plinth induction_winding power_plinth/power_plinth . power_plinth/power_plinth . power_plinth/. threshold_i .";
    private static final String LAB = "laboratory sample_bench";
    private static final String PUMP = "sample_strainer/survey_relay/minecraft:water_bucket";
    private static final String NODE = "discharge_head discharge_head discharge_head/induction_winding survey_drill induction_winding/power_plinth power_plinth power_plinth";

    private record Entry(String id, int stage, String drawing) {
        ItemStack icon() { return stack(id); }
    }
    private static Entry entry(String id, int stage) { return new Entry(id,stage,id); }
    private static final List<Entry> ENTRIES = List.of(
            new Entry("threshold_i",0,ARCH), new Entry("power_plinth",0,ARCH), new Entry("induction_winding",0,ARCH),
            entry("field_scanner",0), entry("expedition_journal",0), entry("energy_port",0),
            new Entry("laboratory",1,LAB), new Entry("sample_bench",1,LAB), entry("anomaly_sample",1),
            entry("phase_crystal",2), entry("gateway",2), entry("anchor_i",2), entry("phase_suppressor",2),
            entry("survey_relay",3), entry("survey_drill",3), entry("thermal_pipe",3),
            new Entry("sample_strainer",4,PUMP), new Entry("discharge_head",5,NODE), new Entry("origin_console",5,NODE),
            entry("office_wallpaper",9), entry("office_carpet",9), entry("office_ceiling",9), entry("office_tube",9),
            entry("service_cabinet",9), entry("debug_source",9), entry("debug_sink",9));
    private final Screen parent;
    private final int stage;
    private final List<Entry> entries;
    private Entry selected;
    private int offset;
    private boolean checking;
    private int layers;
    private long lastPreview = -20;

    FieldManual(Screen parent, int stage) {
        super(Component.translatable("manual.it.title"));
        this.parent = parent;
        this.stage = stage;
        var player = net.minecraft.client.Minecraft.getInstance().player;
        entries = ENTRIES.stream().filter(e -> e.stage <= stage || player != null &&
                player.getInventory().contains(e.icon())).toList();
    }

    boolean selectHeld(ItemStack held) {
        selected = entries.stream().filter(e -> held.is(e.icon().getItem()) && !e.id.equals("expedition_journal")).findFirst().orElse(null);
        if (selected != null) offset = entries.indexOf(selected) / 4 * 4;
        return selected != null;
    }

    private static ItemStack stack(String id) {
        var key = id.contains(":") ? ResourceLocation.parse(id) : ResourceLocation.fromNamespaceAndPath(IndustrialThreshold.ID,id);
        return BuiltInRegistries.ITEM.get(key).getDefaultInstance();
    }

    @Override protected void init() {
        int x = width / 2 - 136, y = height / 2 - 86;
        if (selected == null) {
            for (int i = offset; i < Math.min(offset+4,entries.size()); i++) {
                var e = entries.get(i);
                button(e.icon().getHoverName(),x+32,y+29+(i-offset)*23,228,() -> { selected=e; checking=false; layers=0; rebuildWidgets(); });
            }
            button(Component.literal("◀"),x+8,y+145,32,() -> { offset-=4; rebuildWidgets(); }).active = offset>0;
            button(Component.literal("▶"),x+232,y+145,32,() -> { offset+=4; rebuildWidgets(); }).active = offset+4<entries.size();
            button(Component.translatable("manual.it.journal"),x+82,y+145,108,this::onClose);
        } else {
            int count = drawing().split("/").length;
            if (count > 1) {
                button(Component.translatable("manual.it.layer",layers == 0 ? count : layers,count),x+8,y+122,77,() -> {
                    layers = layers % count + 1;
                    rebuildWidgets();
                });
            }
            var sound = exampleSound();
            if (sound != null) {
                String label = selected.id.equals("phase_crystal") ? (checking ? "double" : "single") : "listen";
                button(Component.translatable("manual.it."+label),x+94,y+122,168,() -> {
                    var player=minecraft.player;
                    if (player == null || player.tickCount-lastPreview < 18) return;
                    lastPreview=player.tickCount;
                    minecraft.level.playLocalSound(player.getX(),player.getEyeY(),player.getZ(),sound,
                            net.minecraft.sounds.SoundSource.BLOCKS,.65f,1f,false);
                });
            }
            button(Component.translatable("manual.it.index"),x+8,y+145,117,() -> { selected=null; rebuildWidgets(); });
            button(Component.translatable(checking ? "manual.it.use" : "manual.it.check"),x+137,y+145,127,() -> { checking=!checking; layers=0; rebuildWidgets(); });
        }
    }

    private Button button(Component label,int x,int y,int w,Runnable action) {
        return addRenderableWidget(Button.builder(label,b -> action.run()).bounds(x,y,w,20).build());
    }

    private SoundEvent exampleSound() {
        return switch (selected.id) {
            case "threshold_i" -> ExpeditionSounds.GATE_LATCH.get();
            case "field_scanner" -> checking ? ExpeditionSounds.SAMPLE.get() : ExpeditionSounds.RESPONSE.get();
            case "phase_crystal" -> checking ? ExpeditionSounds.DOUBLE_ECHO.get() : ExpeditionSounds.DOOR_ECHO.get();
            case "thermal_pipe" -> ExpeditionSounds.PIPE_VENT.get();
            case "survey_drill" -> ExpeditionSounds.DRIVE_STRIKE.get();
            case "laboratory" -> ExpeditionSounds.LAB_MOTOR.get();
            case "phase_suppressor" -> ExpeditionSounds.FIELD_PULSE.get();
            default -> null;
        };
    }

    private String drawing() {
        if (stage >= 5 && checking && selected.id.equals("survey_drill")) return NODE;
        return switch (selected.id) {
            case "expedition_journal" -> "expedition_journal field_scanner";
            case "anomaly_sample" -> "anomaly_sample ./sample_bench laboratory";
            case "phase_crystal" -> "phase_crystal minecraft:iron_door";
            case "phase_suppressor" -> "minecraft:redstone_block phase_suppressor";
            case "survey_relay" -> "survey_relay . survey_relay";
            case "gateway" -> "gateway . gateway";
            case "debug_source","debug_sink" -> "debug_source debug_sink";
            case "thermal_pipe" -> "thermal_pipe thermal_pipe thermal_pipe/. . ./. minecraft:water_bucket field_scanner";
            default -> selected.drawing;
        };
    }

    @Override public void render(GuiGraphics g,int mouseX,int mouseY,float partial) {
        renderBackground(g,mouseX,mouseY,partial);
        int x=width/2-136, y=height/2-86;
        ItemStack hovered = ItemStack.EMPTY;
        g.fill(x,y,x+272,y+172,0xff25312f);
        g.drawString(font,selected == null ? title : selected.icon().getHoverName(),x+10,y+10,0xffffdc92,false);
        if (selected == null) {
            for (int i=offset;i<Math.min(offset+4,entries.size());i++)
                g.renderItem(entries.get(i).icon(),x+10,y+31+(i-offset)*23);
            g.drawWordWrap(font,Component.translatable("manual.it.shortcut"),x+11,y+123,250,0xffd5dfd7);
        } else {
            String[] rows=drawing().split("/");
            int cols=Arrays.stream(rows).mapToInt(r -> r.split(" ").length).max().orElse(1);
            g.fill(x+9,y+30,x+85,y+120,0xff17221f);
            for (int row=0;row<rows.length;row++) {
                if (layers > 0 && row < rows.length-layers) continue;
                String[] cells=rows[row].split(" ");
                for (int col=0;col<cells.length;col++) {
                    if (cells[col].equals(".")) continue;
                    int xx=x+47-cols*9+col*18, yy=y+74-rows.length*9+row*18;
                    if (cells[col].equals(selected.id)) g.fill(xx-1,yy-1,xx+17,yy+17,0xff85754a);
                    var icon = stack(cells[col]);
                    g.renderItem(icon,xx,yy);
                    if (mouseX>=xx && mouseX<xx+16 && mouseY>=yy && mouseY<yy+16)
                        hovered = icon;
                }
            }
            g.drawString(font,Component.translatable(checking ? "manual.it.check" : "manual.it.use"),x+94,y+32,0xffffdc92,false);
            g.drawWordWrap(font,Component.translatable("manual.it."+selected.id+(checking?".check":".use")),x+94,y+51,168,0xffe6eadf);
        }
        for (var widget : renderables) widget.render(g,mouseX,mouseY,partial);
        if (!hovered.isEmpty()) g.renderTooltip(font,hovered,mouseX,mouseY);
    }
    @Override public void onClose() { minecraft.setScreen(parent); }
    @Override public boolean isPauseScreen() { return false; }
}
