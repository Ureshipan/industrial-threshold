package dev.industrialthreshold.client;

import dev.industrialthreshold.core.IndustrialThreshold;
import dev.industrialthreshold.entity.PhaseWatcher;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

@EventBusSubscriber(modid = IndustrialThreshold.ID, value = Dist.CLIENT)
public final class WatcherRenderer extends MobRenderer<PhaseWatcher, WatcherRenderer.Model> {
    private static final ModelLayerLocation LAYER = new ModelLayerLocation(
            ResourceLocation.fromNamespaceAndPath(IndustrialThreshold.ID, "phase_watcher"), "body");
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(IndustrialThreshold.ID, "textures/entity/phase_watcher.png");

    public WatcherRenderer(EntityRendererProvider.Context context) {
        super(context, new Model(context.bakeLayer(LAYER)), .35f);
    }

    @Override public ResourceLocation getTextureLocation(PhaseWatcher watcher) { return TEXTURE; }
    @SubscribeEvent public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(IndustrialThreshold.ARCHITECT.get(), c -> new ContactRenderer(c,"sector_architect"));
        event.registerEntityRenderer(IndustrialThreshold.DUSK.get(), c -> new ContactRenderer(c,"dusk_figure"));
        event.registerEntityRenderer(IndustrialThreshold.WATCHER.get(), WatcherRenderer::new);
    }
    @SubscribeEvent public static void layers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(LAYER, Model::layer);
    }

    private static final class ContactRenderer extends net.minecraft.client.renderer.entity.ZombieRenderer {
        private final ResourceLocation skin;
        ContactRenderer(EntityRendererProvider.Context c, String name) {
            super(c);
            skin = ResourceLocation.fromNamespaceAndPath(IndustrialThreshold.ID,"textures/entity/"+name+".png");
        }
        @Override public ResourceLocation getTextureLocation(net.minecraft.world.entity.monster.Zombie mob) { return skin; }
    }
    public static final class Model extends HierarchicalModel<PhaseWatcher> {
        private final ModelPart root, head, leftLeg, rightLeg, leftArm, rightArm;
        Model(ModelPart root) {
            this.root = root;
            head = root.getChild("head");
            leftLeg = root.getChild("left_leg");
            rightLeg = root.getChild("right_leg");
            leftArm = root.getChild("left_arm");
            rightArm = root.getChild("right_arm");
        }

        static LayerDefinition layer() {
            var mesh = new MeshDefinition();
            var body = mesh.getRoot();
            body.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0,0).addBox(-4,-6,-3,8,6,5)
                    .texOffs(27,0).addBox(-3,-4,-3.5f,6,1,1), PartPose.offset(0,-7,0));
            body.addOrReplaceChild("torso", CubeListBuilder.create().texOffs(0,12).addBox(-3,-7,-2,6,13,4)
                    .texOffs(24,10).addBox(-4,-6,-1,8,2,3), PartPose.ZERO);
            for (int side : new int[]{-1,1}) {
                String name = side < 0 ? "right" : "left";
                body.addOrReplaceChild(name + "_arm", CubeListBuilder.create().texOffs(27,17)
                        .addBox(-1,-1,-1,2,18,2), PartPose.offset(4*side,-5,0));
                body.addOrReplaceChild(name + "_leg", CubeListBuilder.create().texOffs(0,32)
                        .addBox(-1,0,-1,2,18,2), PartPose.offset(2*side,6,0));
            }
            return LayerDefinition.create(mesh, 64,64);
        }

        @Override public ModelPart root() { return root; }
        @Override public void setupAnim(PhaseWatcher entity, float step, float amount, float age, float yaw, float pitch) {
            head.yRot = yaw * Mth.DEG_TO_RAD;
            head.xRot = pitch * Mth.DEG_TO_RAD;
            head.zRot = entity.phase() == PhaseWatcher.Phase.STALK ? .14f : 0;
            leftLeg.xRot = Mth.cos(step * .65f) * amount;
            rightLeg.xRot = -leftLeg.xRot;
            float sway = Mth.sin(age * .08f) * .065f;
            leftArm.zRot = sway + .045f;
            rightArm.zRot = -sway - .045f;
            float reach = entity.phase() == PhaseWatcher.Phase.MANIFEST ? -.9f : -.05f;
            leftArm.xRot = reach + rightLeg.xRot * .25f;
            rightArm.xRot = reach + leftLeg.xRot * .25f;
        }
    }
}
