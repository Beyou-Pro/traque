package dev.wyverncraft.beast;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.beast.rules.BeastPart;
import dev.wyverncraft.beast.rules.CorvalithSize;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Where each bone of a Corvalith is, on both sides and without any model. It reads the file that the model is made from: the shape is
 * written once, in tools/make_corvalith.py.
 */
public final class CorvalithSkeleton implements CorvalithPoses.Bones {
    /** From the ground to the top of its crest, standing still, in pixels of the model. */
    public static final float HEIGHT = 53.6f;
    /** Pixels of the model in one block of the game. */
    private static final float PIXELS = 16;
    /** Blocks for each block of the model, so that the ordinary one has the ordinary height. The scale of each one comes on top of it. */
    public static final float DRAWN = CorvalithSize.ORDINARY * PIXELS / HEIGHT;
    /** The ground, down from the origin of the model. */
    private static final float GROUND = 24;

    /**
     * What can be hit, in blocks of the ordinary beast: a box around one point of the model, or halfway between two. Boxes never
     * turn, so they are a little wider than what they cover.
     */
    public record Box(BeastPart part, float width, float height, String bone, Vector3f at,
                      @Nullable String otherBone, @Nullable Vector3f otherAt) {
        private Box(BeastPart part, float width, float height, String bone, float y, float z) {
            this(part, width, height, bone, new Vector3f(0, y, z), null, null);
        }

        /** From the hip to the toes. */
        private static Box leg(BeastPart part, String side, float out) {
            return new Box(part, 1.2f, 2.8f, side + "_leg", new Vector3f(out, -6, 0), side + "_toes", new Vector3f(out, 2, -1));
        }
    }

    /** The first box of a part is the one to aim at. */
    public static final List<Box> BOXES = List.of(
            new Box(BeastPart.HEAD, 1.6f, 1.5f, "head", -1, -6),
            new Box(BeastPart.BODY, 1.7f, 1.9f, "body", 0, -9),
            new Box(BeastPart.BODY, 1, 1.1f, "body", -1, 1),
            Box.leg(BeastPart.LEFT_LEG, "left", 1), Box.leg(BeastPart.RIGHT_LEG, "right", -1),
            new Box(BeastPart.TAIL, 1.3f, 1.3f, "tail_1", 0, 6),
            new Box(BeastPart.TAIL, 1.3f, 1.4f, "tail_0", 0, 7),
            new Box(BeastPart.TAIL, 1.6f, 1.5f, "tail_2", 0, 12));

    private record Bone(String parent, Vector3f at, Vector3f turn) {}

    private static final Map<String, Bone> BONES = read();

    private final Map<String, Vector3f> moved = new HashMap<>(), turned = new HashMap<>();

    private static Map<String, Bone> read() {
        String path = "/assets/" + Wyverncraft.ID + "/geometry/corvalith.json";
        try (var stream = Objects.requireNonNull(CorvalithSkeleton.class.getResourceAsStream(path), path)) {
            Map<String, Bone> bones = new HashMap<>();
            for (var element : JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject().getAsJsonArray("bones")) {
                JsonObject bone = element.getAsJsonObject();
                bones.put(bone.get("name").getAsString(), new Bone(bone.has("parent") ? bone.get("parent").getAsString() : CorvalithPoses.ROOT,
                        vector(bone.getAsJsonArray("at")), vector(bone.getAsJsonArray("turn")).mul(Mth.DEG_TO_RAD)));
            }
            return bones;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static Vector3f vector(JsonArray values) {
        return new Vector3f(values.get(0).getAsFloat(), values.get(1).getAsFloat(), values.get(2).getAsFloat());
    }

    /** Takes this pose instead of the one it had. */
    public void take(float[] pose, float bodyTurned) {
        moved.clear();
        turned.clear();
        CorvalithPoses.apply(pose, bodyTurned, this);
    }

    @Override
    public void move(String bone, float x, float y) {
        moved.put(bone, new Vector3f(x, y, 0));
    }

    @Override
    public void turn(String bone, float x, float y, float z) {
        turned.put(bone, new Vector3f(x, y, z).mul(Mth.DEG_TO_RAD));
    }

    /**
     * A point of a bone, in blocks of the ordinary beast from its feet: to the left, up, forward.
     *
     * @param x of the point in the bone, in pixels, as in the script: to the left, {@code y} down, {@code z} backwards
     */
    public Vector3f find(String bone, float x, float y, float z) {
        var point = new Vector3f(x, y, z);
        for (String name = bone; !name.equals(CorvalithPoses.ROOT); name = BONES.get(name).parent) {
            Bone rest = Objects.requireNonNull(BONES.get(name), name);
            place(point, name, rest.at, rest.turn);
        }
        place(point, CorvalithPoses.ROOT, new Vector3f(), new Vector3f());
        return new Vector3f(point.x, GROUND - point.y, -point.z).mul(DRAWN / PIXELS);
    }

    /** The middle of this box in the current pose, like {@link #find}. Once the tail is cut, its last box joins the one before it. */
    public Vector3f middle(Box box, boolean tailCut) {
        if (tailCut && box.bone.equals("tail_2")) {
            return find("tail_1", 0, 0, 6);
        }
        Vector3f at = find(box.bone, box.at.x, box.at.y, box.at.z);
        return box.otherBone == null ? at : at.lerp(find(box.otherBone, box.otherAt.x, box.otherAt.y, box.otherAt.z), 0.5f);
    }

    /** Where the end of the tail is, or was. */
    Vector3f tailEnd() {
        return find("tail_2", 0, 0, 11);
    }

    private void place(Vector3f point, String name, Vector3f at, Vector3f turn) {
        Vector3f more = turned.getOrDefault(name, new Vector3f());
        new Quaternionf().rotationZYX(turn.z + more.z, turn.y + more.y, turn.x + more.x).transform(point);
        point.add(at).add(moved.getOrDefault(name, new Vector3f()));
    }
}
