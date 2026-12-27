package dev.wyverncraft.client.beast;

import dev.wyverncraft.beast.rules.CorvalithMove;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CorvalithModelTest {
    /** The model asks for bones by name: a bone renamed in the script would stop the game as it starts. */
    @Test
    void theGeometryHasEveryBoneTheModelMoves() {
        var model = new CorvalithModel(CorvalithModel.createBodyLayer().bakeRoot());
        assertTrue(model.root().getAllParts().count() > 50);
    }

    @ParameterizedTest
    @EnumSource(CorvalithMove.class)
    void everyMoveStartsAndEndsStandingStill(CorvalithMove move) {
        float[] pose = new float[CorvalithPoses.SIZE], still = new float[CorvalithPoses.SIZE];
        CorvalithPoses.at(move, 0, pose);
        assertArrayEquals(still, pose);
        CorvalithPoses.at(move, move.move().ticks() - 1, pose);
        assertTrue(Math.abs(pose[CorvalithPoses.DOWN]) < 0.5, "nearly up again");
        CorvalithPoses.at(move, move.move().ticks(), pose);
        assertArrayEquals(still, pose);
    }
}
