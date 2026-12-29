package dev.wyverncraft.client.beast;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.wyverncraft.api.AddonApi;
import dev.wyverncraft.beast.BeastPart;
import dev.wyverncraft.beast.BeastSpecies;
import dev.wyverncraft.beast.GreatBeast;
import dev.wyverncraft.beast.rules.BeastPoses;
import dev.wyverncraft.mixin.ModelPartAccessor;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Stream;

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
    /** Which part each bone belongs to, once it was asked. */
    @Nullable
    private Map<ModelPart, BeastPart> owners;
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

    /** The bones of these parts: those that carry one of their boxes, and what hangs on them up to the next part. */
    Set<ModelPart> bonesOf(Predicate<BeastPart> wanted) {
        Set<ModelPart> found = Collections.newSetFromMap(new IdentityHashMap<>());
        for (var owned : owners().entrySet()) {
            if (wanted.test(owned.getValue())) {
                found.add(owned.getKey());
            }
        }
        return found;
    }

    private Map<ModelPart, BeastPart> owners() {
        if (owners == null) {
            Map<ModelPart, BeastPart> carriers = new IdentityHashMap<>();
            for (BeastPart part : species.parts()) {
                for (BeastPart.Box box : part.boxes()) {
                    Stream.of(box.at(), box.other(), box.broken()).filter(Objects::nonNull).forEach(at -> carriers.putIfAbsent(bone(at.bone()), part));
                }
            }
            owners = new IdentityHashMap<>();
            own(root, null, carriers);
        }
        return owners;
    }

    /** @return the only part that this bone and all that hangs on it carry, or null */
    @Nullable
    private BeastPart own(ModelPart bone, @Nullable BeastPart above, Map<ModelPart, BeastPart> carriers) {
        BeastPart own = carriers.get(bone), passed = own != null ? own : above;
        Set<BeastPart> below = new HashSet<>();
        for (ModelPart child : ((ModelPartAccessor) (Object) bone).wyverncraft$children().values()) {
            BeastPart only = own(child, passed, carriers);
            if (only != null) {
                below.add(only);
            }
        }
        BeastPart owner = own != null ? own : below.size() == 1 ? below.iterator().next() : above;
        if (owner != null) {
            owners.put(bone, owner);
        }
        return own != null ? own : below.size() == 1 ? below.iterator().next() : null;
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
