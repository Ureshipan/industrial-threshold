package dev.industrialthreshold.client;

import dev.industrialthreshold.core.IndustrialThreshold;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FogType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;

@EventBusSubscriber(modid = IndustrialThreshold.ID, value = Dist.CLIENT)
public final class DeepAtmosphere {
    private enum Air {
        OFFICE(0x100f0c, 28), STORE(0x101419, 36), PIPES(0x201713, 25),
        STATION(0x10171c, 30), POOLS(0x233935, 34), HILLS(0x484453, 64), ORIGIN(0x0c1017, 32);
        final int rgb, distance;
        Air(int rgb, int distance) { this.rgb = rgb; this.distance = distance; }
    }

    private static Air air(ClientLevel level) {
        if (level == null) return null;
        var id = level.dimension().location();
        if (!id.getNamespace().equals(IndustrialThreshold.ID)) return null;
        return switch (id.getPath()) {
            case "level_0" -> Air.OFFICE;
            case "level_1" -> Air.STORE;
            case "level_2" -> Air.PIPES;
            case "level_3" -> Air.STATION;
            case "level_37" -> Air.POOLS;
            case "level_94" -> Air.HILLS;
            case "origin" -> Air.ORIGIN;
            default -> null;
        };
    }

    private static float brightness(ClientLevel level, Air air) {
        return air == Air.HILLS ? .20f + .80f * net.minecraft.util.Mth.clamp(net.minecraft.util.Mth.cos(level.getTimeOfDay(1) * 6.283185f) * 1.5f + .35f, 0, 1) : 1f;
    }

    @SubscribeEvent public static void airColour(ViewportEvent.ComputeFogColor event) {
        var level = Minecraft.getInstance().level;
        var air = air(level);
        if (air == null || event.getCamera().getFluidInCamera() != FogType.NONE) return;
        float light = brightness(level, air);
        event.setRed((air.rgb >> 16) * light / 255);
        event.setGreen(((air.rgb >> 8) & 255) * light / 255);
        event.setBlue((air.rgb & 255) * light / 255);
    }

    // Some shader packs reconstruct the sky for every pixel at the clear depth.
    // Give only the distant background a world-space surface, behind the chunk render limit.
    @SubscribeEvent public static void backdrop(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES) return;
        var mc = Minecraft.getInstance();
        var profile = air(mc.level);
        if (profile == null || !net.neoforged.fml.ModList.get().isLoaded("iris")
                || event.getCamera().getFluidInCamera() != FogType.NONE) return;
        var buffers = mc.renderBuffers().bufferSource();
        var layer = net.minecraft.client.renderer.RenderType.debugQuads();
        var vertices = buffers.getBuffer(layer);
        float radius = mc.gameRenderer.getDepthFar() * .48f;
        int color = profile.rgb;
        float light = brightness(mc.level, profile);
        for (var face : net.minecraft.core.Direction.values()) {
            for (int corner = 0; corner < 4; corner++) {
                float a = corner < 2 ? -radius : radius;
                float b = corner == 0 || corner == 3 ? -radius : radius;
                switch (face.getAxis()) {
                    case X -> vertices.addVertex(radius*face.getStepX(), a, b);
                    case Y -> vertices.addVertex(a, radius*face.getStepY(), b);
                    case Z -> vertices.addVertex(a, b, radius*face.getStepZ());
                }
                vertices.setColor((int)((color >> 16)*light), (int)(((color >> 8) & 255)*light),
                        (int)((color & 255)*light), 255);
            }
        }
        buffers.endBatch(layer);
    }

    @SubscribeEvent public static void fog(ViewportEvent.RenderFog event) {
        var air = air(Minecraft.getInstance().level);
        if (air == null || event.getType() != FogType.NONE) return;
        float end = Math.min(air.distance, event.getFarPlaneDistance());
        event.setNearPlaneDistance(Math.min(end * .32f, event.getNearPlaneDistance()));
        event.setFarPlaneDistance(end);
        event.setCanceled(true);
    }

    private static ResourceKey<Level> previous;
    private static boolean entryPending;
    private static long trackingStarted;
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        previous = null;
        entryPending = false;
        trackingStarted = 0;
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        var world = mc.level;
        if (world == null || mc.player == null || mc.isPaused()) return;
        var air = air(world);
        if (previous == Level.OVERWORLD && air != null) entryPending = ExpeditionSettings.VHS.get();
        if (air == null) {
            entryPending = false;
            trackingStarted = 0;
        }
        previous = world.dimension();
        if (air == null || world.getGameTime() % 3 != 0 || world.random.nextDouble() >= ExpeditionSettings.MOTES.get()) return;
        var eye = mc.gameRenderer.getMainCamera().getPosition();
        var r = world.random;
        var point = eye.add((r.nextDouble()-.5)*14, (r.nextDouble()-.5)*5, (r.nextDouble()-.5)*14);
        var pos = BlockPos.containing(point);
        if (world.hasChunkAt(pos) && world.isEmptyBlock(pos)) {
            var particle = switch (air) {
                case POOLS -> ParticleTypes.WHITE_ASH;
                case PIPES, STATION, ORIGIN -> ParticleTypes.ASH;
                default -> ParticleTypes.MYCELIUM;
            };
            world.addParticle(particle, point.x, point.y, point.z, .003, -.004, 0);
        }
    }

    @SubscribeEvent public static void tracking(RenderGuiEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (mc.screen != null || mc.level == null || !ExpeditionSettings.VHS.get()) return;
        long now = net.minecraft.Util.getMillis();
        if (entryPending) {
            trackingStarted = now;
            entryPending = false;
        }
        if (trackingStarted == 0) return;
        int tracking = 42 - (int)((now - trackingStarted) / 50);
        if (tracking <= 0) {
            trackingStarted = 0;
            return;
        }
        var g = event.getGuiGraphics();
        int w = g.guiWidth(), h = g.guiHeight();
        int strength = Math.min(26, tracking);
        for (int y = 1; y < h; y += 4) g.fill(0, y, w, y+1, strength << 24);
        int band = (42-tracking) * (h+16) / 42 - 8;
        g.fillGradient(0, band, w, band+6, 0, strength << 24 | 0x98c6d3);
        g.fill(0, band+6, w, band+7, strength << 24 | 0xdf9a9a);
    }
}
