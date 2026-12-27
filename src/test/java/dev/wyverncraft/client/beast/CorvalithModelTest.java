package dev.wyverncraft.client.beast;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.wyverncraft.beast.CorvalithPoses;
import dev.wyverncraft.beast.CorvalithSkeleton;
import dev.wyverncraft.beast.rules.BeastPart;
import dev.wyverncraft.beast.rules.CorvalithMove;
import dev.wyverncraft.beast.rules.CorvalithSize;
import dev.wyverncraft.beast.rules.CorvalithThought;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CorvalithModelTest {
    private static final float[] STILL = new float[CorvalithPoses.SIZE];
    private final CorvalithModel model = new CorvalithModel(CorvalithModel.createBodyLayer().bakeRoot());
    private final CorvalithSkeleton skeleton = new CorvalithSkeleton();

    /** Two corners, in blocks of the ordinary beast: to the left, up, forward. */
    private record Extent(Vector3f least, Vector3f most) {
        Extent() {
            this(new Vector3f(Float.MAX_VALUE), new Vector3f(-Float.MAX_VALUE));
        }

        void add(Vector3f point) {
            least.min(point);
            most.max(point);
        }

        Vector3f middle() {
            return new Vector3f(least).add(most).mul(0.5f);
        }
    }

    /** Where the boxes of these bones are really drawn. The names are the ends of the paths in the model. */
    private Extent drawn(float[] pose, float turned, Predicate<String> bones) {
        model.show(false, false, false, false);
        model.take(pose, turned);
        var extent = new Extent();
        model.root().visit(new PoseStack(), (at, path, index, cube) -> {
            String bone = path.substring(path.lastIndexOf('/') + 1);
            if (bones.test(bone)) {
                for (int i = 0; i < 8; i++) {
                    var point = new Vector3f((i & 1) == 0 ? cube.minX : cube.maxX, (i & 2) == 0 ? cube.minY : cube.maxY, (i & 4) == 0 ? cube.minZ : cube.maxZ);
                    at.pose().transformPosition(point.mul(1 / 16f));
                    extent.add(new Vector3f(point.x, 1.5f - point.y, -point.z).mul(CorvalithSkeleton.DRAWN));
                }
            }
        });
        return extent;
    }

    private static boolean isOf(BeastPart part, String bone) {
        return switch (part) {
            case HEAD -> bone.equals("head") || bone.equals("jaw");
            case BODY -> bone.equals("body");
            case LEFT_LEG -> bone.startsWith("left_") && isLeg(bone);
            case RIGHT_LEG -> bone.startsWith("right_") && isLeg(bone);
            case TAIL -> bone.startsWith("tail_") && bone.length() == 6 || bone.startsWith("crystal_");
        };
    }

    private static boolean isLeg(String bone) {
        return bone.endsWith("_thigh") || bone.endsWith("_shin") || bone.endsWith("_foot") || bone.endsWith("_toes");
    }

    /** The model asks for bones by name: a bone renamed in the script would stop the game as it starts. */
    @Test
    void theGeometryHasEveryBoneTheModelMoves() {
        assertTrue(model.root().getAllParts().count() > 50);
    }

    /** What the player reads as its height is the height of what is drawn, crest included. */
    @Test
    void theOrdinaryOneHasTheOrdinaryHeight() {
        Extent all = drawn(STILL, 0, bone -> !bone.contains("bare") && !bone.contains("scar") && !bone.contains("stub"));
        assertEquals(CorvalithSize.ORDINARY, all.most.y, 0.02);
        assertEquals(0, all.least.y, 0.02);
    }

    private void boxesCoverWhatIsDrawn(float[] pose, float turned, float slack, String when) {
        skeleton.take(pose, turned);
        for (BeastPart part : BeastPart.values()) {
            Extent shown = drawn(pose, turned, bone -> isOf(part, bone)), hit = new Extent();
            for (var box : CorvalithSkeleton.BOXES) {
                if (box.part() == part) {
                    Vector3f middle = skeleton.middle(box, false), half = new Vector3f(box.width() / 2, box.height() / 2, box.width() / 2);
                    hit.add(new Vector3f(middle).sub(half));
                    hit.add(new Vector3f(middle).add(half));
                }
            }
            for (int axis = 0; axis < 3; axis++) {
                String what = when + ", " + part + ", axis " + axis + ": hit from " + hit.least + " to " + hit.most + ", drawn from " + shown.least + " to " + shown.most;
                // Not further than half a block out of the drawing, and no more than this left out.
                assertTrue(hit.least.get(axis) > shown.least.get(axis) - 0.65f && hit.most.get(axis) < shown.most.get(axis) + 0.65f, "too generous: " + what);
                assertTrue(hit.least.get(axis) < shown.least.get(axis) + slack && hit.most.get(axis) > shown.most.get(axis) - slack, "too small: " + what);
            }
        }
    }

    @Test
    void whatCanBeHitIsWhatIsDrawn() {
        boxesCoverWhatIsDrawn(STILL, 0, 0.6f, "standing");
    }

    @ParameterizedTest
    @EnumSource(CorvalithThought.class)
    void andStillIsWhileItThinks(CorvalithThought thought) {
        float[] pose = new float[CorvalithPoses.SIZE];
        for (int tick = 0; tick <= 40; tick += 5) {
            CorvalithPoses.thought(thought, tick, 40, pose);
            boxesCoverWhatIsDrawn(pose, 0, 0.75f, thought + " " + tick);
        }
    }

    /** The boxes follow the drawing even when everything moves: the middle of each part is where it is shown. */
    @Test
    void theBoxesFollowEveryMoveAndTheLastFall() {
        Map<String, float[]> poses = new HashMap<>();
        for (CorvalithMove move : CorvalithMove.values()) {
            for (int tick = 0; tick < move.move().ticks(); tick += 3) {
                float[] pose = new float[CorvalithPoses.SIZE];
                CorvalithPoses.move(move, tick, pose);
                poses.put(move + " " + tick, pose);
            }
        }
        for (int tick = 0; tick <= CorvalithPoses.DEATH_TICKS; tick += 3) {
            float[] pose = new float[CorvalithPoses.SIZE];
            CorvalithPoses.death(tick, pose);
            poses.put("death " + tick, pose);
        }
        poses.forEach((when, pose) -> {
            for (float turned : new float[] {0, 130}) {
                skeleton.take(pose, turned);
                for (BeastPart part : new BeastPart[] {BeastPart.HEAD, BeastPart.LEFT_LEG, BeastPart.RIGHT_LEG}) {
                    Vector3f shown = drawn(pose, turned, bone -> isOf(part, bone)).middle();
                    var box = CorvalithSkeleton.BOXES.stream().filter(each -> each.part() == part).findFirst().orElseThrow();
                    float away = skeleton.middle(box, false).distance(shown);
                    assertTrue(away < 0.75, when + ", " + part + " is " + away + " away");
                }
            }
        });
    }

    /** On the ground, neither in it nor above it. */
    @Test
    void theBodyLiesOnTheGround() {
        float[] pose = new float[CorvalithPoses.SIZE];
        CorvalithPoses.death(CorvalithPoses.DEATH_TICKS, pose);
        float lowest = drawn(pose, 0, bone -> bone.equals("body")).least.y, head = drawn(pose, 0, bone -> bone.equals("head")).least.y;
        assertTrue(lowest > -0.1 && lowest < 0.5, "body " + lowest);
        assertTrue(head > -0.3 && head < 0.6, "head " + head);
    }

    @ParameterizedTest
    @EnumSource(CorvalithMove.class)
    void everyMoveStartsAndEndsStandingStill(CorvalithMove move) {
        float[] pose = new float[CorvalithPoses.SIZE];
        CorvalithPoses.move(move, 0, pose);
        assertArrayEquals(STILL, pose);
        CorvalithPoses.move(move, move.move().ticks() - 1, pose);
        assertTrue(Math.abs(pose[CorvalithPoses.DOWN]) < 0.5, "nearly up again");
        CorvalithPoses.move(move, move.move().ticks(), pose);
        assertArrayEquals(STILL, pose);
    }

    @ParameterizedTest
    @EnumSource(CorvalithThought.class)
    void everyThoughtStartsAndEndsStandingStill(CorvalithThought thought) {
        float[] pose = new float[CorvalithPoses.SIZE];
        for (float tick : new float[] {0, 30}) {
            CorvalithPoses.thought(thought, tick, 30, pose);
            for (float channel : pose) {
                assertEquals(0, channel, 1e-6);
            }
        }
    }
}
