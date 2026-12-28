package dev.wyverncraft.client.rules;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PanelRoomTest {
    private static final int INVENTORY = 176, EFFECTS = 34;

    private static PanelRoom beside(int window, int taken) {
        int left = (window - INVENTORY) / 2;
        return PanelRoom.of(left, window - INVENTORY - left - taken);
    }

    @Test
    void aSideForEach() {
        assertEquals(new PanelRoom(121, 122), beside(427, 0));
        assertEquals(new PanelRoom(PanelRoom.MOST, PanelRoom.MOST), beside(640, 0));
    }

    /** 1920 by 1080, with the size that the game chooses. */
    @Test
    void theEffectsKeepTheirIcons() {
        assertTrue(beside(480, EFFECTS).both());
        assertEquals(new PanelRoom(121, 0), beside(427, EFFECTS));
    }

    @Test
    void nothingCoversTheInventory() {
        assertTrue(beside(320, 0).none());
        assertTrue(PanelRoom.of(0, 75).none());
    }
}
