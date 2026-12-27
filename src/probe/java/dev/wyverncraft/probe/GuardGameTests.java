package dev.wyverncraft.probe;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.combat.Combat;
import dev.wyverncraft.combat.rules.CombatAction;
import dev.wyverncraft.combat.rules.CombatRules;
import dev.wyverncraft.combat.rules.CombatState;
import dev.wyverncraft.combat.rules.Stance;
import dev.wyverncraft.dummy.SparringDummy;
import dev.wyverncraft.net.GuardHit;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The guard, the kick and the braced shoulder. The hunter looks towards +z. */
@GameTestHolder(Wyverncraft.ID)
@PrefixGameTestTemplate(false)
public final class GuardGameTests {
    private static final BlockPos CENTER = new BlockPos(4, 2, 4);

    private static TestHunter guarding(GameTestHelper helper, int ticks) {
        var hunter = TestHunter.drawn(helper, CENTER);
        helper.assertTrue(hunter.asks(CombatAction.GUARD), "must guard");
        hunter.ticks(ticks);
        hunter.packets();
        return hunter;
    }

    /** A blow from two blocks away, that many degrees to the right of the view. Returns the health lost. */
    private static float blow(TestHunter hunter, double degrees, float damage, ResourceKey<DamageType> type) {
        var player = hunter.player;
        player.setHealth(player.getMaxHealth());
        player.invulnerableTime = 0;
        player.setDeltaMovement(Vec3.ZERO);
        var from = player.position().add(Vec3.directionFromRotation(0, player.getYRot() + (float) degrees).scale(2));
        var holder = player.level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(type);
        player.hurt(new DamageSource(holder, from), damage);
        return player.getMaxHealth() - player.getHealth();
    }

    private static float blow(TestHunter hunter, double degrees, float damage) {
        return blow(hunter, degrees, damage, DamageTypes.MOB_ATTACK);
    }

    @GameTest(template = "room")
    public static void guardCoversTheFront(GameTestHelper helper) {
        for (int degrees : new int[] {0, 58, -58, 62, -62, 180}) {
            var hunter = guarding(helper, 10);
            boolean front = Math.abs(degrees) < 60;
            helper.assertValueEqual(blow(hunter, degrees, 4), front ? 0f : 20f, "health lost from " + degrees);
            helper.assertValueEqual(hunter.stamina(), front ? 90f : 100f, "stamina from " + degrees);
            double push = hunter.player.getDeltaMovement().horizontalDistance();
            helper.assertTrue(front ? push < 0.25 : push > 0.3, "pushed by " + push + " from " + degrees);
            helper.assertValueEqual(hunter.payloads(GuardHit.class).size(), front ? 1 : 0, "messages from " + degrees);
            hunter.leave();
        }
        helper.succeed();
    }

    @GameTest(template = "room")
    public static void guardDoesNotStopEverything(GameTestHelper helper) {
        var hunter = guarding(helper, 10);
        helper.assertValueEqual(blow(hunter, 0, 4, DamageTypes.SONIC_BOOM), 20f, "health lost to a blow that nothing blocks");
        hunter.player.setHealth(100);
        hunter.player.invulnerableTime = 0;
        hunter.player.hurt(hunter.player.damageSources().generic(), 3);
        helper.assertValueEqual(hunter.player.getHealth(), 85f, "health after damage from nowhere");
        hunter.succeed();
    }

