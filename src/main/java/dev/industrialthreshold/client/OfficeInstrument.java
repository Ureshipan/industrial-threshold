package dev.industrialthreshold.client;

import dev.industrialthreshold.core.IndustrialThreshold;
import dev.industrialthreshold.expedition.ThresholdTravel;
import dev.industrialthreshold.research.SignalReading;
import java.util.LinkedHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

@EventBusSubscriber(modid = IndustrialThreshold.ID, value = Dist.CLIENT)
public final class OfficeInstrument {
    private static ClientLevel world;
    private static final LinkedHashMap<Long, Boolean> seen = new LinkedHashMap<>(512, .75f, true);
    private static SignalReading reading;
    private static long measured;
    static void read(SignalReading value) {
        var level = Minecraft.getInstance().level;
        if (level != null) { reading = value; measured = level.getGameTime(); }
    }

    static boolean mapped(net.minecraft.world.level.Level level) {
        return level.dimension()==ThresholdTravel.LEVEL_ZERO ||
                level.dimension()==dev.industrialthreshold.expedition.OriginOperation.ORIGIN;
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (world != mc.level) { world = mc.level; seen.clear(); reading = null; }
        var p = mc.player;
        if (world == null || p == null || !mapped(world) || p.tickCount % 6 != 0) return;
        // Sample only unobstructed sight lines from the viewer, stopping at the first wall.
        var pos = new BlockPos.MutableBlockPos();
        for (int ray = 0; ray < 96; ray++) {
            double angle = ray * Math.PI / 48, dx = Math.cos(angle)*.5, dz = Math.sin(angle)*.5;
            double x = p.getX(), z = p.getZ();
            for (int step = 0; step < 26; step++, x += dx, z += dz) {
                pos.set(x, p.getY()+.5, z);
                if (!world.hasChunkAt(pos)) break;
                boolean wall = !world.getBlockState(pos).getCollisionShape(world,pos).isEmpty();
                seen.put(ChunkPos.asLong(pos.getX(),pos.getZ()), wall);
                if (wall) break;
            }
        }
        while (seen.size() > 4096) seen.pollFirstEntry();
    }

    static void map(GuiGraphics g, int cx, int cy, int radius, int scale) {
        var p = Minecraft.getInstance().player;
        if (p == null) return;
        int extent = radius*scale;
        g.fill(cx-extent,cy-extent,cx+extent+scale,cy+extent+scale,0xff202922);
        for (var entry : seen.entrySet()) {
            int x = ChunkPos.getX(entry.getKey())-p.getBlockX(), z = ChunkPos.getZ(entry.getKey())-p.getBlockZ();
            if (Math.abs(x)>radius || Math.abs(z)>radius) continue;
            int left=cx+x*scale, top=cy+z*scale;
            g.fill(left,top,left+scale,top+scale,entry.getValue()?0xffb9ab78:0xff526655);
        }
        arrow(g,cx,cy,p.getYRot(),7,0xffffffff);
        g.fill(cx-1,cy-1,cx+2,cy+2,0xffffdb77);
    }

    private static void arrow(GuiGraphics g,int x,int y,double yaw,int length,int color) {
        double radians = Math.toRadians(yaw);
        for (int i=1;i<=length;i++) {
            int u=x-(int)Math.round(i*Math.sin(radians)), v=y+(int)Math.round(i*Math.cos(radians));
            g.fill(u,v,u+2,v+2,color);
        }
    }

    @SubscribeEvent public static void hud(RenderGuiEvent.Post event) {
        var mc = Minecraft.getInstance();
        var p = mc.player;
        if (p == null || mc.screen != null || mc.options.hideGui || !mapped(p.level())
                || !p.getMainHandItem().is(IndustrialThreshold.SCANNER.get())) return;
        var g = event.getGuiGraphics();
        int left=6, top=6;
        g.fill(left,top,left+108,top+84,0xe119231e);
        map(g,left+27,top+33,11,2);
        g.drawString(mc.font,Component.translatable("field.it.signal"),left+55,top+14,0xffd6dfbb,false);
        boolean fresh = reading != null && p.level().getGameTime()-measured < 140;
        int power=fresh?reading.strength():0;
        for (int i=0;i<5;i++) g.fill(left+55+i*9,top+39-i*3,left+61+i*9,top+45,i*20<power?0xffffce68:0xff495449);
        if (power>0) arrow(g,left+78,top+55,reading.bearing(),8,0xffffce68);
        g.drawString(mc.font,Component.translatable(fresh && power==0?"field.it.walk":"field.it.ping"),left+5,top+71,0xffeeeece,false);
    }
}
