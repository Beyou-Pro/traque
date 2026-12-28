package dev.wyverncraft.client.beast;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.wyverncraft.beast.BeastPart;
import dev.wyverncraft.beast.BeastSkeleton;
import dev.wyverncraft.beast.GalevoltBody;
import dev.wyverncraft.beast.GalevoltPoses;
import dev.wyverncraft.beast.rules.BeastPoses;
import dev.wyverncraft.beast.rules.GalevoltMove;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GalevoltModelTest {
    private static final float[] STILL = new float[GalevoltPoses.SIZE];
    private final GalevoltModel model = new GalevoltModel(GalevoltModel.createBodyLayer().bakeRoot());
    private final BeastSkeleton skeleton = new BeastSkeleton(GalevoltBody.SPECIES);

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
                    extent.add(new Vector3f(point.x, 1.5f - point.y, -point.z).mul(model.drawn()));
                }
            }
        });
        return extent;
    }

    private static Predicate<String> isOf(BeastPart part) {
        return switch (part.name()) {
            case "head" -> path -> path.contains("/head");
            case "body" -> path -> !path.contains("left_") && !path.contains("right_") && !path.contains("tail_") && !path.contains("/head");
            case "left_wing" -> path -> path.contains("left_shoulder");
            case "right_wing" -> path -> path.contains("right_shoulder");
            case "left_leg" -> path -> path.contains("left_hip");
            case "right_leg" -> path -> path.contains("right_hip");
            case "tail" -> path -> path.contains("tail_0");
            default -> throw new IllegalArgumentException(part.name());
        };
    }

    private static float[] pose(GalevoltMove move, float tick) {
        float[] pose = new float[GalevoltPoses.SIZE];
        GalevoltPoses.POSES.move(move, tick, pose);
        return pose;
    }

    private static boolean isInTheAir(GalevoltMove move, float tick) {
        return switch (move) {
            case FALL, AIR_BEAM, ULTIMATE, SWOOP -> true;
            case TAKEOFF -> tick > GalevoltMove.RISES;
            case LANDING -> tick < GalevoltMove.TOUCHES;
            case DIVE -> tick < move.move().hitsFrom();
            case LEAP -> tick > move.move().lockFrom() && tick < move.move().hitsFrom();
            case CRASH -> tick < 5;
            default -> false;
        };
    }

    @Test
    void theOrdinaryOneStandsOnTheGround() {
        Extent all = drawn(STILL, 0, path -> true);
        assertEquals(0, all.least.y, 0.15);
        assertTrue(all.most.y > 6 && all.most.y < 8, "height " + all.most.y);
        assertEquals(14, all.most.z - all.least.z, 1.5, "length");
    }

    @Test
    void itsWingsOpen() {
        float[] pose = new float[GalevoltPoses.SIZE];
        GalevoltPoses.fly(1, 0, 0, 1, 0, pose);
        Extent all = drawn(pose, 0, path -> true);
        assertEquals(22, all.most.x - all.least.x, 1, "wingspan");
    }

    /** The limbs bend by themselves: with nothing to reach, they stay as the script made them. */
    @Test
    void stillIsTheShapeOfTheScript() {
        var turns = new ArrayList<String>();
        GalevoltPoses.POSES.apply(STILL, 0, new BeastPoses.Bones() {
            @Override
            public void move(String bone, float x, float y, float z) {
                check(bone, x, y, z);
            }

            @Override
            public void turn(String bone, float x, float y, float z) {
                check(bone, x, y, z);
            }

            private void check(String bone, float x, float y, float z) {
                if (Math.abs(x) + Math.abs(y) + Math.abs(z) > 0.05) {
                    turns.add(bone + " " + x + " " + y + " " + z);
                }
            }
        });
        assertEquals(List.of(), turns);
    }

    /** What is drawn and what is hit come from the same numbers, through two different ways of turning bones. */
    @ParameterizedTest
    @EnumSource(GalevoltMove.class)
    void theBoxesFollowEveryMove(GalevoltMove move) {
        for (int tick = 0; tick < move.move().ticks(); tick += 5) {
            float[] pose = pose(move, tick);
            for (float turned : new float[] {0, 130}) {
                skeleton.take(pose, turned);
                for (BeastPart part : GalevoltBody.SPECIES.parts()) {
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

    /** Hands, feet and open wings stay on the ground, whatever the body does. Only their thin edges enter it. */
    @ParameterizedTest
    @EnumSource(GalevoltMove.class)
    void nothingSinksIntoTheGround(GalevoltMove move) {
        for (float tick = 0; tick <= move.move().ticks(); tick++) {
            if (!isInTheAir(move, tick)) {
                Extent all = drawn(pose(move, tick), 0, path -> !path.contains("_claw_"));
                assertTrue(all.least.y > -0.65, move + " " + tick + ": " + all.least.y);
            }
        }
    }

    @Test
    void theBodyLiesOnTheGround() {
        float[] pose = new float[GalevoltPoses.SIZE];
        GalevoltPoses.POSES.death(GalevoltPoses.POSES.deathTicks(), pose);
        float body = drawn(pose, 0, isOf(GalevoltBody.BODY)).least.y, head = drawn(pose, 0, isOf(GalevoltBody.HEAD)).least.y;
        assertTrue(body > -0.3 && body < 0.7, "body " + body);
        assertTrue(head > -0.5 && head < 0.8, "head " + head);
    }

    /** A move that begins in the air begins flying, and one that ends there ends flying. Only a crash begins where the fall ended. */
    @ParameterizedTest
    @EnumSource(GalevoltMove.class)
    void everyMoveStartsAndEndsWhereTheOthersDo(GalevoltMove move) {
        assertEquals(move.isFromTheAir() || move == GalevoltMove.CRASH ? 1 : 0, pose(move, 0)[GalevoltPoses.HELD], 1e-4);
        assertEquals(isInTheAir(move, move.move().ticks()) ? 1 : 0, pose(move, move.move().ticks())[GalevoltPoses.HELD], 1e-4);
        if (!move.isFromTheAir() && move != GalevoltMove.CRASH) {
            assertArrayEquals(STILL, pose(move, 0), 1e-4f);
        }
        if (!isInTheAir(move, move.move().ticks())) {
            assertArrayEquals(STILL, pose(move, move.move().ticks()), 1e-4f);
        }
    }

    /** No limb jumps from one side to the other between two ticks. */
    @ParameterizedTest
    @EnumSource(GalevoltMove.class)
    void nothingJumps(GalevoltMove move) {
        String[] ends = {"left_wrist", "right_wrist", "left_foot", "right_foot", "head", "tail_6"};
        Vector3f[] last = new Vector3f[ends.length];
        for (float tick = 0; tick <= move.move().ticks(); tick += 0.5f) {
            skeleton.take(pose(move, tick), 0);
            for (int i = 0; i < ends.length; i++) {
                Vector3f now = skeleton.find(new BeastPart.Point(ends[i], 0, 0, 0));
                assertTrue(last[i] == null || last[i].distance(now) < 2.6, move + " " + tick + " " + ends[i] + " from " + last[i] + " to " + now);
                last[i] = now;
            }
        }
    }
}
