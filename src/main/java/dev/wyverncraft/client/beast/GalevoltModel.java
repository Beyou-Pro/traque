package dev.wyverncraft.client.beast;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.beast.BeastPart;
import dev.wyverncraft.beast.BeastSkeleton;
import dev.wyverncraft.beast.Galevolt;
import dev.wyverncraft.beast.GalevoltBody;
import dev.wyverncraft.beast.GalevoltPoses;
import dev.wyverncraft.client.Geometry;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import static dev.wyverncraft.beast.GalevoltPoses.*;

/** The boxes come from tools/make_galevolt.py, the poses from {@link GalevoltPoses}. This class only moves the boxes, and adds the breath and the walk. */
final class GalevoltModel extends BeastModel<Galevolt> {
    static final ModelLayerLocation LAYER = new ModelLayerLocation(Wyverncraft.id("galevolt"), "main");
    /** Only there when it is charged enough. */
    private static final String[] FULGURITE = {"left_fulgurite_fore", "right_fulgurite_fore", "left_fulgurite_blade", "right_fulgurite_blade", "tail_fulgurite_0", "tail_fulgurite_1"};
    private static final float GROWS_FROM = 0.4f, GROWS_TO = 0.8f;
    /** How fast the steps follow each other, so that a hand on the ground goes back as fast as the body goes forward. */
    private static final float PACE = 0.38f;

    /** The one that is about to be drawn. */
    @Nullable
    private Galevolt beast;
    private float partialTick;
    /** What is shown now. Null while the model is being made. */
    @Nullable
    private float[] shown;
    private float shownTurned;
    private boolean isPlaced;
    private final BeastSkeleton skeleton = new BeastSkeleton(GalevoltBody.SPECIES);

    GalevoltModel(ModelPart root) {
        super(root, GalevoltBody.SPECIES);
        shown = new float[GalevoltPoses.SIZE];
        grow(0);
    }

    static LayerDefinition createBodyLayer() {
        return Geometry.read(Wyverncraft.id("galevolt"));
    }

    @Override
    public void prepareMobModel(Galevolt beast, float limbSwing, float limbSwingAmount, float partialTick) {
        this.beast = beast;
        this.partialTick = partialTick;
        grow(beast.isAlive() ? beast.charge(partialTick) : 0);
    }

    /** One crystal after the other. */
    private void grow(float charge) {
        for (int i = 0; i < FULGURITE.length; i++) {
            show(FULGURITE[i], charge > Mth.lerp(i / (FULGURITE.length - 1f), GROWS_FROM, GROWS_TO));
        }
    }

    @Override
    void take(float[] pose, float turned) {
        super.take(pose, turned);
        if (shown != null) {
            System.arraycopy(pose, 0, shown, 0, shown.length);
            shownTurned = turned;
            isPlaced = false;
        }
    }

    /** How much of this channel is shown now. */
    float shown(int channel) {
        return shown == null ? 0 : shown[channel];
    }

    /** Where this place of a bone is drawn now, in blocks of the model. */
    Vector3f find(String bone, float x, float y, float z) {
        if (!isPlaced && shown != null) {
            skeleton.take(shown, shownTurned);
            isPlaced = true;
        }
        Vector3f at = skeleton.find(new BeastPart.Point(bone, x, y, z)).div(drawn());
        return at.set(at.x, 1.5f - at.y, -at.z);
    }

    @Override
    protected void breathe(float[] pose, float age) {
        // From 1, just struck, to 0.
        float breath = Mth.sin(age * 0.08f), hurt = beast != null && beast.hurtTime > 0 ? (beast.hurtTime - partialTick) / 10 : 0;
        if (beast == null || !beast.isAirborne()) {
            pose[DOWN] += 0.35f + 0.35f * breath;
        }
        pose[NECK] += 1.2f * breath - 5 * hurt;
        pose[HEAD] -= 5 * hurt;
        pose[JAW] += 14 * hurt;
        pose[TAIL] += 0.6f * Mth.sin(age * 0.05f);
        pose[WAG] += 2 * Mth.sin(age * 0.037f);
    }

    @Override
    protected void walk(float[] pose, float swing, float amount) {
        if (beast == null || !beast.isAirborne()) {
            GalevoltPoses.walk(pose, swing * PACE, amount);
        }
    }
}
