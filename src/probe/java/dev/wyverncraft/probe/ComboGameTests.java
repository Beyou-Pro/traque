package dev.wyverncraft.probe;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.combat.Combat;
import dev.wyverncraft.combat.Rolls;
import dev.wyverncraft.combat.rules.Attacks;
import dev.wyverncraft.combat.rules.CombatAction;
import dev.wyverncraft.combat.rules.CombatRules;
import dev.wyverncraft.combat.rules.Stance;
import dev.wyverncraft.net.RollRequest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Attacks that follow each other. The hunter stands in the middle and looks towards +z. */
@GameTestHolder(Wyverncraft.ID)
@PrefixGameTestTemplate(false)
public final class ComboGameTests {
    private static final BlockPos CENTER = new BlockPos(4, 2, 4);

    private static void assertLost(GameTestHelper helper, LivingEntity target, float expected, String what) {
        helper.assertValueEqual(target.getMaxHealth() - target.getHealth(), expected, "health lost, " + what);
    }

    /** Starts the attack and stops at the first tick that can be followed. */
    private static void attack(GameTestHelper helper, TestHunter hunter, CombatAction action, Stance expected) {
        helper.assertTrue(hunter.asks(action), "must start " + expected);
        helper.assertValueEqual(hunter.stance(), expected, "stance");
        hunter.fight(TestHunter.move(expected, Combat.get(hunter.player).combo()).cancelFrom());
    }

