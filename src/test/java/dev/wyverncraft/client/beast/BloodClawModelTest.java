package dev.wyverncraft.client.beast;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.wyverncraft.beast.BeastPart;
import dev.wyverncraft.beast.BeastSkeleton;
import dev.wyverncraft.beast.BloodClawBody;
import dev.wyverncraft.beast.BloodClawPoses;
import dev.wyverncraft.beast.rules.BloodClawMove;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BloodClawModelTest {
    private static final float[] STILL = new float[BloodClawPoses.SIZE];
    private final BloodClawModel model = new BloodClawModel(BloodClawModel.createBodyLayer().bakeRoot());
    private final BeastSkeleton skeleton = new BeastSkeleton(BloodClawBody.SPECIES);

    /** Two corners, in blocks of the ordinary beast: to the left, up, forward. */
    private record Extent(Vector3f least, Vector3f most) {
        Extent() {
            this(new Vector3f(Float.MAX_VALUE), new Vector3f(-Float.MAX_VALUE));
        }

        void add(Vector3f point) {
            least.min(point);
            most.max(point);
        }
    }

    /** Where the boxes of these bones are really drawn. The paths hold the names of the bones that carry them. */
    private Extent drawn(float[] pose, float turned, Predicate<String> bones) {
        model.take(pose, turned);
        var extent = new Extent();
        model.root().visit(new PoseStack(), (at, path, index, cube) -> {
            if (bones.test(path) && !path.contains("_broken") && !path.contains("_stump") && !path.contains("tail_cut")) {
                for (int i = 0; i < 8; i++) {
                    var point = new Vector3f((i & 1) == 0 ? cube.minX : cube.maxX, (i & 2) == 0 ? cube.minY : cube.maxY, (i & 4) == 0 ? cube.minZ : cube.maxZ);
                    at.pose().transformPosition(point.mul(1 / 16f));
                    extent.add(new Vector3f(point.x, 1.5f - point.y, -point.z));
                }
            }
        });
        return extent;
    }

    private static Predicate<String> isOf(BeastPart part) {
        return switch (part.name()) {
            case "head" -> path -> path.contains("/head");
            case "body" -> path -> !path.contains("_fore_") && !path.contains("_hind_") && !path.contains("tail_") && !path.contains("/head");
            case "left_foreleg" -> path -> path.contains("left_fore_elbow");
            case "right_foreleg" -> path -> path.contains("right_fore_elbow");
            case "left_hindleg" -> path -> path.contains("left_hind_knee");
            case "right_hindleg" -> path -> path.contains("right_hind_knee");
            case "tail" -> path -> path.contains("tail_1");
            default -> throw new IllegalArgumentException(part.name());
        };
    }

    private static float[] pose(BloodClawMove move, float tick) {
        float[] pose = new float[BloodClawPoses.SIZE];
        BloodClawPoses.POSES.move(move, tick, pose);
        return pose;
    }

    @Test
    void theOrdinaryOneStandsOnTheGround() {
        Extent all = drawn(STILL, 0, path -> true);
        assertEquals(0, all.least.y, 0.05);
        assertTrue(all.most.y > 2.3 && all.most.y < 2.9, "height " + all.most.y);
    }

    /** The legs bend by themselves: with nothing to reach, they stay as the script made them. */
    @Test
    void stillIsTheShapeOfTheScript() {
        skeleton.take(STILL, 0);
        for (String paw : new String[] {"right_fore_foot", "left_fore_foot", "right_hind_foot", "left_hind_foot"}) {
            assertEquals(3 / 16f, skeleton.find(new BeastPart.Point(paw, 0, 0, 0)).y, 0.02, paw);
        }
        assertEquals(12.16f / 16, skeleton.find(new BeastPart.Point("left_fore_foot", 0, 0, 0)).z, 0.02);
    }

    /** What is drawn and what is hit come from the same numbers, through two different ways of turning bones. */
    @ParameterizedTest
    @EnumSource(BloodClawMove.class)
    void theBoxesFollowEveryMove(BloodClawMove move) {
        for (int tick = 0; tick < move.ticks(); tick += 3) {
            float[] pose = pose(move, tick);
            for (float turned : new float[] {0, 130}) {
                skeleton.take(pose, turned);
                for (BeastPart part : BloodClawBody.SPECIES.parts()) {
                    Extent shown = drawn(pose, turned, isOf(part));
                    for (var box : part.boxes()) {
                        Vector3f at = skeleton.middle(box, false);
                        for (int axis = 0; axis < 3; axis++) {
                            assertTrue(at.get(axis) > shown.least.get(axis) - 0.35f && at.get(axis) < shown.most.get(axis) + 0.35f,
                                    move + " " + tick + ", " + box + " at " + at + ", drawn from " + shown.least + " to " + shown.most);
                        }
                    }
                }
            }
        }
    }

    /**
     * A paw that the pose does not lift stays on the ground, whatever the body does. Its long claws enter it, and nothing else by more than
     * a little, when it falls or eats. */
    @ParameterizedTest
    @EnumSource(BloodClawMove.class)
    void pawsDoNotSinkIntoTheGround(BloodClawMove move) {
        for (float tick = 0; tick <= move.ticks(); tick++) {
            Extent all = drawn(pose(move, tick), 0, path -> !path.contains("_claw_"));
            // A wall takes the place of the ground.
            assertTrue(all.least.y > -0.45 || move == BloodClawMove.RICOCHET && tick < move.strikesFrom() + 4, move + " " + tick + ": " + all.least.y);
        }
    }

    @Test
    void theBodyLiesOnTheGround() {
        float[] pose = new float[BloodClawPoses.SIZE];
        BloodClawPoses.POSES.death(BloodClawPoses.POSES.deathTicks(), pose);
        float body = drawn(pose, 0, isOf(BloodClawBody.BODY)).least.y, head = drawn(pose, 0, isOf(BloodClawBody.HEAD)).least.y;
        assertTrue(body > -0.2 && body < 0.3, "body " + body);
        assertTrue(head > -0.3 && head < 0.6, "head " + head);
    }

    @ParameterizedTest
    @EnumSource(BloodClawMove.class)
    void everyMoveStartsAndEndsStandingStill(BloodClawMove move) {
        for (float tick : new float[] {0, move.ticks()}) {
            assertArrayEquals(STILL, pose(move, tick), 1e-4f);
        }
    }
}
