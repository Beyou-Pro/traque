package dev.wyverncraft.net;

import dev.wyverncraft.combat.rules.CombatState;
import dev.wyverncraft.combat.rules.GreatswordMoves;
import dev.wyverncraft.combat.rules.Handling;
import dev.wyverncraft.combat.rules.Stamina;
import dev.wyverncraft.combat.rules.Stance;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import static dev.wyverncraft.net.Codecs.assertSurvives;

class DrawPacketsTest {
    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void drawRequest(boolean draw) {
        assertSurvives(DrawRequest.CODEC, new DrawRequest(draw));
    }

    @ParameterizedTest
    @EnumSource(mode = EnumSource.Mode.EXCLUDE, names = {"ATTACKING", "CHARGING"})
    void stanceChanged(Stance stance) {
        assertSurvives(StanceChanged.CODEC, new StanceChanged(123_456, -135.5f, new CombatState(stance, 300, new Stamina(62.5f), true, GreatswordMoves.MOVES, "", 3, 40, false, Handling.NORMAL)));
    }

    @Test
    void stanceChangedUnarmed() {
        assertSurvives(StanceChanged.CODEC, new StanceChanged(0, 0, CombatState.INITIAL));
    }
}
