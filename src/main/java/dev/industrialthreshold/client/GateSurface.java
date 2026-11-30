package dev.industrialthreshold.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.industrialthreshold.core.IndustrialThreshold;
import dev.industrialthreshold.machine.*;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import org.joml.Matrix4f;

@EventBusSubscriber(modid = IndustrialThreshold.ID, value = Dist.CLIENT)
public final class GateSurface implements BlockEntityRenderer<ThresholdEntity> {
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(IndustrialThreshold.THRESHOLD_ENTITY.get(), context -> new GateSurface());
    }
    @Override public AABB getRenderBoundingBox(ThresholdEntity gate) {
        return new AABB(gate.getBlockPos()).expandTowards(0, 2, 0);
    }

    @Override public void render(ThresholdEntity gate, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        var level = gate.getLevel();
        if (level == null || !gate.getBlockState().getValue(ThresholdBlock.OPEN)) return;
        var side = ThresholdFrame.width(level, gate.getBlockPos());
        if (side == null) return;
        var vertices = buffers.getBuffer(RenderType.lightning());
        float time = (level.getGameTime() % 24000 + partial) * .055f;
        for (int row = 0; row < 16; row++) {
            for (int col = 0; col < 8; col++) {
                corner(vertices, pose.last().pose(), side, col, row, time);
                corner(vertices, pose.last().pose(), side, col, row+1, time);
                corner(vertices, pose.last().pose(), side, col+1, row+1, time);
                corner(vertices, pose.last().pose(), side, col+1, row, time);
                corner(vertices, pose.last().pose(), side, col+1, row, time);
                corner(vertices, pose.last().pose(), side, col+1, row+1, time);
                corner(vertices, pose.last().pose(), side, col, row+1, time);
                corner(vertices, pose.last().pose(), side, col, row, time);
            }
        }
    }

    private static void corner(VertexConsumer vertices, Matrix4f pose, Direction axis, int col, int row, float time) {
        float u = col/8f, y = row/8f;
        float ripple = (float)Math.sin(time + y*3.5 + u*4);
        float seam = Math.max(0, 1 - 4*Math.abs(u - .50f - ripple*.15f));
        float edge = Math.max(0, 1 - 12*Math.min(u, 1-u));
        float depth = .5f + ripple*.055f;
        vertices.addVertex(pose, axis == Direction.EAST ? u : depth, 1+y, axis == Direction.EAST ? depth : u)
                .setColor((int)(85+155*seam+12*edge), (int)(171+80*seam), 255, (int)(154+81*seam+18*edge));
    }
}
