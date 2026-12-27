package dev.wyverncraft.probe;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.combat.Combat;
import dev.wyverncraft.combat.Rolls;
import dev.wyverncraft.combat.Swings;
import dev.wyverncraft.combat.rules.Attacks;
import dev.wyverncraft.combat.rules.CombatAction;
import dev.wyverncraft.combat.rules.CombatRules;
import dev.wyverncraft.combat.rules.CombatState;
import dev.wyverncraft.combat.rules.Stance;
import dev.wyverncraft.net.AttackRequest;
import dev.wyverncraft.net.RollRequest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The hunter stands in the middle and looks towards +z. */
@GameTestHolder(Wyverncraft.ID)
@PrefixGameTestTemplate(false)
public final class CleaveGameTests {
    private static final BlockPos CENTER = new BlockPos(4, 2, 4);
    private static final Attacks.Move CLEAVE = TestHunter.move(Stance.CLEAVING, 0);

    /** Charges for that long, releases, and waits for the end of the cleave. */
    private static void cleave(GameTestHelper helper, TestHunter hunter, int chargeTicks) {
        helper.assertTrue(hunter.asks(CombatAction.PRIMARY), "must charge");
        hunter.ticks(chargeTicks);
        helper.assertTrue(hunter.asks(CombatAction.RELEASE), "must release");
        hunter.ticks(CLEAVE.ticks());
        helper.assertValueEqual(hunter.stance(), Stance.DRAWN, "stance after the cleave");
    }

    private static void assertLost(GameTestHelper helper, LivingEntity target, float expected, String what) {
        helper.assertValueEqual(target.getMaxHealth() - target.getHealth(), expected, "health lost, " + what);
    }

