package dev.industrialthreshold.client;

import dev.industrialthreshold.core.IndustrialThreshold;
import dev.industrialthreshold.entity.EncounterMonster;
import dev.industrialthreshold.entity.PhaseWatcher;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.*;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

@EventBusSubscriber(modid = IndustrialThreshold.ID, value = Dist.CLIENT)
public final class WatcherRenderer<T extends EncounterMonster> extends MobRenderer<T, WatcherRenderer.Model<T>> {
    private enum Shape {
        WATCHER("phase_watcher"), ARCHITECT("sector_architect"), DUSK("dusk_figure");
        final ModelLayerLocation layer;
        final ResourceLocation texture;
        Shape(String name) {
            layer = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(IndustrialThreshold.ID,name),"body");
            texture = ResourceLocation.fromNamespaceAndPath(IndustrialThreshold.ID,"textures/entity/"+name+".png");
        }
    }
    private final Shape shape;
    private WatcherRenderer(EntityRendererProvider.Context context, Shape shape) {
        super(context,new Model<>(context.bakeLayer(shape.layer),shape),.36f);
        this.shape = shape;
    }
    @Override public ResourceLocation getTextureLocation(T mob) { return shape.texture; }
    @SubscribeEvent public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(IndustrialThreshold.WATCHER.get(), c -> new WatcherRenderer<>(c,Shape.WATCHER));
        event.registerEntityRenderer(IndustrialThreshold.ARCHITECT.get(), c -> new WatcherRenderer<>(c,Shape.ARCHITECT));
        event.registerEntityRenderer(IndustrialThreshold.DUSK.get(), c -> new WatcherRenderer<>(c,Shape.DUSK));
    }
    @SubscribeEvent public static void layers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        for (Shape shape : Shape.values()) event.registerLayerDefinition(shape.layer,() -> Model.layer(shape));
    }

    public static final class Model<T extends EncounterMonster> extends HierarchicalModel<T> {
        private final Shape shape;
        private final ModelPart root, chest, head, right, left, claw, wingR, wingL, legR, legL;
        Model(ModelPart root, Shape shape) {
            this.root = root;
            this.shape = shape;
            chest = root.getChild("chest");
            head = chest.getChild("head");
            right = chest.getChild("right");
            left = chest.getChild("left");
            claw = right.getChild("tool");
            wingR = chest.getChild("finR");
            wingL = chest.getChild("finL");
            legR = root.getChild("legR");
            legL = root.getChild("legL");
        }
        private static CubeListBuilder box(int u,int v,float x,float y,float z,float w,float h,float d) {
            return CubeListBuilder.create().texOffs(u,v).addBox(x,y,z,w,h,d);
        }
        static LayerDefinition layer(Shape shape) {
            var mesh = new MeshDefinition();
            var body = mesh.getRoot();
            boolean heavy = shape == Shape.ARCHITECT, winged = shape == Shape.DUSK;
            float width = heavy ? 12 : winged ? 8 : 6;
            int hip = heavy ? 13 : 10, shoulder = heavy ? 1 : winged ? 0 : -5;
            var chest = body.addOrReplaceChild("chest",box(0,15,-width/2,0,-2.5f,width,hip-shoulder,5),
                    PartPose.offset(0,shoulder,0));
            var mask = heavy ? box(0,0,-5,-6,-4,10,6,7).texOffs(24,0).addBox(-6,-5,-5,12,2,3)
                    : winged ? box(0,0,-3,-6,-3,6,6,5).texOffs(22,0).addBox(-1,-3,-7,2,2,5)
                    : box(0,0,-4,-7,-3,8,6,5).texOffs(26,0).addBox(-5,-5,-4,10,1,2);
            if (shape == Shape.WATCHER) {
                mask.texOffs(24,0).addBox(-1,-5.8f,-4.4f,2,2,1);
                mask.texOffs(0,20).addBox(-2,-.8f,-2,4,2,3);
            } else if (heavy) {
                chest.addOrReplaceChild("exhaust",box(24,32,-5,-4,2,3,9,3)
                        .texOffs(20,32).addBox(2,-2,2,3,7,3),PartPose.ZERO);
            } else {
                mask.texOffs(24,0).addBox(-3,-7,0,1,3,2).addBox(2,-7,0,1,3,2);
            }
            chest.addOrReplaceChild("head",mask,PartPose.ZERO);
            for (int side : new int[]{-1,1}) {
                String suffix = side < 0 ? "R" : "L";
                var arm = chest.addOrReplaceChild(side<0?"right":"left",
                        box(28,16,-1.5f,-1,-1.5f,heavy?4:3,heavy?8:10,3),PartPose.offset(side*(width/2+1),1,0));
                var tool = heavy && side<0 ? box(0,39,-3,0,-3,7,8,6).texOffs(32,40).addBox(-4,6,-4,9,3,8)
                        : box(28,30,-1,0,-1,2,6,2).texOffs(38,30).addBox(-2,5,-2,1,3,2)
                        .texOffs(38,30).addBox(1,5,-2,1,3,2);
                arm.addOrReplaceChild("tool",tool,PartPose.offset(0,heavy?7:9,0));
                float span = winged ? 10 : heavy ? 4 : 3;
                var fin = winged ? box(0,32,side<0?-span:0,0,0,span,9,1)
                        .texOffs(22,40).addBox(side<0?-span-4:span-3,1,0,7,4,1)
                        : box(35,4,side<0?-span:0,-3,0,span,heavy?6:10,2);
                if (winged) {
                    for (int feather=0; feather<3; feather++) {
                        fin.texOffs(20+feather*4,36).addBox(side<0?-9+feather*3:7-feather*3,
                                5,1,2,8-feather*2,1);
                    }
                }
                chest.addOrReplaceChild("fin"+suffix,fin,PartPose.offset(side*width/2,0,2));
                body.addOrReplaceChild("leg"+suffix,box(42,17,-1.5f,0,-1.5f,heavy?4:3,24-hip,3)
                        .texOffs(38,38).addBox(-1.5f,22-hip,-3,3,2,4),PartPose.offset(side*(heavy?3:2),hip,0));
            }
            return LayerDefinition.create(mesh,64,64);
        }
        @Override public ModelPart root() { return root; }
        @Override public void setupAnim(T mob,float step,float amount,float age,float yaw,float pitch) {
            root.getAllParts().forEach(ModelPart::resetPose);
            float breath = Mth.sin(age*.105f);
            float stride = Mth.cos(step*.64f)*amount;
            legR.xRot = stride;
            legL.xRot = -stride;
            head.yRot = yaw*Mth.DEG_TO_RAD;
            head.xRot = pitch*Mth.DEG_TO_RAD;
            chest.y += .25f*breath;
            right.xRot = -stride*.32f;
            left.xRot = stride*.32f;
            float spread = shape == Shape.DUSK ? .48f+.23f*breath : .12f;
            if (mob instanceof PhaseWatcher watcher && watcher.phase()==PhaseWatcher.Phase.STALK) head.zRot=.2f;
            var move = mob.move();
            if (move != EncounterMonster.Move.REST) {
                float t = mob.moveAge(age-mob.tickCount);
                float prep = Mth.clamp(t/move.windup,0,1);
                float hit = Mth.clamp((t-move.windup)/3,0,1);
                float recover = 1-Mth.clamp((t-move.windup-4)/14,0,1);
                float load = prep*(1-hit), snap = hit*recover;
                switch (move) {
                    case RAKE -> { chest.yRot=.8f*load-.7f*snap; right.zRot=1.5f*load; right.xRot=-1.65f*snap; }
                    case THREAD -> { head.zRot=.6f*load; left.xRot=right.xRot=-.65f*load-1.6f*snap; claw.xRot=-.8f*load; }
                    case HAMMER -> { right.xRot=-2.8f*load-.5f*snap; chest.xRot=-.22f*load+.52f*snap; claw.xRot=-.5f*load; }
                    case GROUND -> { right.xRot=left.xRot=-2.6f*load-.4f*snap; chest.y+=3*snap; spread+=.8f*load; }
                    case TALONS -> { spread+=.65f*load; right.zRot=load; left.zRot=-load; left.xRot=right.xRot=-1.5f*snap; }
                    case SWOOP -> { spread+=1.0f*load-.9f*snap; chest.xRot=.38f*load+.9f*snap; legR.xRot=legL.xRot=.65f*snap; }
                    default -> {}
                }
            }
            wingR.zRot=spread;
            wingL.zRot=-spread;
        }
    }
}
