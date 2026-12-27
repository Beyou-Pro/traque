package dev.wyverncraft.armour.rules;

import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

class SkillTimersTest {
    private static Worn awaiting(Condition... conditions) {
        var values = new EnumMap<Condition, Map<SkillParameter, Float>>(Condition.class);
        for (var condition : conditions) {
            values.put(condition, condition.isTimed() ? Map.of(SkillParameter.SECONDS, 5f) : Map.of());
        }
        return new Worn(0, Map.of(), Map.of(), Map.of(), Map.of(), values);
    }

    private static SkillTimers ticks(SkillTimers timers, int count, Worn worn, boolean full) {
        for (int i = 0; i < count; i++) {
            timers = timers.tick(worn, full);
        }
        return timers;
    }

    @Test
    void nothingBeginsWithoutASkillThatWaitsForIt() {
        var nobody = awaiting();
        assertSame(SkillTimers.NONE, SkillTimers.NONE.begin(Condition.RIPOSTE, nobody).hit(nobody));
        assertSame(SkillTimers.NONE, ticks(SkillTimers.NONE, 200, nobody, true));
    }

    @Test
    void aTimedConditionEndsByItself() {
        var worn = awaiting(Condition.RIPOSTE);
        var timers = SkillTimers.NONE.begin(Condition.RIPOSTE, worn);
        assertEquals(100, timers.left(Condition.RIPOSTE));
        timers = ticks(timers, 99, worn, false);
        assertEquals(Set.of(Condition.RIPOSTE), timers.active());
        assertEquals(100, timers.begin(Condition.RIPOSTE, worn).left(Condition.RIPOSTE), "starts again");
        assertEquals(Set.of(), timers.tick(worn, false).active());
        assertEquals(Set.of(), timers.tick(awaiting(), false).active(), "the skill is gone");
        assertEquals(Set.of(), timers.without(Condition.RIPOSTE).active());
    }

    /** The first swing helps the second, the fifth helps the sixth. */
    @Test
    void theChainGrowsWithTheSwings() {
        var worn = awaiting(Condition.CHAIN, Condition.LONG_CHAIN);
        var timers = SkillTimers.NONE;
        for (int hit = 1; hit <= 7; hit++) {
            timers = ticks(timers.hit(worn), 99, worn, false);
            assertEquals(Set.of(hit < 5 ? Condition.CHAIN : Condition.LONG_CHAIN), timers.active(), "after " + hit);
        }
        timers = ticks(timers, 1, worn, false);
        assertEquals(SkillTimers.NONE, timers);
        assertEquals(Set.of(Condition.CHAIN), timers.hit(worn).active(), "from the start again");
    }

    /** 60 ticks of full stamina, then 40 to spend it. */
    @Test
    void restIsEarnedThenForgivesAShortEffort() {
        var worn = awaiting(Condition.RESTED);
        var timers = ticks(SkillTimers.NONE, 59, worn, true);
        assertEquals(Set.of(), timers.active());
        assertEquals(Set.of(), ticks(timers.tick(worn, false), 59, worn, true).active(), "counted in a row");
        timers = timers.tick(worn, true);
        assertEquals(Set.of(Condition.RESTED), timers.active());
        timers = ticks(timers, 200, worn, true);
        assertEquals(40, timers.left(Condition.RESTED));
        timers = ticks(timers, 39, worn, false);
        assertEquals(Set.of(Condition.RESTED), timers.active());
        assertEquals(40, timers.tick(worn, true).left(Condition.RESTED), "full again in time");
        assertEquals(SkillTimers.NONE, timers.tick(worn, false));
    }
}