    @GameTest(template = "room")
    public static void damageFollowsTheCharge(GameTestHelper helper) {
        var hunter = TestHunter.drawn(helper, CENTER);
        var golem = hunter.golem(4.5, 6.7);
        int[] held = {0, 11, 12, 24, 36, 48, 49};
        float[] damage = {10, 10, 16, 24, 36, 36, 24};
        for (int i = 0; i < held.length; i++) {
            golem.setHealth(golem.getMaxHealth());
            cleave(helper, hunter, held[i]);
            assertLost(helper, golem, damage[i], "charged for " + held[i] + " ticks");
        }
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void chargeHeldTooLongReleasesItself(GameTestHelper helper) {
        var hunter = TestHunter.drawn(helper, CENTER);
        var golem = hunter.golem(4.5, 6.7);
        hunter.asks(CombatAction.PRIMARY);
        // Looks away first: the forced cleave must follow the look at the moment of the release.
        hunter.player.setYRot(180);
        hunter.ticks(Attacks.FORCED_RELEASE_TICKS - 1);
        helper.assertValueEqual(hunter.stance(), Stance.CHARGING, "stance before the limit");
        hunter.player.setYRot(0);
        hunter.ticks(1);
        helper.assertValueEqual(hunter.stance(), Stance.CLEAVING, "stance at the limit");
        helper.assertFalse(hunter.asks(CombatAction.RELEASE), "nothing left to release");
        hunter.ticks(CLEAVE.ticks());
        assertLost(helper, golem, 24, "forced release");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void cleaveHitsOnlyInFrontAndOnlyInItsWindow(GameTestHelper helper) {
        var hunter = TestHunter.drawn(helper, CENTER);
        var front = hunter.golem(4.5, 6.7);
        var behind = hunter.golem(4.5, 1.8);
        var side = hunter.golem(6.7, 4.5);
        var far = hunter.golem(4.5, 8.7);
        hunter.asks(CombatAction.PRIMARY);
        hunter.asks(CombatAction.RELEASE);
        hunter.ticks(CLEAVE.hitsFrom() - 1);
        assertLost(helper, front, 0, "before the first hit tick");
        hunter.ticks(CLEAVE.ticks() - CLEAVE.hitsFrom() + 1);
        assertLost(helper, front, 10, "in front");
        assertLost(helper, behind, 0, "behind");
        assertLost(helper, side, 0, "beside");
        assertLost(helper, far, 0, "out of reach");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void wallsStopTheBlade(GameTestHelper helper) {
        var hunter = TestHunter.drawn(helper, CENTER);
        var golem = hunter.golem(4.5, 6.8);
        for (int x = 3; x <= 5; x++) {
            for (int y = 2; y <= 5; y++) {
                helper.setBlock(new BlockPos(x, y, 5), Blocks.STONE);
            }
        }
        cleave(helper, hunter, 0);
        assertLost(helper, golem, 0, "behind a wall");
        for (int x = 3; x <= 5; x++) {
            for (int y = 2; y <= 5; y++) {
                helper.setBlock(new BlockPos(x, y, 5), Blocks.AIR);
            }
        }
        cleave(helper, hunter, 0);
        assertLost(helper, golem, 10, "without the wall");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void turningDuringTheSwingChangesNothing(GameTestHelper helper) {
        var hunter = TestHunter.drawn(helper, CENTER);
        var front = hunter.golem(4.5, 6.7);
        var side = hunter.golem(6.7, 4.5);
        hunter.asks(CombatAction.PRIMARY);
        hunter.asks(CombatAction.RELEASE);
        for (int i = 0; i < CLEAVE.ticks(); i++) {
            hunter.player.setYRot(hunter.player.getYRot() + 110);
            hunter.ticks(1);
        }
        assertLost(helper, front, 10, "in the locked direction");
        assertLost(helper, side, 0, "where the camera went");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void earlierBlowsDoNotProtect(GameTestHelper helper) {
        var hunter = TestHunter.drawn(helper, CENTER);
        var golem = hunter.golem(4.5, 6.7);
        hunter.asks(CombatAction.PRIMARY);
        hunter.asks(CombatAction.RELEASE);
        hunter.ticks(CLEAVE.hitsFrom() - 1);
        golem.hurt(golem.damageSources().generic(), 50);
        hunter.ticks(CLEAVE.ticks());
        assertLost(helper, golem, 60, "after a stronger blow");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void impossibleAttacksAreRefusedAndAnswered(GameTestHelper helper) {
        var hunter = new TestHunter(helper, CENTER);
        assertRefused(helper, hunter, CombatAction.PRIMARY, 0, "sheathed");
        Combat.tryStart(hunter.player, CombatAction.DRAW);
        hunter.packets();
        assertRefused(helper, hunter, CombatAction.PRIMARY, 0, "drawing");
        hunter.ticks(CombatRules.DRAW_TICKS);
        hunter.packets();
        assertRefused(helper, hunter, CombatAction.RELEASE, 0, "nothing charged");
        assertRefused(helper, hunter, CombatAction.PRIMARY, Float.NaN, "no direction");
        for (var other : new CombatAction[] {CombatAction.ROLL, CombatAction.SHEATHE, CombatAction.DRAW}) {
            assertRefused(helper, hunter, other, 0, "not an attack: " + other);
        }
        helper.assertTrue(hunter.asks(CombatAction.PRIMARY), "must charge");
        hunter.packets();
        assertRefused(helper, hunter, CombatAction.PRIMARY, 0, "already charging");
        hunter.succeed();
    }

    private static void assertRefused(GameTestHelper helper, TestHunter hunter, CombatAction action, float yaw, String why) {
        CombatState before = Combat.get(hunter.player);
        Swings.answer(hunter.player, new AttackRequest(action, yaw));
        helper.assertTrue(Combat.get(hunter.player) == before, "must be refused, " + why);
        helper.assertValueEqual(hunter.packets(), 1, "answers when " + why);
    }

    @GameTest(template = "room")
    public static void rollCancelsLateCleavesAndAnyCharge(GameTestHelper helper) {
        var hunter = TestHunter.drawn(helper, CENTER);
        var east = new RollRequest(1, 0);
        hunter.asks(CombatAction.PRIMARY);
        hunter.asks(CombatAction.RELEASE);
        hunter.ticks(CLEAVE.cancelFrom() - 1);
        Rolls.answer(hunter.player, east);
        helper.assertFalse(hunter.asks(CombatAction.PRIMARY), "too early to charge again");
        helper.assertValueEqual(hunter.stance(), Stance.CLEAVING, "stance before the cancel tick");
        hunter.ticks(1);
        Rolls.answer(hunter.player, east);
        helper.assertValueEqual(hunter.stance(), Stance.ROLLING, "stance at the cancel tick");
        hunter.ticks(CombatRules.ROLL_TICKS);
        hunter.asks(CombatAction.PRIMARY);
        hunter.ticks(1);
        Rolls.answer(hunter.player, east);
        helper.assertValueEqual(hunter.stance(), Stance.ROLLING, "stance after rolling out of a charge");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void unequippingOrDeathEndsTheCharge(GameTestHelper helper) {
        for (boolean dies : new boolean[] {false, true}) {
            var hunter = TestHunter.drawn(helper, CENTER);
            var golem = hunter.golem(4.5, 6.7);
            hunter.asks(CombatAction.PRIMARY);
            hunter.ticks(20);
            if (dies) {
                hunter.player.kill();
            } else {
                hunter.equip(ItemStack.EMPTY);
            }
            helper.assertFalse(hunter.asks(CombatAction.RELEASE), "no cleave without the weapon");
            hunter.ticks(1);
            helper.assertValueEqual(hunter.stance(), Stance.SHEATHED, "stance");
            helper.assertFalse(hunter.player.getAttribute(Attributes.MOVEMENT_SPEED).hasModifier(Combat.SPEED_MODIFIER), "stale modifier");
            assertLost(helper, golem, 0, "no swing");
            golem.discard();
            hunter.leave();
        }
        helper.succeed();
    }

    @GameTest(template = "room")
    public static void rootedWhileChargingAndCleaving(GameTestHelper helper) {
        var hunter = TestHunter.drawn(helper, CENTER);
        double normal = hunter.player.getAttributeBaseValue(Attributes.MOVEMENT_SPEED);
        hunter.asks(CombatAction.PRIMARY);
        helper.assertValueEqual(hunter.player.getAttributeValue(Attributes.MOVEMENT_SPEED), 0.0, "charging speed");
        var from = hunter.player.position();
        hunter.player.zza = 1;
        hunter.ticks(10);
        helper.assertTrue(hunter.player.position().distanceTo(from) < 1e-3, "walked while charging");
        hunter.player.zza = 0;
        hunter.asks(CombatAction.RELEASE);
        helper.assertValueEqual(hunter.player.getAttributeValue(Attributes.MOVEMENT_SPEED), 0.0, "cleaving speed");
        hunter.ticks(CLEAVE.ticks());
        double after = hunter.player.getAttributeValue(Attributes.MOVEMENT_SPEED);
        helper.assertTrue(Math.abs(after / normal - CombatRules.DRAWN_SPEED) < 1e-6, "speed afterwards " + after);
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void packetsOnlyOnChanges(GameTestHelper helper) {
        var hunter = TestHunter.drawn(helper, CENTER);
        hunter.golem(4.5, 6.7);
        hunter.asks(CombatAction.PRIMARY);
        helper.assertValueEqual(hunter.packets(), 1, "packets for the charge");
        hunter.ticks(40);
        helper.assertValueEqual(hunter.packets(), 0, "packets while charging");
        hunter.asks(CombatAction.RELEASE);
        helper.assertValueEqual(hunter.packets(), 1, "packets for the release");
        hunter.ticks(CLEAVE.ticks());
        helper.assertValueEqual(hunter.packets(), 2, "packets for the impact and the end");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void creativeFightsAndSpectatorsDoNot(GameTestHelper helper) {
        var hunter = TestHunter.drawn(helper, CENTER);
        var golem = hunter.golem(4.5, 6.7);
        hunter.player.setGameMode(GameType.CREATIVE);
        cleave(helper, hunter, 0);
        assertLost(helper, golem, 10, "from a creative player");
        hunter.asks(CombatAction.PRIMARY);
        hunter.player.setGameMode(GameType.SPECTATOR);
        helper.assertFalse(hunter.asks(CombatAction.RELEASE), "spectators do not attack");
        hunter.ticks(1);
        helper.assertValueEqual(hunter.stance(), Stance.SHEATHED, "stance of a spectator");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void sparesProtectedPlayers(GameTestHelper helper) {
        var hunter = TestHunter.drawn(helper, CENTER);
        var other = new TestHunter(helper, new BlockPos(4, 2, 6));
        var server = helper.getLevel().getServer();
        boolean pvpBefore = server.isPvpAllowed();
        server.setPvpAllowed(true);
        cleave(helper, hunter, 0);
        assertLost(helper, other.player, 50, "pvp allowed");
        for (String protection : new String[] {"creative", "spectator", "pvp", "team"}) {
            other.player.setHealth(other.player.getMaxHealth());
            other.player.setGameMode(switch (protection) {
                case "creative" -> GameType.CREATIVE;
                case "spectator" -> GameType.SPECTATOR;
                default -> GameType.SURVIVAL;
            });
            var scores = helper.getLevel().getScoreboard();
            var team = scores.addPlayerTeam("wyverncraft_test");
            team.setAllowFriendlyFire(false);
            if (protection.equals("team")) {
                scores.addPlayerToTeam(hunter.player.getScoreboardName(), team);
                scores.addPlayerToTeam(other.player.getScoreboardName(), team);
            }
            server.setPvpAllowed(!protection.equals("pvp"));
            cleave(helper, hunter, 0);
            server.setPvpAllowed(pvpBefore);
            scores.removePlayerTeam(team);
            assertLost(helper, other.player, 0, "protected by " + protection);
        }
        other.leave();
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void sparesOwnPetsAndInvulnerable(GameTestHelper helper) {
        var hunter = TestHunter.drawn(helper, CENTER);
        var wolf = helper.spawnWithNoFreeWill(EntityType.WOLF, new BlockPos(4, 2, 6));
        wolf.tame(hunter.player);
        cleave(helper, hunter, 0);
        assertLost(helper, wolf, 0, "own wolf");
        wolf.discard();
        var golem = hunter.golem(4.5, 6.7);
        golem.setInvulnerable(true);
        hunter.packets();
        cleave(helper, hunter, 0);
        assertLost(helper, golem, 0, "invulnerable");
        helper.assertValueEqual(hunter.packets(), 3, "packets without an impact");
        hunter.succeed();
    }
}