    /** A slime touches its victim on every tick. */
    @GameTest(template = "room")
    public static void repeatedBlowsArePaidOnce(GameTestHelper helper) {
        var hunter = guarding(helper, 10);
        for (int i = 0; i < 10; i++) {
            helper.assertValueEqual(blow(hunter, 0, 4), 0f, "health lost");
            hunter.ticks(1);
        }
        helper.assertValueEqual(hunter.stamina(), 90f, "stamina after ten ticks");
        blow(hunter, 0, 4);
        helper.assertValueEqual(hunter.stamina(), 80f, "stamina after the next blow");
        blow(hunter, 0, 9, SparringDummy.CRUSHING);
        helper.assertValueEqual(hunter.stamina(), 50f, "a stronger blow costs the difference");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void tiredGuardBreaks(GameTestHelper helper) {
        var hunter = guarding(helper, 10);
        hunter.stamina(9);
        helper.assertValueEqual(blow(hunter, 0, 19), 95f, "health lost behind a broken guard");
        helper.assertValueEqual(hunter.stance(), Stance.DRAWN, "stance");
        helper.assertValueEqual(hunter.stamina(), 0f, "stamina");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void perfectGuardOpensTheMountainfall(GameTestHelper helper) {
        for (boolean lowered : new boolean[] {false, true}) {
            var hunter = guarding(helper, CombatRules.PERFECT_GUARD_TICKS - 1);
            helper.assertValueEqual(blow(hunter, 0, 50), 0f, "health lost");
            helper.assertValueEqual(hunter.stamina(), 90f, "stamina, as for a weak blow");
            helper.assertValueEqual(hunter.player.getDeltaMovement().horizontalDistance(), 0.0, "push");
            helper.assertValueEqual(hunter.packets(), 1, "the client must learn it");
            hunter.ticks(CombatRules.GUARD_MIN_TICKS);
            if (lowered) {
                helper.assertTrue(hunter.asks(CombatAction.LOWER), "must lower the guard");
            }
            helper.assertTrue(hunter.asks(CombatAction.PRIMARY), "must charge");
            helper.assertValueEqual(hunter.stance(), Stance.CHARGING, "stance");
            helper.assertValueEqual(Combat.get(hunter.player).combo(), 2, "step");
            var golem = hunter.golem(4.5, 6.7);
            hunter.asks(CombatAction.RELEASE);
            hunter.ticks(TestHunter.move(Stance.CLEAVING, 2).hitsTo());
            helper.assertValueEqual(golem.getHealth(), golem.getMaxHealth() - 18, "health of the golem");
            golem.discard();
            hunter.leave();
        }
        helper.succeed();
    }

    @GameTest(template = "room")
    public static void openingEnds(GameTestHelper helper) {
        var hunter = guarding(helper, 0);
        blow(hunter, 0, 5);
        hunter.ticks(CombatRules.OPENING_TICKS);
        hunter.asks(CombatAction.PRIMARY);
        helper.assertValueEqual(hunter.stance(), Stance.KICKING, "stance once the opening is over");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void explosionsInFrontDoNotPush(GameTestHelper helper) {
        for (boolean front : new boolean[] {true, false}) {
            var hunter = guarding(helper, 0);
            var bomber = helper.spawnWithNoFreeWill(EntityType.PIG, new Vec3(4.5, 2, front ? 6.5 : 2.5));
            hunter.player.setDeltaMovement(Vec3.ZERO);
            helper.getLevel().explode(bomber, bomber.getX(), bomber.getY(), bomber.getZ(), 1.5f, Level.ExplosionInteraction.NONE);
            double push = hunter.player.getDeltaMovement().horizontalDistance();
            helper.assertTrue(front == (push == 0), "pushed by " + push + ", in front: " + front);
            bomber.discard();
            hunter.leave();
        }
        helper.succeed();
    }

    @GameTest(template = "room")
    public static void kickPushesAndReturnsToTheGuard(GameTestHelper helper) {
        var hunter = guarding(helper, 3);
        var zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new Vec3(4.5, 2, 5.6));
        var move = TestHunter.move(Stance.KICKING, 0);
        helper.assertTrue(hunter.asks(CombatAction.PRIMARY), "must kick");
        helper.assertValueEqual(hunter.stance(), Stance.KICKING, "stance");
        hunter.fight(move.cancelFrom() - 1);
        helper.assertTrue(zombie.getHealth() < zombie.getMaxHealth(), "the kick must hurt");
        double push = zombie.getDeltaMovement().z;
        helper.assertTrue(push > 0.5, "pushed by " + push);
        helper.assertFalse(hunter.asks(CombatAction.GUARD), "too early to guard");
        hunter.fight(1);
        helper.assertTrue(hunter.asks(CombatAction.GUARD), "must guard again");
        helper.assertTrue(hunter.asks(CombatAction.PRIMARY), "must kick again");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void tackleHalvesABlowAndKeepsGoing(GameTestHelper helper) {
        var hunter = TestHunter.drawn(helper, CENTER);
        double from = hunter.player.getZ();
        hunter.asks(CombatAction.PRIMARY);
        hunter.asks(CombatAction.SECONDARY);
        hunter.fight(3);
        helper.assertValueEqual(blow(hunter, 0, 8), 20f, "health lost behind the shoulder");
        helper.assertValueEqual(hunter.player.getDeltaMovement().horizontalDistance(), 0.0, "push");
        hunter.fight(8);
        double distance = hunter.player.getZ() - from;
        helper.assertTrue(Math.abs(distance - 1.5) < 0.1, "went " + distance + " blocks");
        helper.assertFalse(CombatRules.isBraced(Combat.get(hunter.player)), "the shoulder is back");
        helper.assertValueEqual(blow(hunter, 0, 8), 40f, "health lost afterwards");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void sheathesOnlyFromTheReadyStance(GameTestHelper helper) {
        var hunter = guarding(helper, 0);
        helper.assertFalse(Combat.tryStart(hunter.player, CombatAction.SHEATHE), "not while guarding");
        helper.assertFalse(hunter.asks(CombatAction.LOWER), "too early to lower the guard");
        hunter.ticks(CombatRules.GUARD_MIN_TICKS);
        helper.assertTrue(hunter.asks(CombatAction.LOWER), "must lower the guard");
        helper.assertTrue(Combat.tryStart(hunter.player, CombatAction.SHEATHE), "must sheathe");
        hunter.ticks(CombatRules.SHEATHE_TICKS);
        helper.assertValueEqual(Combat.get(hunter.player), CombatState.INITIAL, "state");
        hunter.succeed();
    }
}
