package dev.wyverncraft.dummy;

import dev.wyverncraft.beast.rules.BeastMove;
import dev.wyverncraft.beast.rules.SparringMove;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SparringPoseTest {
    @ParameterizedTest
    @EnumSource(SparringMove.class)
    void attacksLeaveFromTheReadyPoseAndComeBack(SparringMove move) {
        for (int tick : new int[] {0, move.move().ticks()}) {
            SparringPose pose = SparringPose.at(move, tick);
            assertEquals(0, pose.head().distanceTo(SparringPose.READY.head()), 1e-9);
            assertEquals(0, pose.right().distanceTo(SparringPose.READY.right()), 1e-9);
            assertEquals(0, pose.left().distanceTo(SparringPose.READY.left()), 1e-9);
        }
    }

    /** The boxes are where the blow is, so that a hunter can answer what they see. */
    @ParameterizedTest
    @EnumSource(SparringMove.class)
    void theWeightIsInTheZoneWhileItHurts(SparringMove move) {
        BeastMove rules = move.move();
        for (int tick = rules.hitsFrom(); tick <= rules.hitsTo(); tick++) {
            Vec3 weight = SparringPose.at(move, tick).right();
            assertTrue(rules.hurts(tick, weight.x, weight.z, 0.35, 0, 1.8), weight + " at " + tick);
        }
    }

    @Test
    void headComesLowAndForwardAfterAHeavyBlow() {
        for (SparringMove move : new SparringMove[] {SparringMove.SLAM, SparringMove.CRUSH}) {
            Vec3 head = SparringPose.at(move, move.move().hitsTo() + 5).head();
            assertTrue(head.y < SparringPose.READY.head().y - 0.5 && head.z > 1, move + ": " + head);
        }
    }
}
