package dev.wyverncraft.probe;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.combat.Combat;
import dev.wyverncraft.combat.Swings;
import dev.wyverncraft.combat.rules.Attacks;
import dev.wyverncraft.combat.rules.CombatAction;
import dev.wyverncraft.combat.rules.CombatState;
import dev.wyverncraft.combat.rules.Stamina;
import dev.wyverncraft.combat.rules.Stance;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.monster.Silverfish;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** The hunter stands in the middle and looks towards +z. */
@GameTestHolder(Wyverncraft.ID)
@PrefixGameTestTemplate(false)
public final class SweepGameTests {
    private static final BlockPos CENTER = new BlockPos(4, 2, 4);
    private static final Attacks.Move SWEEP = TestHunter.move(Stance.SWEEPING, 0);

    private static void assertLost(GameTestHelper helper, LivingEntity target, float expected, String what) {
        helper.assertValueEqual(target.getMaxHealth() - target.getHealth(), expected, "health lost, " + what);
    }

    @GameTest(template = "room")
    public static void sweepHitsEveryoneInFrontOnce(GameTestHelper helper) {
        var hunter = TestHunter.drawn(helper, CENTER);
        var front = hunter.golem(4.5, 6.7);
        var left = hunter.golem(6.7, 4.9);
        var right = hunter.golem(2.3, 4.9);
        var behind = hunter.golem(4.5, 1.8);
        helper.assertTrue(hunter.asks(CombatAction.SECONDARY), "must sweep");
        helper.assertFalse(hunter.asks(CombatAction.SECONDARY), "already sweeping");
        hunter.ticks(SWEEP.ticks());
        helper.assertValueEqual(hunter.stance(), Stance.DRAWN, "stance after the sweep");
        for (var target : List.of(front, left, right)) {
            assertLost(helper, target, 7, "at " + helper.relativeVec(target.position()));
        }
        assertLost(helper, behind, 0, "behind");
        hunter.succeed();
    }

    /** The tip crosses about two blocks per tick here, far more than the width of these targets. */
    @GameTest(template = "room")
    public static void nothingSlipsBetweenTwoTicks(GameTestHelper helper) {
        for (float yaw : new float[] {0, 37, 163, -91}) {
            var hunter = TestHunter.drawn(helper, CENTER);
            List<Silverfish> ring = new ArrayList<>();
            for (int angle = -75; angle <= 75; angle += 5) {
                var small = helper.spawnWithNoFreeWill(EntityType.SILVERFISH, CENTER);
                small.setNoGravity(true);
                small.setPos(hunter.player.position().add(Vec3.directionFromRotation(0, yaw + angle).scale(2.5)).add(0, 0.85, 0));
                ring.add(small);
            }
            hunter.player.setYRot(yaw);
            hunter.asks(CombatAction.SECONDARY);
            for (int i = 0; i < SWEEP.ticks(); i++) {
                hunter.player.setYRot(hunter.player.getYRot() + 170);
                hunter.ticks(1);
            }
            for (var small : ring) {
                assertLost(helper, small, 7, "number " + ring.indexOf(small) + " facing " + yaw);
                small.discard();
            }
            hunter.leave();
        }
        helper.succeed();
    }

    /** The first hit tick that finds new targets costs the most, so every round starts a new swing. */
    @GameTest(template = "room", batch = "cost")
    public static void hitTickCost(GameTestHelper helper) {
        var hunter = TestHunter.drawn(helper, CENTER);
        var state = new CombatState(Stance.SWEEPING, 5, Stamina.FULL, true);
        double none = microsPerHitTick(hunter, state, List.of(), true);
        List<IronGolem> crowd = new ArrayList<>(List.of(hunter.golem(4.5, 6.7)));
        double one = microsPerHitTick(hunter, state, crowd, true);
        while (crowd.size() < 50) {
            crowd.add(hunter.golem(4 + crowd.size() % 10 * 0.1, 6.5 + crowd.size() / 10 * 0.1));
        }
        double fifty = microsPerHitTick(hunter, state, crowd, true);
        double touched = microsPerHitTick(hunter, state, crowd, false);
        Wyverncraft.LOGGER.info("COST per hit tick: nobody {} us, 1 hurt {} us, 50 hurt {} us, 50 already hurt {} us",
                String.format("%.1f", none), String.format("%.1f", one), String.format("%.1f", fifty), String.format("%.1f", touched));
        helper.assertTrue(fifty < 20_000, "far too slow");
        hunter.succeed();
    }

    /** Median, with the packets thrown away between two rounds. */
    private static double microsPerHitTick(TestHunter hunter, CombatState state, List<IronGolem> crowd, boolean fresh) {
        long[] times = new long[2000];
        for (int i = 0; i < times.length; i++) {
            if (fresh) {
                Swings.face(hunter.player, 0);
            }
            crowd.forEach(golem -> golem.setHealth(golem.getMaxHealth()));
            Combat.store(hunter.player, state);
            long start = System.nanoTime();
            Combat.tick(hunter.player);
            times[i] = System.nanoTime() - start;
            hunter.packets();
        }
        Arrays.sort(times);
        return times[times.length / 2] / 1000.0;
    }
}
