package dev.traque.client.dummy;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.traque.Traque;
import dev.traque.beast.rules.SparringMove;
import dev.traque.dummy.SparringDummy;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * A trunk that turns and leans on a heavy stone, with a boulder and a maul at the end of its arms. The boxes match
 * tools/make_sparring_dummy.py, which paints them.
 */
public final class SparringDummyModel extends HierarchicalModel<SparringDummy> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Traque.id("sparring_dummy"), "main");
    public static final ResourceLocation TEXTURE = Traque.id("textures/entity/sparring_dummy.png");

    private static final int HIT_TICKS = 10;
    private static final float HIT_LEAN = 9;

    private final ModelPart root, base, upper, head, rightArm, rightForearm, leftArm, leftForearm;
    private final float[] pose = new float[SparringPoses.SIZE];
    private boolean crushing;

    public SparringDummyModel(ModelPart root) {
        this.root = root;
        base = root.getChild("base");
        upper = root.getChild("upper");
        head = upper.getChild("head");
        rightArm = upper.getChild("right_arm");
        rightForearm = rightArm.getChild("forearm");
        leftArm = upper.getChild("left_arm");
        leftForearm = leftArm.getChild("forearm");
    }

    public static LayerDefinition createBodyLayer() {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        root.addOrReplaceChild("base", CubeListBuilder.create()
                .texOffs(20, 23).addBox(-8, -5, -8, 16, 5, 16), PartPose.offset(0, 24, 0));

        var upper = root.addOrReplaceChild("upper", CubeListBuilder.create()
                .texOffs(44, 74).addBox(-4.5F, -1, -4.5F, 9, 3, 9)
                .texOffs(0, 0).addBox(-2.5F, -27, -2.5F, 5, 27, 5)
                .texOffs(0, 96).addBox(-3.5F, -18.5F, -3.5F, 7, 3, 7)
                .texOffs(22, 86).addBox(-13, -25, -2.5F, 26, 5, 5)
                .texOffs(96, 54).addBox(-3.5F, -26, -3.5F, 7, 7, 7), PartPose.offset(0, 17, 0));
        upper.addOrReplaceChild("low_stone", CubeListBuilder.create()
                .texOffs(84, 38).addBox(-5.5F, -6, -5, 11, 6, 10), PartPose.offsetAndRotation(0.4F, -1, 0, 0, -0.2F, 0.03F));
        var belly = upper.addOrReplaceChild("belly_stone", CubeListBuilder.create()
                .texOffs(0, 44).addBox(-6.5F, -9, -5.5F, 13, 9, 11)
                .texOffs(48, 60).addBox(-6.5F, -6.5F, -5.5F, 13, 3, 11, new CubeDeformation(0.35F))
                .texOffs(102, 22).addBox(1.5F, -3, -5.95F, 3, 6, 0), PartPose.offsetAndRotation(-0.3F, -6.6F, 0, 0, 0.07F, -0.03F));
        belly.addOrReplaceChild("loose_end", CubeListBuilder.create()
                .texOffs(102, 22).addBox(0, 0, 0, 3, 6, 0), PartPose.offsetAndRotation(-1.2F, -3, -6, -0.12F, 0, 0.25F));

        var head = upper.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(48, 44).addBox(-4.5F, -9, -4.5F, 9, 8, 8)
                .texOffs(80, 74).addBox(-5, -7.6F, -5, 10, 2, 9)
                .texOffs(84, 85).addBox(-9, -9.5F, -5.1F, 18, 10, 0), PartPose.offset(0, -26, 0));
        head.addOrReplaceChild("cap_stone", CubeListBuilder.create()
                .texOffs(84, 95).addBox(-4, -3, -3.5F, 8, 3, 7), PartPose.offsetAndRotation(0.3F, -8.8F, -0.3F, 0, 0.3F, 0.06F));

        var boulder = CubeListBuilder.create()
                .texOffs(66, 0).addBox(-5.5F, 11.5F, -5.5F, 11, 11, 11)
                .texOffs(0, 64).addBox(-5.5F, 15.5F, -5.5F, 11, 3, 11, new CubeDeformation(0.3F));
        var maul = CubeListBuilder.create()
                .texOffs(20, 0).addBox(-4, 13, -7.5F, 8, 8, 15)
                .texOffs(0, 78).addBox(-4, 13, -7, 8, 8, 3, new CubeDeformation(0.4F))
                .texOffs(0, 78).addBox(-4, 13, 4, 8, 8, 3, new CubeDeformation(0.4F));
        for (boolean right : new boolean[]{true, false}) {
            var arm = upper.addOrReplaceChild(right ? "right_arm" : "left_arm", CubeListBuilder.create()
                    .texOffs(110, 0).addBox(-2, -1.5F, -2, 4, 16, 4)
                    .texOffs(84, 22).addBox(-1.5F, -3, -3, 3, 6, 6, new CubeDeformation(0.1F)),
                    PartPose.offset(right ? -11.5F : 11.5F, -22.5F, 0));
            arm.addOrReplaceChild("forearm", (right ? boulder : maul)
                    .texOffs(0, 32).addBox(-2.5F, -2, -2.5F, 5, 4, 5)
                    .texOffs(110, 20).addBox(-2, 0, -2, 4, 14, 4), PartPose.offset(0, 14.5F, 0));
        }
        return LayerDefinition.create(mesh, 128, 128);
    }

    @Override
    public void setupAnim(SparringDummy dummy, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
        float partialTick = age - dummy.tickCount;
        var move = dummy.move();
        crushing = move == SparringMove.CRUSH;
        float still = 1;
        if (move == null) {
            SparringPoses.rest(pose);
        } else {
            float ticks = dummy.moveTicks(partialTick);
            SparringPoses.attack(move, ticks, pose);
            still = Mth.clamp(Math.max(1 - ticks / 5, 1 - (move.move().ticks() - ticks) / 5), 0, 1);
        }
        sway(age, still);
        SparringPoses.wake(SparringMotion.awake(dummy, partialTick), pose);

        float left = dummy.hurtTime - partialTick;
        if (left > 0) {
            float progress = 1 - left / HIT_TICKS;
            float shake = Mth.sin(progress * Mth.TWO_PI) * (1 - progress) * HIT_LEAN * (move == null ? 1.6F : 1);
            pose[SparringPoses.LEAN] -= shake;
            pose[SparringPoses.NOD] -= shake;
        }

        // The stone stays put while the rest turns on it.
        base.yRot = Mth.rotLerp(partialTick, dummy.yBodyRotO, dummy.yBodyRot) * Mth.DEG_TO_RAD;
        turn(upper, SparringPoses.LEAN, SparringPoses.TILT, 1);
        upper.yRot = -pose[SparringPoses.TURN] * Mth.DEG_TO_RAD;
        head.xRot = pose[SparringPoses.NOD] * Mth.DEG_TO_RAD;
        head.yRot = -pose[SparringPoses.LOOK] * Mth.DEG_TO_RAD;
        turn(rightArm, SparringPoses.RIGHT, SparringPoses.RIGHT + 1, 1);
        rightForearm.xRot = pose[SparringPoses.RIGHT + 2] * Mth.DEG_TO_RAD;
        turn(leftArm, SparringPoses.LEFT, SparringPoses.LEFT + 1, -1);
        leftForearm.xRot = pose[SparringPoses.LEFT + 2] * Mth.DEG_TO_RAD;
    }

    /** A slow balance while it waits. */
    private void sway(float age, float amount) {
        pose[SparringPoses.TURN] += 4 * Mth.sin(age * 0.05F) * amount;
        pose[SparringPoses.LEAN] += 1.5F * Mth.sin(age * 0.11F) * amount;
        pose[SparringPoses.TILT] += 2.5F * Mth.sin(age * 0.07F) * amount;
        pose[SparringPoses.RIGHT + 2] += 4 * Mth.sin(age * 0.09F) * amount;
        pose[SparringPoses.LEFT + 2] += 4 * Mth.sin(age * 0.09F + 1.5F) * amount;
    }

    private void turn(ModelPart part, int x, int z, int side) {
        part.xRot = pose[x] * Mth.DEG_TO_RAD;
        part.zRot = side * pose[z] * Mth.DEG_TO_RAD;
    }

    /** The red flash of a hit would drown the red eyes. */
    @Override
    public void renderToBuffer(PoseStack stack, VertexConsumer buffer, int light, int overlay, int color) {
        super.renderToBuffer(stack, buffer, light, crushing ? OverlayTexture.NO_OVERLAY : overlay, color);
    }

    @Override
    public ModelPart root() {
        return root;
    }
}
