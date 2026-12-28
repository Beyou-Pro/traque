package dev.wyverncraft.armour.rules;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What another mod adds to the skills. */
class NamedTest {
    private static final SkillParameter SPARKS = SkillParameter.sum("named_test:sparks", 0, 100), EMBERS = SkillParameter.factor("named_test:embers", 0, 2);
    private static final Condition STRUCK = Condition.timed("named_test:struck");

    @Test
    void itIsFoundByItsNameAndComesAfterOurs() {
        assertSame(SPARKS, SkillParameter.of("named_test:sparks"));
        assertSame(SkillParameter.RAW, SkillParameter.of("raw"));
        assertNull(SkillParameter.of("sparks"));
        var all = SkillParameter.all();
        assertSame(SkillParameter.RAW, all.getFirst());
        assertTrue(all.indexOf(SkillParameter.RECHARGE) < all.indexOf(EMBERS) && all.indexOf(EMBERS) < all.indexOf(SPARKS), "by name: " + all);
        assertEquals("skill_effect.named_test.sparks", SPARKS.textKey("skill_effect"));
        assertEquals("skill_effect.wyverncraft.raw", SkillParameter.RAW.textKey("skill_effect"));
    }

    /** Their place in this list is what the packets say. */
    @Test
    void ourConditionsKeepTheirPlace() {
        assertEquals(List.of("always", "full_health", "low_health", "red_health", "rested", "chain", "long_chain", "riposte", "counter", "polished", "dodge",
                "draw_attack", "weak_zone", "hard_zone", "fire", "water", "thunder", "ice", "void"),
                Condition.all().subList(0, 19).stream().map(each -> each.id).toList());
    }

    @Test
    void aNameNeedsItsModAndIsTakenOnce() {
        for (String wrong : List.of("sparks", "raw", ":sparks", "Named:sparks", "named_test:sparks")) {
            assertThrows(IllegalArgumentException.class, () -> SkillParameter.sum(wrong, 0, 1), wrong);
        }
        assertThrows(IllegalArgumentException.class, () -> Condition.timed("dodge"));
        assertSame(SPARKS, SkillParameter.of("named_test:sparks"), "the first one stays");
    }

    @Test
    void itAddsUpLikeOursAndLastsAsLongAsTheSkillSays() {
        var skill = new Skill(SkillFamily.ARMOUR, List.of(Map.of(Condition.ALWAYS, Map.of(SPARKS, 5f, EMBERS, 0.5f),
                STRUCK, Map.of(SkillParameter.SECONDS, 2f, SPARKS, 10f, EMBERS, 0.5f))));
        var worn = new Worn(0, Map.of(), Map.of("a:b", 1), Map.of(), Map.of(), skill.level(1));
        assertEquals(5, worn.value(SPARKS));
        assertEquals(0, Worn.NOTHING.value(SPARKS));
        assertEquals(1, Worn.NOTHING.value(EMBERS));
        var timers = SkillTimers.NONE.begin(STRUCK, worn);
        assertEquals(Set.of(STRUCK), timers.active());
        assertEquals(40, timers.left(STRUCK));
        assertEquals(15, worn.value(SPARKS, timers.active()));
        assertEquals(0.25f, worn.value(EMBERS, timers.active()));
        assertSame(SkillTimers.NONE, SkillTimers.NONE.begin(STRUCK, Worn.NOTHING), "no skill waits for it");
    }
}
