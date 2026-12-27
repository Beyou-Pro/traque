package dev.wyverncraft.equipment;

import com.google.gson.JsonPrimitive;
import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.Test;

import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RarityTest {
    @Test
    void onlyWholeNumbersFromOneToTwelve() {
        for (int rarity = 1; rarity <= 12; rarity++) assertEquals(rarity, Rarity.CODEC.parse(JsonOps.INSTANCE, new JsonPrimitive(rarity)).getOrThrow());
        for (int wrong : new int[] {-1, 0, 13}) assertTrue(Rarity.CODEC.parse(JsonOps.INSTANCE, new JsonPrimitive(wrong)).isError(), "R" + wrong);
    }

    /** The palette as it was asked for. */
    @Test
    void eachHasItsColour() {
        int[] asked = {0x969696, 0xDEDEDE, 0xA4C43B, 0x47A33F, 0x5CAEBB, 0x575FD9, 0x9272E3, 0xC76D46, 0xB3436A, 0x0AD5FA, 0xFAC81E, 0xB4F5FF};
        assertEquals(asked.length, Rarity.HIGHEST);
        for (int rarity = 1; rarity <= asked.length; rarity++) assertEquals(asked[rarity - 1], Rarity.color(rarity), "R" + rarity);
        assertEquals(asked.length, IntStream.of(asked).distinct().count());
    }

    /** Colours can be hard to tell apart: the number is always written. */
    @Test
    void theLabelNamesIt() {
        assertEquals("R1", Rarity.label(1).getString());
        assertEquals("R12", Rarity.label(12).getString());
        assertEquals(0xB4F5FF, Rarity.label(12).getStyle().getColor().getValue());
    }
}
