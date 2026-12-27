package dev.wyverncraft.client.beast;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.beast.Corvalith;
import dev.wyverncraft.beast.rules.CorvalithMove;
import dev.wyverncraft.client.Geometry;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.util.Mth;

import java.util.Arrays;

import static dev.wyverncraft.client.beast.CorvalithPoses.*;

/** The boxes come from tools/make_corvalith.py. This class only moves them. */
final class CorvalithModel extends HierarchicalModel<Corvalith> {
    static final ModelLayerLocation LAYER = new ModelLayerLocation(Wyverncraft.id("corvalith"), "main");
    /** Degrees each joint of a leg folds for each pixel the body goes down, so that the feet stay on the ground. */
    private static final float FOLD = 5.7f;
    private static final float STRIDE = 34;

    private final ModelPart root, body, neck, head, jaw, crystals, stump;
    private final ModelPart[] tail = new ModelPart[3];
    private final Leg right, left;
    private final float[] pose = new float[SIZE];

    private record Leg(ModelPart arm, ModelPart thigh, ModelPart shin, ModelPart foot) {}

    CorvalithModel(ModelPart root) {
        this.root = root;
        body = root.getChild("body");
        neck = body.getChild("neck");
        head = neck.getChild("head");
        jaw = head.getChild("jaw");
        tail[0] = body.getChild("tail_0");
        tail[1] = tail[0].getChild("tail_1");
        tail[2] = tail[1].getChild("tail_2");
        crystals = tail[2].getChild("tail_crystals");
        stump = tail[2].getChild("tail_stump");
        right = leg("right");
        left = leg("left");
    }

    private Leg leg(String side) {
        ModelPart thigh = root.getChild(side + "_leg"), shin = thigh.getChild(side + "_shin");
        return new Leg(body.getChild(side + "_arm"), thigh, shin, shin.getChild(side + "_foot"));
    }

    static LayerDefinition createBodyLayer() {
        return Geometry.read("corvalith");
    }

    @Override
    public void setupAnim(Corvalith beast, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        crystals.visible = !beast.isTailBroken();
        stump.visible = beast.isTailBroken();

        CorvalithMove move = beast.move();
        float ticks = beast.moveTicks(age - beast.tickCount), still = 1;
        if (move == null) {
            Arrays.fill(pose, 0);
        } else {
            CorvalithPoses.at(move, ticks, pose);
            still = Mth.clamp(Math.max(1 - ticks / 5, 1 - (move.move().ticks() - ticks) / 5), 0, 1);
            root.yRot = (float) -move.turn(ticks) * Mth.DEG_TO_RAD;
        }
        breathe(age);
        walk(limbSwing, Math.min(1, limbSwingAmount) * still);

        body.y += pose[DOWN];
        turn(body, pose[BODY]);
        turn(neck, pose[NECK] + headPitch * 0.3f * still);
        turn(head, pose[HEAD] + headPitch * 0.7f * still);
        neck.yRot += headYaw * 0.4f * still * Mth.DEG_TO_RAD;
        head.yRot += headYaw * 0.5f * still * Mth.DEG_TO_RAD;
        turn(jaw, pose[JAW]);
        // Without its crystals the tail hangs.
        float up = pose[TAIL] - (beast.isTailBroken() ? 7 : 0);
        for (ModelPart length : tail) {
            turn(length, up);
            length.yRot += pose[WAG] * Mth.DEG_TO_RAD;
        }
        bend(right, pose[RIGHT], pose[RIGHT + 1]);
        bend(left, pose[LEFT], pose[LEFT + 1]);
    }

    private void breathe(float age) {
        float breath = Mth.sin(age * 0.09f);
        pose[DOWN] += 0.3f + 0.3f * breath;
        pose[NECK] += 1.5f * breath;
        pose[TAIL] += 1.5f * Mth.sin(age * 0.06f);
        pose[WAG] += 4 * Mth.sin(age * 0.045f);
        pose[ARMS] += 3 * breath;
    }

    private void walk(float swing, float amount) {
        // Long legs: fewer strides than a small creature at the same speed.
        float step = swing * 0.42f, stride = Mth.cos(step) * amount;
        pose[RIGHT] += STRIDE * stride;
        pose[LEFT] -= STRIDE * stride;
        // The leg that comes forward folds.
        pose[RIGHT + 1] += 40 * Math.max(0, Mth.sin(step)) * amount;
        pose[LEFT + 1] += 40 * Math.max(0, -Mth.sin(step)) * amount;
        pose[DOWN] += (1 + Mth.cos(step * 2)) * 0.8f * amount;
        pose[BODY] += 7 * amount;
        pose[NECK] += (-9 + 5 * Mth.cos(step * 2 + 0.8f)) * amount;
        pose[TAIL] += 2 * amount;
        pose[WAG] += 7 * Mth.sin(step) * amount;
    }

    private void bend(Leg leg, float thigh, float shin) {
        float fold = pose[DOWN] * FOLD;
        leg.thigh.y += pose[DOWN];
        turn(leg.thigh, thigh - fold);
        turn(leg.shin, shin + 2 * fold);
        turn(leg.foot, -(thigh + shin) * 0.8f - fold);
        turn(leg.arm, pose[ARMS]);
    }

    private static void turn(ModelPart part, float degrees) {
        part.xRot += degrees * Mth.DEG_TO_RAD;
    }

    @Override
    public ModelPart root() {
        return root;
    }
}
