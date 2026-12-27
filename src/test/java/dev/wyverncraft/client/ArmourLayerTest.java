package dev.wyverncraft.client;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

class ArmourLayerTest {
    /** The layer asks for bones by name: a bone renamed in the script would stop the game when somebody wears the piece. */
    @Test
    void theGeometryHasEveryBone() {
        var boxes = ArmourLayer.boxes();
        ArmourLayer.COVERED.forEach((place, parts) -> parts.forEach(part ->
                assertTrue(boxes.hasChild(ArmourLayer.bone(place, part)) && !boxes.getChild(ArmourLayer.bone(place, part)).isEmpty(), place + " " + part)));
    }
}
