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

    private static Worn dodging() {
        return new Worn(0, Map.of(), Map.of(), Map.of(), Map.of(), Map.of(Condition.DODGE, Map.of(SkillParameter.SECONDS, 8f, SkillParameter.RECHARGE, 5f)));
    }

    /** Eight seconds of it, but another roll already counts after five. */
    @Test
    void aDodgeOnlyCountsAgainAfterAWhile() {
        var worn = dodging();
        var timers = SkillTimers.NONE.dodge(worn);
        assertEquals(160, timers.left(Condition.DODGE));
        assertSame(timers, timers.dodge(worn));
        var later = ticks(timers, 99, worn, false);
        assertSame(later, later.dodge(worn), "a tick too early");
        later = later.tick(worn, false);
        assertEquals(60, later.left(Condition.DODGE));
        assertEquals(160, later.dodge(worn).left(Condition.DODGE));
        assertEquals(SkillTimers.NONE, ticks(timers, 160, worn, false));
        assertSame(SkillTimers.NONE, SkillTimers.NONE.dodge(awaiting()), "no skill for it");
    }

    @Test
    void takingTheSetOffDoesNotShortenTheWait() {
        var timers = SkillTimers.NONE.dodge(dodging()).tick(awaiting(), false);
        assertEquals(Set.of(), timers.active());
        assertSame(timers, timers.dodge(dodging()));
        assertEquals(SkillTimers.NONE, ticks(timers, 99, awaiting(), false));
    }
}
