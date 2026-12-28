package dev.wyverncraft.beast;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.wyverncraft.api.ModFiles;
import dev.wyverncraft.beast.rules.BeastPoses;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Where each bone of one great beast is, on both sides and without any model. It reads the file that the model is made from:
 * the shape is written once.
 */
public final class BeastSkeleton implements BeastPoses.Bones {
    /** The ground, down from the origin of the model. */
    private static final float GROUND = 24;

    /** The angles are in radians. */
    record Bone(String parent, Vector3f at, Vector3f turn) {}

    /** The bones at rest, the same for the whole species. */
    record Shape(Map<String, Bone> bones) {
        static Shape read(ResourceLocation geometry) {
            Map<String, Bone> bones = new HashMap<>();
            for (var element : ModFiles.geometry(geometry).getAsJsonArray("bones")) {
                JsonObject bone = element.getAsJsonObject();
                bones.put(bone.get("name").getAsString(), new Bone(bone.has("parent") ? bone.get("parent").getAsString() : BeastPoses.ROOT,
                        vector(bone.getAsJsonArray("at")), vector(bone.getAsJsonArray("turn")).mul(Mth.DEG_TO_RAD)));
            }
            return new Shape(bones);
        }

        private static Vector3f vector(JsonArray values) {
            return new Vector3f(values.get(0).getAsFloat(), values.get(1).getAsFloat(), values.get(2).getAsFloat());
        }
    }

    private final BeastSpecies<?, ?> species;
    private final Map<String, Vector3f> moved = new HashMap<>(), turned = new HashMap<>();

    public BeastSkeleton(BeastSpecies<?, ?> species) {
        this.species = species;
    }

    /** Takes this pose instead of the one it had. */
    public void take(float[] pose, float bodyTurned) {
        moved.clear();
        turned.clear();
        species.poses().apply(pose, bodyTurned, this);
    }

    @Override
    public void move(String bone, float x, float y, float z) {
        moved.put(bone, new Vector3f(x, y, z));
    }

    @Override
    public void turn(String bone, float x, float y, float z) {
        turned.put(bone, new Vector3f(x, y, z).mul(Mth.DEG_TO_RAD));
    }

    /** In blocks of the ordinary beast, from its feet: to the left, up, forward. */
    public Vector3f find(BeastPart.Point at) {
        var point = new Vector3f(at.x(), at.y(), at.z());
        for (String name = at.bone(); !name.equals(BeastPoses.ROOT); ) {
            Bone rest = Objects.requireNonNull(species.shape().bones.get(name), name);
            place(point, name, rest.at, rest.turn);
            name = rest.parent;
        }
        place(point, BeastPoses.ROOT, new Vector3f(), new Vector3f());
        return new Vector3f(point.x, GROUND - point.y, -point.z).mul(species.drawn() / BeastSpecies.PIXELS);
    }

    /** The middle of this box in the current pose, like {@link #find}. */
    public Vector3f middle(BeastPart.Box box, boolean broken) {
        if (broken && box.broken() != null) {
            return find(box.broken());
        }
        Vector3f at = find(box.at());
        return box.other() == null ? at : at.lerp(find(box.other()), 0.5f);
    }

    private void place(Vector3f point, String name, Vector3f at, Vector3f turn) {
        Vector3f more = turned.getOrDefault(name, new Vector3f());
        new Quaternionf().rotationZYX(turn.z + more.z, turn.y + more.y, turn.x + more.x).transform(point);
        point.add(at).add(moved.getOrDefault(name, new Vector3f()));
    }
}
