package dev.wyverncraft.hunt.rules;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class HuntRulesTest {
    private static final UUID A = new UUID(0, 1), B = new UUID(0, 2), C = new UUID(0, 3), BEAST = new UUID(0, 9);
    private static final Hunt.Place HERE = new Hunt.Place("minecraft:overworld", 0, 0);

    @Test
    void ranksFollowThePoints() {
        int[] ranks = {1, 2, 3, 4, 5, 7, 8, 10, 15, 20, 30, 40}, points = {0, 60, 140, 240, 360, 660, 840, 1260, 2660, 4560, 9860, 17160};
        for (int i = 0; i < ranks.length; i++) {
            assertEquals(points[i], HunterRank.threshold(ranks[i]));
            assertEquals(ranks[i], HunterRank.of(points[i]));
            if (i > 0) assertEquals(ranks[i] - 1, HunterRank.of(points[i] - 1));
        }
        for (int rank = 1; rank < 30000; rank += 7) {
            assertEquals(rank, HunterRank.of(HunterRank.threshold(rank)));
            assertEquals(rank, HunterRank.of(HunterRank.threshold(rank + 1) - 1));
        }
        // First hunt, second one, then a first beast of another species.
        assertEquals(List.of(1, 2, 3, 4), List.of(HunterRank.of(0), HunterRank.of(100), HunterRank.of(180), HunterRank.of(340)));
        assertEquals(1, HunterRank.of(-5));
        assertEquals(0.5f, HunterRank.progress(100));
        assertEquals(0, HunterRank.progress(60));
    }

    @Test
    void aPartyHoldsEightHunters() {
        Party party = Party.alone(new UUID(1, 0));
        for (int i = 1; i < Party.MOST; i++) {
            assertFalse(party.isFull());
            party = party.with(new UUID(1, i));
        }
        assertTrue(party.isFull());
        Party full = party;
        assertThrows(IllegalArgumentException.class, () -> full.with(A));
        assertThrows(IllegalArgumentException.class, () -> Party.alone(A).with(A));
    }

    @Test
    void theNextOneLeads() {
        Party party = Party.alone(A).with(B).with(C);
        assertEquals(A, party.leader());
        assertEquals(List.of(B, C), party.without(A).members());
        assertEquals(List.of(C, A, B), party.ledBy(C).members());
        assertEquals(party.id(), party.ledBy(C).id());
    }

    @Test
    void theFirstPartyToTakeFivePercentReserves() {
        var engagement = new Engagement();
        Party a = Party.alone(A), b = Party.alone(B);
        assertFalse(engagement.hit(a, 90, 2000, 0));
        assertFalse(engagement.hit(b, 80, 2000, 0));
        assertTrue(engagement.hit(b, 20, 2000, 0));
        assertEquals(90, engagement.taken(A));
    }

    @Test
    void theBlowsOfAPartyAddUpWhileItStaysTheSame() {
        var engagement = new Engagement();
        Party two = new Party(C, List.of(A, B));
        assertFalse(engagement.hit(two, 15, 500, 0));
        assertTrue(engagement.hit(two.ledBy(B), 10, 500, 0));
        // Somebody else joins: only what comes from then on counts.
        assertFalse(engagement.hit(two.with(BEAST), 24, 500, 0));
        assertEquals(24, engagement.taken(C));
    }

    @Test
    void anOldEngagementIsForgotten() {
        var engagement = new Engagement();
        engagement.hit(Party.alone(A), 20, 500, 1000);
        engagement.forget(1000 + Engagement.FORGOTTEN_TICKS - 1);
        assertEquals(20, engagement.taken(A));
        engagement.forget(1000 + Engagement.FORGOTTEN_TICKS);
        assertEquals(0, engagement.taken(A));
    }

    @Test
    void aBlowOrTwentySecondsAreRewarded() {
        var hunt = new Hunt(BEAST, "beast", HERE, List.of(A, B, C));
        hunt.struck(A);
        for (int i = 1; i < Hunt.PRESENT_TICKS; i++) hunt.tick(Set.of(B));
        assertEquals(List.of(A), hunt.rewarded());
        hunt.tick(Set.of(B));
        assertEquals(List.of(A, B), hunt.rewarded());
        // A stranger never gets in.
        hunt.struck(BEAST);
        hunt.tick(Set.of(BEAST));
        assertFalse(hunt.has(BEAST));
        assertFalse(hunt.giveUp(A));
        assertEquals(List.of(B), hunt.rewarded());
        assertFalse(hunt.giveUp(B));
        assertTrue(hunt.giveUp(C));
    }

    @Test
    void itEndsWithoutAnybodyOrWithoutTime() {
        var left = new Hunt(BEAST, "beast", HERE, List.of(A));
        for (int i = 1; i < Hunt.ABSENT_TICKS; i++) assertEquals(Hunt.Outcome.GOES_ON, left.tick(Set.of()));
        // Back just in time.
        assertEquals(Hunt.Outcome.GOES_ON, left.tick(Set.of(A)));
        for (int i = 1; i < Hunt.ABSENT_TICKS; i++) assertEquals(Hunt.Outcome.GOES_ON, left.tick(Set.of()));
        assertEquals(Hunt.Outcome.LEFT_ALONE, left.tick(Set.of()));
        var slow = new Hunt(BEAST, "beast", HERE, List.of(A));
        for (int i = 1; i < Hunt.TICKS; i++) assertEquals(Hunt.Outcome.GOES_ON, slow.tick(Set.of(A)));
        assertEquals(Hunt.Outcome.OUT_OF_TIME, slow.tick(Set.of(A)));
    }

    @Test
    void aContractEndsAfterOneFaintTooMany() {
        var hunt = new Hunt(BEAST, "a:b", HERE, List.of(A, B), Hunt.Terms.contract("a:c", 2 * Hunt.CONTRACT_ABSENT_TICKS, 2));
        hunt.faint();
        hunt.faint();
        assertEquals(Hunt.Outcome.GOES_ON, hunt.tick(Set.of(A)));
        hunt.faint();
        assertEquals(Hunt.Outcome.TOO_MANY_FAINTS, hunt.tick(Set.of(A)));
        // Who comes back from far away has more time than in a free hunt.
        var other = new Hunt(BEAST, "a:b", HERE, List.of(A), Hunt.Terms.contract("a:c", 2 * Hunt.CONTRACT_ABSENT_TICKS, 2));
        for (int i = 1; i < Hunt.CONTRACT_ABSENT_TICKS; i++) assertEquals(Hunt.Outcome.GOES_ON, other.tick(Set.of()));
        assertEquals(Hunt.Outcome.LEFT_ALONE, other.tick(Set.of()));
    }

    @Test
    void theBeastOfAContractIsStrongerForMoreHunters() {
        assertEquals(1, Order.strength(1));
        for (int hunters = 2; hunters <= Party.MOST; hunters++) {
            assertTrue(Order.strength(hunters) > Order.strength(hunters - 1), "longer together");
            assertTrue(Order.strength(hunters) / hunters < Order.strength(hunters - 1) / (hunters - 1), "but less work for each");
        }
        assertEquals(3.7, Order.strength(Party.MOST));
    }

    @Test
    void anOrderWaitsThenExpires() {
        var order = new Order(BEAST, "a:c", HERE, List.of(A, B), 100);
        assertFalse(order.wait(80));
        assertTrue(order.wait(20));
        for (int i = 20; i < Order.STUCK_TICKS; i += 20) assertFalse(order.stuck(true, 20));
        assertTrue(order.stuck(true, 20));
        assertFalse(order.stuck(false, 20));
        assertFalse(order.stuck(true, 20), "counted again from the start");
        assertFalse(order.giveUp(A));
        assertTrue(order.giveUp(B));
    }
}
