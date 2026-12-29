package dev.wyverncraft.probe;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.ailment.Ailments;
import dev.wyverncraft.beast.BeastPart;
import dev.wyverncraft.beast.Beasts;
import dev.wyverncraft.beast.Corvalith;
import dev.wyverncraft.beast.CorvalithBody;
import dev.wyverncraft.combat.Combat;
import dev.wyverncraft.combat.rules.CombatAction;
import dev.wyverncraft.content.Hammers;
import dev.wyverncraft.dummy.TrainingDummies;
import dev.wyverncraft.dummy.TrainingDummy;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Arrays;
import java.util.List;

/** Wounds, and the focus attack that bursts them. A blow without skill nor critical: 100 of raw strength. */
@GameTestHolder(Wyverncraft.ID)
@PrefixGameTestTemplate(false)
public final class WoundGameTests {
    private static final BlockPos PLAYER = new BlockPos(4, 2, 2);
    private static final int SWEEP = TestHunter.move("focus_strike").cancelFrom();

    private static TrainingDummy dummy(GameTestHelper helper, boolean wounds) {
        var dummy = helper.spawn(TrainingDummies.ENTITY.get(), new BlockPos(4, 2, 4));
        dummy.setWounds(wounds);
        return dummy;
    }

    /** What this attack does to it, with all its ticks. */
    private static double cleave(TestHunter hunter, TrainingDummy dummy) {
        double before = dummy.series().total();
        hunter.asks(CombatAction.SECONDARY);
        hunter.ticks(TestHunter.move("sweep").ticks());
        return dummy.series().total() - before;
    }

