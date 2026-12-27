package dev.wyverncraft.armour.rules;

import dev.wyverncraft.armour.rules.Reinforcement.State;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ReinforcementTest {
    private static final Reinforcement PIECE = new Reinforcement(1, List.of(10, 30, 60));

    @Test
    void eachLevelCostsTheDifference() {
        var state = State.NEW;
        for (int cost : new int[] {10, 20, 30}) {
            assertEquals(cost, PIECE.missing(state));
            state = PIECE.raise(state, cost);
            assertEquals(0, state.credit());
        }
        assertEquals(new State(3, 0), state);
        assertEquals(0, PIECE.missing(state), "nothing more to buy");
    }

    @Test
    void whatIsTooMuchIsKept() {
        assertEquals(new State(1, 5), PIECE.raise(State.NEW, 15));
        assertEquals(15, PIECE.missing(new State(1, 5)));
        assertEquals(new State(2, 5), PIECE.raise(new State(1, 5), 20));
        assertEquals(new State(1, 50), PIECE.raise(State.NEW, 1000), "no more than all that is left");
        assertEquals(0, PIECE.missing(new State(1, 50)), "the next level is paid, but still has to be asked for");
        assertEquals(new State(2, 30), PIECE.raise(new State(1, 50), 0));
        assertEquals(new State(3, 0), PIECE.raise(new State(2, 30), 7));
    }

    @Test
    void anythingCanBeReadFromAnItem() {
        assertEquals(new State(3, 0), PIECE.clamp(new State(99, 99)));
        assertEquals(new State(0, 0), PIECE.clamp(new State(-1, -1)));
        assertEquals(new State(2, 30), PIECE.clamp(new State(2, 31)));
    }
}
