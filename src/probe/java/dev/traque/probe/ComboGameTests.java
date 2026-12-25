package dev.traque.probe;

import dev.traque.Traque;
import dev.traque.combat.Combat;
import dev.traque.combat.rules.CombatAction;
import dev.traque.combat.rules.Stance;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Attacks that follow each other. The hunter stands in the middle and looks towards +z. */
@GameTestHolder(Traque.ID)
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