    @GameTest(template = "room")
    public static void anOrdinaryBlowHurtsAWoundHalfAsMuchMore(GameTestHelper helper) {
        var hunter = TestHunter.drawn(helper, PLAYER);
        var dummy = dummy(helper, false);
        double plain = cleave(hunter, dummy);
        dummy.setWounds(true);
        double more = cleave(hunter, dummy);
        helper.assertTrue(plain > 0 && Math.abs(more - 1.5f * plain) < 0.15f, plain + " then " + more);
        helper.assertTrue(dummy.isWounded(), "one blow does not close it");
        for (int i = 0; i < 20 && dummy.isWounded(); i++) {
            cleave(hunter, dummy);
        }
        helper.assertFalse(dummy.isWounded(), "many do");
        for (int i = 0; i < 100; i++) {
            dummy.tick();
        }
        helper.assertTrue(dummy.isWounded(), "it comes back");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void withoutAWoundTheKeyOnlyGivesASmallBlow(GameTestHelper helper) {
        var hunter = TestHunter.drawn(helper, PLAYER);
        var dummy = dummy(helper, false);
        helper.assertTrue(hunter.asks(CombatAction.FOCUS), "begins");
        for (int i = 0; i < 34; i++) {
            helper.assertValueEqual(hunter.move(), "focus_strike", "tick " + i);
            hunter.ticks(1);
        }
        helper.assertValueEqual(hunter.move(), "", "over");
        helper.assertValueEqual(dummy.series().hits(), 1, "blows");
        hunter.ticks(80);
        helper.assertFalse(Ailments.isStunned(dummy), "not stunned");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void fromAWoundItCutsAllAlongThenBurstsIt(GameTestHelper helper) {
        var hunter = TestHunter.drawn(helper, PLAYER);
        var dummy = dummy(helper, true);
        helper.assertTrue(hunter.asks(CombatAction.FOCUS), "begins");
        hunter.fight(SWEEP);
        helper.assertValueEqual(hunter.move(), "focus_finish", "goes on by itself");
        double small = dummy.series().total();
        hunter.fight(38);
        helper.assertTrue(dummy.isWounded() && Ailments.isStill(dummy) && !Ailments.isStunned(dummy), "held, but not stunned yet");
        double cuts = dummy.series().total() - small;
        int hits = dummy.series().hits() - 1;
        hunter.fight(6);
        double last = dummy.series().total() - small - cuts;
        helper.assertTrue(hits >= 5 && hits <= 7 && Math.abs(cuts - hits * last / 5) < 0.5, hits + " cuts, " + cuts + " then " + last);
        helper.assertTrue(Math.abs(last - 6 * small) < 0.5, "from " + small + " to " + last);
        helper.assertFalse(dummy.isWounded() || Ailments.isStunned(dummy), "burst, but not stunned before the end");
        hunter.succeed();
    }

    /** Each turn hits harder than the one before, and nobody is stunned before the end. */
    @GameTest(template = "room")
    public static void aHammerHitsAWoundAtEachTurnThenBurstsIt(GameTestHelper helper) {
        var hunter = new TestHunter(helper, PLAYER);
        hunter.equip(TestHunter.yellow(Hammers.HUNTERS_HAMMER));
        Combat.tryStart(hunter.player, CombatAction.DRAW);
        hunter.ticks(30);
        var dummy = dummy(helper, true);
        helper.assertTrue(hunter.asks(CombatAction.FOCUS), "begins");
        double[] dealt = new double[4];
        List<String> moves = List.of("focus_strike", "focus_turn_1", "focus_turn_2", "focus_finish");
        int[] ticks = {26, 16, 14, 54};
        for (int i = 0; i < 4; i++) {
            double before = dummy.series().total();
            for (int tick = 0; tick < ticks[i]; tick++) {
                helper.assertValueEqual(hunter.move(), moves.get(i), "at " + tick);
                helper.assertFalse(Ailments.isStunned(dummy), "stunned too early");
                hunter.fight(1);
                EventHooks.fireEntityTickPost(dummy);
            }
            dealt[i] = dummy.series().total() - before;
        }
        helper.assertValueEqual(dummy.series().hits(), 4, "blows");
        helper.assertTrue(dealt[0] > 0 && Math.abs(dealt[1] - 3 * dealt[0]) < 0.5 && Math.abs(dealt[2] - 4.4 * dealt[0]) < 0.5
                && Math.abs(dealt[3] - 7.2 * dealt[0]) < 0.5, Arrays.toString(dealt));
        helper.assertFalse(dummy.isWounded(), "burst");
        for (int i = 0; i < 4; i++) {
            EventHooks.fireEntityTickPost(dummy);
        }
        helper.assertTrue(Ailments.isStunned(dummy), "stunned once it is over");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void anEmptyHandChangesTheDummy(GameTestHelper helper) {
        var hunter = new TestHunter(helper, PLAYER);
        var dummy = dummy(helper, false);
        for (boolean wounded : new boolean[] {true, false}) {
            helper.assertTrue(hunter.player.interactOn(dummy, InteractionHand.MAIN_HAND).consumesAction(), "a click");
            helper.assertTrue(dummy.isWounded() == wounded, "wounded: " + wounded);
        }
        hunter.succeed();
    }

    private static void play(Corvalith beast, TestHunter hunter, int ticks) {
        for (int i = 0; i < ticks; i++) {
            beast.tickCount++;
            beast.setOldPosAndRot();
            beast.tick();
            EventHooks.fireEntityTickPost(beast);
            hunter.ticks(1);
        }
    }

    @GameTest(template = "room", timeoutTicks = 200)
    public static void aBeastIsHeldThenHurtThenStunned(GameTestHelper helper) {
        BeastSpawningGameTests.at(helper, 20000, 16000, ground -> {
            var hunter = TestHunter.drawn(helper, PLAYER);
            Corvalith beast = Beasts.CORVALITH.get().create(helper.getLevel());
            beast.moveTo(ground.getX() + 0.5, ground.getY(), ground.getZ() + 0.5, 0, 0);
            helper.getLevel().addFreshEntity(beast);
            beast.direct(true, false, -1);
            play(beast, hunter, 5);
            BeastPart part = CorvalithBody.BODY;
            // On its territory, or it would not feel a blow.
            hunter.player.teleportTo(helper.getLevel(), ground.getX() + 0.5, ground.getY(), ground.getZ() - 6.5, 0, 0);
            // Many small blows open it.
            float needed = beast.getMaxHealth() * 0.12f, given = 0;
            Entity box = beast.boxes(beast.wheel().stream().filter(one -> one.name().equals(part.name())).findFirst().orElseThrow()).getFirst();
            for (int i = 0; i < 200 && !beast.isWounded(); i++) {
                float before = beast.getHealth();
                beast.invulnerableTime = box.invulnerableTime = 0;
                box.hurt(hunter.player.damageSources().playerAttack(hunter.player), 5);
                given += before - beast.getHealth();
            }
            helper.assertTrue(beast.isWounded(part) && given >= needed && given < needed + 6, "wounded after " + given + " for " + needed);

            var from = box.getBoundingBox().getCenter();
            hunter.player.teleportTo(helper.getLevel(), from.x, ground.getY(), box.getBoundingBox().minZ - 1.5, 0, 0);
            hunter.ticks(2);
            helper.assertTrue(hunter.asks(CombatAction.FOCUS), "begins");
            play(beast, hunter, SWEEP);
            float before = beast.getHealth();
            for (int i = 0; i < TestHunter.move("focus_finish").ticks(); i++) {
                helper.assertValueEqual(hunter.move(), "focus_finish", "tick " + i);
                helper.assertTrue(Ailments.isStill(beast) && !Ailments.isStunned(beast), "held, not stunned, at " + i);
                play(beast, hunter, 1);
            }
            helper.assertFalse(beast.isWounded(), "burst");
            helper.assertTrue(beast.getHealth() < before - 20, "heavy damage, " + (before - beast.getHealth()));
            play(beast, hunter, 4);
            helper.assertTrue(Ailments.isStunned(beast), "stunned once the attack is over");
            int stunned = 0;
            while (Ailments.isStunned(beast) && stunned < 200) {
                play(beast, hunter, 1);
                stunned++;
            }
            helper.assertTrue(Math.abs(stunned - 60) <= 5, "for 3 seconds, " + stunned);
            beast.discard();
            hunter.leave();
        });
    }
}