    @GameTest(template = "room")
    public static void threeCleavesInARow(GameTestHelper helper) {
        var hunter = TestHunter.drawn(helper, CENTER);
        var golem = hunter.golem(4.5, 6.7);
        float[] damage = {10, 20, 50};
        for (int combo = 0; combo < 3; combo++) {
            golem.setHealth(golem.getMaxHealth());
            helper.assertTrue(hunter.asks(CombatAction.PRIMARY), "must charge");
            helper.assertValueEqual(Combat.get(hunter.player).combo(), combo, "step");
            hunter.ticks(12 * combo);
            attack(helper, hunter, CombatAction.RELEASE, Stance.CLEAVING);
            assertLost(helper, golem, damage[combo], "step " + combo + " at level " + combo);
        }
        hunter.asks(CombatAction.PRIMARY);
        helper.assertValueEqual(Combat.get(hunter.player).combo(), 0, "the combo starts over");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void runningCombo(GameTestHelper helper) {
        var hunter = TestHunter.drawn(helper, CENTER);
        var golem = hunter.golem(4.5, 6.7);
        helper.assertTrue(hunter.asks(CombatAction.SECONDARY), "must sweep");
        hunter.fight(TestHunter.move(Stance.SWEEPING, 0).cancelFrom() - 1);
        helper.assertFalse(hunter.asks(CombatAction.SECONDARY), "too early for the tackle");
        hunter.fight(1);
        assertLost(helper, golem, 7, "sweep");
        attack(helper, hunter, CombatAction.SECONDARY, Stance.TACKLING);
        assertLost(helper, golem, 7 + 5, "tackle");
        attack(helper, hunter, CombatAction.SECONDARY, Stance.LEAPING);
        assertLost(helper, golem, 7 + 5 + 15, "bounding sweep");
        helper.assertTrue(hunter.player.getZ() + 0.3 <= golem.getBoundingBox().minZ, "went through the golem");
        Rolls.answer(hunter.player, new RollRequest(1, 0));
        helper.assertValueEqual(hunter.stance(), Stance.ROLLING, "a roll can follow");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void tackleOutOfAChargeSkipsAStep(GameTestHelper helper) {
        var hunter = TestHunter.drawn(helper, CENTER);
        for (int step : new int[] {1, 2, 2}) {
            helper.assertTrue(hunter.asks(CombatAction.PRIMARY), "must charge");
            hunter.ticks(6);
            attack(helper, hunter, CombatAction.SECONDARY, Stance.TACKLING);
            helper.assertValueEqual(Combat.get(hunter.player).combo(), step, "next step");
        }
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void bothButtonsMakeTheUpswing(GameTestHelper helper) {
        for (var first : new CombatAction[] {CombatAction.PRIMARY, CombatAction.SECONDARY}) {
            var hunter = TestHunter.drawn(helper, CENTER);
            var golem = hunter.golem(4.5, 6.7);
            helper.assertTrue(hunter.asks(first), "must start");
            hunter.ticks(CombatRules.BOTH_TICKS);
            helper.assertTrue(hunter.asks(CombatAction.BOTH), "must coil after " + first);
            helper.assertValueEqual(hunter.stance(), Stance.COILING, "stance");
            attack(helper, hunter, CombatAction.RELEASE, Stance.RISING);
            assertLost(helper, golem, 12, "upswing after " + first);
            hunter.ticks(30);
            hunter.asks(first);
            hunter.ticks(CombatRules.BOTH_TICKS + 1);
            helper.assertFalse(hunter.asks(CombatAction.BOTH), "too late after " + first);
            golem.discard();
            hunter.leave();
        }
        helper.succeed();
    }

    /** From a pillar, the hunter must not fly further than on the ground. A roll covers three blocks. */
    @GameTest(template = "room")
    public static void upswingCharges(GameTestHelper helper) {
        var hunter = TestHunter.drawn(helper, CENTER);
        var golem = hunter.golem(4.5, 6.7);
        hunter.asks(CombatAction.BOTH);
        helper.assertValueEqual(hunter.player.getAttributeValue(Attributes.MOVEMENT_SPEED), 0.0, "speed");
        hunter.ticks(36);
        helper.assertFalse(hunter.asks(CombatAction.PRIMARY) || hunter.asks(CombatAction.SECONDARY)
                || hunter.asks(CombatAction.GUARD), "only the release and the roll leave it");
        attack(helper, hunter, CombatAction.RELEASE, Stance.RISING);
        assertLost(helper, golem, 42, "fully charged");
        golem.setHealth(golem.getMaxHealth());
        hunter.asks(CombatAction.BOTH);
        hunter.ticks(Attacks.FORCED_RELEASE_TICKS);
        helper.assertValueEqual(hunter.stance(), Stance.RISING, "stance after holding too long");
        hunter.ticks(TestHunter.move(Stance.RISING, 0).cancelFrom());
        assertLost(helper, golem, 28, "held too long");
        hunter.asks(CombatAction.BOTH);
        hunter.ticks(5);
        Rolls.answer(hunter.player, new RollRequest(1, 0));
        helper.assertValueEqual(hunter.stance(), Stance.ROLLING, "a roll leaves the charge");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void leapGoesForwardAndNoFurtherOffALedge(GameTestHelper helper) {
        for (boolean ledge : new boolean[] {false, true}) {
            var start = new BlockPos(4, ledge ? 4 : 2, 1);
            if (ledge) {
                helper.setBlock(start.below(), Blocks.STONE);
                helper.setBlock(start.below(2), Blocks.STONE);
            }
            var hunter = TestHunter.drawn(helper, start);
            attack(helper, hunter, CombatAction.SECONDARY, Stance.SWEEPING);
            hunter.asks(CombatAction.SECONDARY);
            hunter.ticks(TestHunter.move(Stance.TACKLING, 0).cancelFrom());
            double from = hunter.player.getZ();
            helper.assertTrue(hunter.asks(CombatAction.SECONDARY), "must leap");
            // The view turns away, the leap does not.
            hunter.player.setYRot(90);
            hunter.fight(TestHunter.move(Stance.LEAPING, 0).ticks());
            double distance = hunter.player.getZ() - from;
            helper.assertTrue(Math.abs(distance - 7 * 0.36) < 0.1, "leapt " + distance + " blocks, ledge: " + ledge);
            hunter.leave();
        }
        helper.succeed();
    }

    @GameTest(template = "room")
    public static void mountainfallPushesHarder(GameTestHelper helper) {
        double[] pushed = new double[3];
        for (int combo = 0; combo < 3; combo++) {
            var hunter = TestHunter.drawn(helper, CENTER);
            var zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(4, 2, 6));
            for (int step = 0; step <= combo; step++) {
                zombie.setHealth(zombie.getMaxHealth());
                zombie.setDeltaMovement(0, 0, 0);
                hunter.asks(CombatAction.PRIMARY);
                hunter.asks(CombatAction.RELEASE);
                // Without the steps forward, to compare from the same place.
                hunter.ticks(TestHunter.move(Stance.CLEAVING, step).cancelFrom());
            }
            pushed[combo] = zombie.getDeltaMovement().z;
            zombie.discard();
            hunter.leave();
        }
        helper.assertTrue(pushed[0] > 0 && pushed[2] > pushed[0] * 1.5 && Math.abs(pushed[1] - pushed[0]) < 1e-6,
                "pushed by " + pushed[0] + ", " + pushed[1] + ", " + pushed[2]);
        helper.succeed();
    }
}
