package dev.wyverncraft.probe;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.ailment.Ailments;
import dev.wyverncraft.beast.BeastPart;
import dev.wyverncraft.beast.Beasts;
import dev.wyverncraft.beast.Corvalith;
import dev.wyverncraft.beast.CorvalithBody;
import dev.wyverncraft.combat.rules.CombatAction;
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

/** Wounds, and the focus attack that bursts them. A blow without skill nor critical: 100 of raw strength. */
@GameTestHolder(Wyverncraft.ID)
@PrefixGameTestTemplate(false)
public final class WoundGameTests {
    private static final BlockPos PLAYER = new BlockPos(4, 2, 2);
    private static final int SWEEP = TestHunter.move("focus_strike").ticks(), LAST_BLOW = SWEEP + TestHunter.move("focus_finish").hitsTo();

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
    public static void theFocusAttackBurstsTheWoundOfADummy(GameTestHelper helper) {
        var hunter = TestHunter.drawn(helper, PLAYER);
        var dummy = dummy(helper, false);
        double[] damage = new double[2];
        for (int wounded = 0; wounded < 2; wounded++) {
            dummy.setWounds(wounded == 1);
            helper.assertTrue(hunter.asks(CombatAction.FOCUS), "begins");
            hunter.ticks(SWEEP);
            helper.assertValueEqual(hunter.move(), "focus_finish", "goes on by itself");
            helper.assertTrue(Ailments.isStunned(dummy) == (wounded == 1), "held only by its wound");
            double before = dummy.series().total();
            hunter.ticks(LAST_BLOW - SWEEP + 1);
            damage[wounded] = dummy.series().total() - before;
            helper.assertFalse(dummy.isWounded(), "no wound left");
            hunter.ticks(80);
        }
        helper.assertTrue(damage[0] > 0 && Math.abs(damage[1] - 2 * damage[0]) < 0.15f, "the last blow, " + damage[0] + " then " + damage[1]);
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
            helper.assertTrue(Ailments.isStunned(beast) && beast.isWounded(part), "held");
            float before = beast.getHealth();
            for (int i = 0; i < 60 && beast.isWounded(); i++) {
                helper.assertTrue(Ailments.isStunned(beast) && beast.getHealth() == before, "held until the last blow");
                play(beast, hunter, 1);
            }
            helper.assertTrue(beast.getHealth() < before - 15, "a heavy blow, " + (before - beast.getHealth()));
            int stunned = 0;
            while (Ailments.isStunned(beast) && stunned < 200) {
                play(beast, hunter, 1);
                stunned++;
            }
            helper.assertTrue(Math.abs(stunned - 60) <= 2, "for 3 seconds, " + stunned);
            beast.discard();
            hunter.leave();
        });
    }
}
