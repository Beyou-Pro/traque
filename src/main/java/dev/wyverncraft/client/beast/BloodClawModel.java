package dev.wyverncraft.client.beast;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.beast.BloodClaw;
import dev.wyverncraft.beast.BloodClawBody;
import dev.wyverncraft.beast.BloodClawPoses;
import dev.wyverncraft.client.Geometry;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

import static dev.wyverncraft.beast.BloodClawPoses.*;

/** The boxes come from tools/make_bloodclaw.py, the poses from {@link BloodClawPoses}. This class only moves the boxes, and adds the breath and the walk. */
final class BloodClawModel extends BeastModel<BloodClaw> {
    static final ModelLayerLocation LAYER = new ModelLayerLocation(Wyverncraft.id("bloodclaw"), "main");
    /** A paw on the ground goes back as fast as the body goes forward: pixels to each side, and how fast the steps follow each other. */
    private static final float WALKS = 9, RUNS = 14, PACE = 0.7f;

    /** The one that is about to be drawn. */
    @Nullable
    private BloodClaw beast;
    private float partialTick;

    BloodClawModel(ModelPart root) {
        super(root, BloodClawBody.SPECIES);
    }

    static LayerDefinition createBodyLayer() {
        return Geometry.read(Wyverncraft.id("bloodclaw"));
    }

    @Override
    public void prepareMobModel(BloodClaw beast, float limbSwing, float limbSwingAmount, float partialTick) {
        this.beast = beast;
        this.partialTick = partialTick;
    }

    @Override
    protected void breathe(float[] pose, float age) {
        // From 1, just struck, to 0.
        float breath = Mth.sin(age * 0.11f), hurt = beast != null && beast.hurtTime > 0 ? (beast.hurtTime - partialTick) / 10 : 0;
        pose[DOWN] += 0.25f + 0.25f * breath;
        pose[NECK] += breath - 6 * hurt;
        pose[HEAD] -= 6 * hurt;
        pose[JAW] += 14 * hurt;
        pose[TAIL] += 0.8f * Mth.sin(age * 0.07f);
        pose[WAG] += 2.5f * Mth.sin(age * 0.05f);
    }

    @Override
    protected void walk(float[] pose, float swing, float amount) {
        boolean right = beast != null && (beast.isLimping() || beast.isBroken(BloodClawBody.RIGHT_FORELEG));
        walk(pose, swing, amount, right ? RIGHT : beast != null && beast.isBroken(BloodClawBody.LEFT_FORELEG) ? LEFT : -1);
    }

    /**
     * Two paws at a time, one in front and the other one behind. At full speed the forelegs reach out together, then the hind legs.
     *
     * @param lame the first channel of the leg that it does not put down well, or -1
     */
    static void walk(float[] pose, float swing, float amount, int lame) {
        float run = Mth.clamp((amount - 0.7f) / 0.3f, 0, 1), step = swing * PACE, there = Math.min(1, amount * 3);
        float stride = Mth.lerp(run, WALKS, RUNS) * there, lift = Mth.lerp(run, 5, 9) * there;
        paw(pose, RIGHT, step, stride, lift, lame);
        paw(pose, LEFT, step + Mth.lerp(run, Mth.PI, 0.6f), stride, lift, lame);
        paw(pose, RIGHT_HIND, step + Mth.PI, stride, lift, lame);
        paw(pose, LEFT_HIND, step + Mth.lerp(run, 0, Mth.PI + 0.6f), stride, lift, lame);
        float bound = Mth.sin(step + 0.3f);
        pose[DOWN] += (1.5f + Mth.lerp(run, 0.6f * Mth.cos(step * 2), 1.8f * Mth.cos(step))) * there;
        pose[PITCH] += 5 * bound * run;
        pose[SPINE] += 4 * bound * run;
        pose[NECK] += Mth.lerp(run, 1.5f * Mth.cos(step * 2), -5 * bound) * there;
        pose[SIDE] += 4 * Mth.cos(step) * there * (1 - run);
        pose[TAIL] += 4 * run;
        pose[WAG] += 4 * Mth.sin(step) * there * (1 - run);
        if (lame >= 0) {
            float falls = Math.max(0, Mth.cos(step + (lame == LEFT ? Mth.PI : 0)));
            pose[DOWN] += 2.5f * falls * there;
            pose[NECK] += 7 * falls * there;
        }
    }

    private static void paw(float[] pose, int leg, float step, float stride, float lift, int lame) {
        float shorter = leg == lame ? 0.5f : 1, up = Math.max(0, -Mth.sin(step));
        pose[leg + STEP] += stride * Mth.cos(step) * shorter;
        pose[leg + LIFT] += lift * up;
        pose[leg + PAW] += 35 * up * lift / 9;
    }
}
