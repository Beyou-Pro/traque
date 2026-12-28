package dev.wyverncraft.client.beast;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.beast.Corvalith;
import dev.wyverncraft.beast.CorvalithPoses;
import dev.wyverncraft.beast.rules.BeastPart;
import dev.wyverncraft.client.Geometry;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;

import java.util.HashMap;
import java.util.Map;

import static dev.wyverncraft.beast.CorvalithPoses.*;

/** The boxes come from tools/make_corvalith.py, the poses from {@link CorvalithPoses}. This class only moves the boxes, and adds the breath and the walk. */
final class CorvalithModel extends HierarchicalModel<Corvalith> implements CorvalithPoses.Bones {
    static final ModelLayerLocation LAYER = new ModelLayerLocation(Wyverncraft.id("corvalith"), "main");
    private static final float STRIDE = 34;

    private final ModelPart root;
    /** By name, with the root. */
    private final Map<String, ModelPart> bones = new HashMap<>();
    private final float[] pose = new float[SIZE];
    private float opacity = 1;

    CorvalithModel(ModelPart root) {
        this.root = root;
        ModelPart body = root.getChild("body"), neck = body.getChild("neck"), head = neck.getChild("head");
        ModelPart tail0 = body.getChild("tail_0"), tail1 = tail0.getChild("tail_1"), tail2 = tail1.getChild("tail_2");
        bones.putAll(Map.of(ROOT, root, "body", body, "neck", neck, "head", head, "tail_0", tail0, "tail_1", tail1, "tail_2", tail2));
        name(head, "jaw", "crest", "crest_broken");
        name(tail1, "tail_stump");
        name(tail2, "tail_cut");
        for (String side : new String[] {"right", "left"}) {
            name(body, side + "_arm");
            name(root, side + "_leg");
            name(bones.get(side + "_leg"), side + "_shin", side + "_thigh", side + "_bare");
            name(bones.get(side + "_shin"), side + "_foot", side + "_scar");
        }
    }

    private void name(ModelPart parent, String... names) {
        for (String name : names) {
            bones.put(name, parent.getChild(name));
        }
    }

    static LayerDefinition createBodyLayer() {
        return Geometry.read(Wyverncraft.id("corvalith"));
    }

    @Override
    public void setupAnim(Corvalith beast, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
        float partial = age - beast.tickCount;
        show(beast.isBroken(BeastPart.HEAD), beast.isBroken(BeastPart.RIGHT_LEG), beast.isBroken(BeastPart.LEFT_LEG), beast.isTailBroken());
        opacity = beast.opacity(partial);
        beast.pose(partial, headYaw, headPitch, pose);
        if (beast.isAlive()) {
            breathe(age);
            if (beast.move() == null) {
                walk(limbSwing, Math.min(1, limbSwingAmount));
                walk(beast.steps(partial) * 0.75f, beast.stepping(partial) * 0.45f);
            }
        }
        take(pose, beast.turned(partial));
    }

    /** What is broken and what is not. */
    void show(boolean crest, boolean right, boolean left, boolean tail) {
        bones.get("crest").visible = !crest;
        bones.get("crest_broken").visible = crest;
        wound("right", right);
        wound("left", left);
        bones.get("tail_2").visible = !tail;
        bones.get("tail_stump").visible = tail;
        bones.get("tail_cut").visible = false;
    }

    private void wound(String side, boolean broken) {
        bones.get(side + "_thigh").visible = !broken;
        bones.get(side + "_bare").visible = broken;
        bones.get(side + "_scar").visible = broken;
    }

    /** Takes this pose instead of the one it had. */
    void take(float[] pose, float turned) {
        root.getAllParts().forEach(ModelPart::resetPose);
        CorvalithPoses.apply(pose, turned, this);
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
        float step = swing * 0.36f, stride = Mth.cos(step) * amount;
        pose[RIGHT] += STRIDE * stride;
        pose[LEFT] -= STRIDE * stride;
        // The leg that comes forward folds.
        pose[RIGHT + 1] += 40 * Math.max(0, Mth.sin(step)) * amount;
        pose[LEFT + 1] += 40 * Math.max(0, -Mth.sin(step)) * amount;
        pose[DOWN] += (1 + Mth.cos(step * 2)) * 0.8f * amount;
        pose[BODY] += 4 * amount;
        pose[NECK] += (-5 + 5 * Mth.cos(step * 2 + 0.8f)) * amount;
        pose[TAIL] += 2 * amount;
        pose[WAG] += 7 * Mth.sin(step) * amount;
    }

    @Override
    public void move(String bone, float x, float y) {
        ModelPart part = bones.get(bone);
        part.x += x;
        part.y += y;
    }

    @Override
    public void turn(String bone, float x, float y, float z) {
        ModelPart part = bones.get(bone);
        part.xRot += x * Mth.DEG_TO_RAD;
        part.yRot += y * Mth.DEG_TO_RAD;
        part.zRot += z * Mth.DEG_TO_RAD;
    }

    /** The end of the tail alone, as a hunter finds it on the ground: its middle where the model is drawn. */
    void drawSeveredTail(PoseStack stack, VertexConsumer buffer, int light, int overlay, int color) {
        ModelPart tail = bones.get("tail_2");
        tail.resetPose();
        tail.visible = true;
        bones.get("tail_cut").visible = true;
        tail.setPos(0, 0, -11);
        tail.setRotation(0, 0, 0);
        tail.render(stack, buffer, light, overlay, color);
    }

    @Override
    public void renderToBuffer(PoseStack stack, VertexConsumer buffer, int light, int overlay, int color) {
        super.renderToBuffer(stack, buffer, light, overlay, FastColor.ARGB32.color((int) (FastColor.ARGB32.alpha(color) * opacity), color));
    }

    @Override
    public ModelPart root() {
        return root;
    }
}
