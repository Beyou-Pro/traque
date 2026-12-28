package dev.wyverncraft.client.beast;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.beast.Corvalith;
import dev.wyverncraft.beast.CorvalithBody;
import dev.wyverncraft.beast.CorvalithPoses;
import dev.wyverncraft.client.Geometry;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.util.Mth;

import static dev.wyverncraft.beast.CorvalithPoses.*;

/** The boxes come from tools/make_corvalith.py, the poses from {@link CorvalithPoses}. This class only adds the breath and the walk. */
final class CorvalithModel extends BeastModel<Corvalith> {
    static final ModelLayerLocation LAYER = new ModelLayerLocation(Wyverncraft.id("corvalith"), "main");
    private static final float STRIDE = 34;

    CorvalithModel(ModelPart root) {
        super(root, CorvalithBody.SPECIES);
    }

    static LayerDefinition createBodyLayer() {
        return Geometry.read(Wyverncraft.id("corvalith"));
    }

    @Override
    protected void breathe(float[] pose, float age) {
        float breath = Mth.sin(age * 0.09f);
        pose[DOWN] += 0.3f + 0.3f * breath;
        pose[NECK] += 1.5f * breath;
        pose[TAIL] += 1.5f * Mth.sin(age * 0.06f);
        pose[WAG] += 4 * Mth.sin(age * 0.045f);
        pose[ARMS] += 3 * breath;
    }

    @Override
    protected void walk(float[] pose, float swing, float amount) {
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
}
