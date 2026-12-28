package dev.wyverncraft.net;

import dev.wyverncraft.combat.rules.CombatState;
import dev.wyverncraft.combat.rules.GreatswordMoves;
import dev.wyverncraft.combat.rules.Handling;
import dev.wyverncraft.combat.rules.Stamina;
import dev.wyverncraft.combat.rules.Stance;
import org.junit.jupiter.api.Test;

import static dev.wyverncraft.net.Codecs.assertSurvives;

class RollPacketsTest {
    private static final CombatState ROLLING = new CombatState(Stance.ROLLING, 0, new Stamina(75), true, GreatswordMoves.MOVES, "", 0, 0,
            false, Handling.NORMAL);

    @Test
    void rollRequest() {
        assertSurvives(RollRequest.CODEC, new RollRequest(-0.6f, 0.8f));
    }

    @Test
    void rollStarted() {
        assertSurvives(RollStarted.CODEC, new RollStarted(123_456, -0.6f, 0.8f, ROLLING));
    }

    @Test
    void rollRefused() {
        assertSurvives(RollRefused.CODEC, new RollRefused(ROLLING));
    }
}
