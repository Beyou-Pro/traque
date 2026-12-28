package dev.wyverncraft.client.beast;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.wyverncraft.api.AddonApi;
import dev.wyverncraft.beast.BeastPart;
import dev.wyverncraft.beast.BeastSpecies;
import dev.wyverncraft.beast.GreatBeast;
import dev.wyverncraft.beast.rules.BeastPoses;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Predicate;

/**
 * Moves the boxes of a great beast by the poses of its species, and shows what is broken on it. Its layer is read by
 * {@link dev.wyverncraft.client.Geometry#read} from the same file as its skeleton.
 */
@AddonApi
public class BeastModel<B extends GreatBeast<?, ?>> extends HierarchicalModel<B> implements BeastPoses.Bones {
    private final ModelPart root;
    private final BeastSpecies<?, ?> species;
    /** By name, with the root. */
    private final Map<String, ModelPart> bones = new HashMap<>();
    private final float[] pose;
    private float opacity = 1;

    public BeastModel(ModelPart root, BeastSpecies<?, ?> species) {
        this.root = root;
        this.species = species;
        pose = new float[species.poses().size()];
        // Asks for every bone at once: a name that does not exist stops the game as it starts, not in the middle of a hunt.
        show(part -> false);
        take(pose, 0);
    }

    private ModelPart bone(String name) {
        return bones.computeIfAbsent(name, wanted -> getAnyDescendantWithName(wanted)
                .orElseThrow(() -> new IllegalArgumentException("The model has no bone \"" + wanted + "\"")));
    }

    @Override
    public final void setupAnim(B beast, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
        float partial = age - beast.tickCount;
        show(beast::isBroken);
        opacity = beast.opacity(partial);
        beast.pose(partial, headYaw, headPitch, pose);
        if (beast.isAlive()) {
            breathe(pose, age);
            if (beast.move() == null) {
                walk(pose, limbSwing, Math.min(1, limbSwingAmount));
                walk(pose, beast.steps(partial) * 0.75f, beast.stepping(partial) * 0.45f);
            }
        }
        take(pose, beast.turned(partial));
    }

    /** Adds to a pose what a living one never stops doing. Only shown: what can be hit does not move with it. */
    protected void breathe(float[] pose, float age) {}

    /**
     * Adds a step to a pose, to walk and to turn on the spot. Only shown.
     *
     * @param swing  how far it went
     * @param amount from 0, standing still, to 1
     */
    protected void walk(float[] pose, float swing, float amount) {}

    /** Shows or hides a bone that is no part, with all that hangs on it. */
    protected final void show(String bone, boolean shown) {
        bone(bone).visible = shown;
    }

    float drawn() {
        return species.drawn();
    }

    /** What is broken and what is not. */
    void show(Predicate<BeastPart> broken) {
        for (BeastPart part : species.parts()) {
            boolean gone = broken.test(part);
            part.lost().forEach(bone -> bone(bone).visible = !gone);
            part.bared().forEach(bone -> bone(bone).visible = gone);
            if (part.severed() != null) {
                bone(part.severed().cut()).visible = false;
            }
        }
    }

    /** Takes this pose instead of the one it had. */
    void take(float[] pose, float turned) {
        root.getAllParts().forEach(ModelPart::resetPose);
        species.poses().apply(pose, turned, this);
    }

    @Override
    public void move(String bone, float x, float y, float z) {
        ModelPart part = bone(bone);
        part.x += x;
        part.y += y;
        part.z += z;
    }

    @Override
    public void turn(String bone, float x, float y, float z) {
        ModelPart part = bone(bone);
        part.xRot += x * Mth.DEG_TO_RAD;
        part.yRot += y * Mth.DEG_TO_RAD;
        part.zRot += z * Mth.DEG_TO_RAD;
    }

    /** What was cut alone, as a hunter finds it on the ground: its middle where the model is drawn. */
    void drawSevered(BeastPart.Severed severed, PoseStack stack, VertexConsumer buffer, int light, int overlay, int color) {
        BeastPart.Point middle = severed.middle();
        ModelPart fallen = bone(middle.bone());
        fallen.resetPose();
        fallen.visible = true;
        bone(severed.cut()).visible = true;
        fallen.setPos(-middle.x(), -middle.y(), -middle.z());
        fallen.setRotation(0, 0, 0);
        fallen.render(stack, buffer, light, overlay, color);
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
