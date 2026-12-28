package dev.wyverncraft.probe;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.combat.Combat;
import dev.wyverncraft.combat.Rolls;
import dev.wyverncraft.combat.rules.CombatAction;
import dev.wyverncraft.combat.rules.CombatRules;
import dev.wyverncraft.combat.rules.CombatState;
import dev.wyverncraft.combat.rules.Stamina;
import dev.wyverncraft.combat.rules.Stance;
import dev.wyverncraft.content.Greatswords;
import dev.wyverncraft.net.RollRequest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Wyverncraft.ID)
@PrefixGameTestTemplate(false)
public final class RollGameTests {
    private static final BlockPos START = new BlockPos(2, 2, 4);
    private static final RollRequest EAST = new RollRequest(1, 0);

    private static Stance stance(TestHunter hunter) {
        return Combat.get(hunter.player).stance();
    }

    /** What the rolling client does on each tick, with the real physics. */
    private static void rollTicks(TestHunter hunter, int count) {
        for (int i = 0; i < count; i++) {
            Rolls.push(hunter.player);
            hunter.ticks(1);
        }
    }

    private static TestHunter rolling(GameTestHelper helper, BlockPos where) {
        var hunter = new TestHunter(helper, where);
        Rolls.answer(hunter.player, EAST);
        helper.assertValueEqual(stance(hunter), Stance.ROLLING, "stance");
        return hunter;
    }

    @GameTest(template = "room")
    public static void rollCoversThreeBlocks(GameTestHelper helper) {
        var hunter = new TestHunter(helper, START);
        Combat.tryStart(hunter.player, CombatAction.DRAW);
        hunter.ticks(CombatRules.DRAW_TICKS);
        hunter.packets();
        double from = hunter.player.getX();
        Rolls.answer(hunter.player, EAST);
        helper.assertValueEqual(hunter.stamina(), 75f, "stamina after a roll");
        rollTicks(hunter, CombatRules.ROLL_TICKS);
        double distance = hunter.player.getX() - from;
        helper.assertTrue(Math.abs(distance - 3) < 0.1, "rolled " + distance + " blocks with the weapon out");
        helper.assertValueEqual(stance(hunter), Stance.DRAWN, "stance after the roll");
        helper.assertValueEqual(hunter.packets(), 2, "packets for start and end");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void rollNeedsStaminaAndWeapon(GameTestHelper helper) {
        var hunter = new TestHunter(helper, START);
        var tired = new CombatState(Stance.SHEATHED, 0, new Stamina(CombatRules.ROLL_COST - 1), false);
        Combat.store(hunter.player, tired);
        Rolls.answer(hunter.player, EAST);
        helper.assertValueEqual(Combat.get(hunter.player), tired, "state when too tired");
        helper.assertValueEqual(hunter.packets(), 1, "the client must be told no");
        Combat.store(hunter.player, CombatState.INITIAL);
        hunter.equip(ItemStack.EMPTY);
        hunter.player.setItemInHand(InteractionHand.MAIN_HAND, Greatswords.HUNTERS_GREATSWORD.toStack());
        Rolls.answer(hunter.player, EAST);
        helper.assertValueEqual(Combat.get(hunter.player), CombatState.INITIAL, "state without the weapon");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void badDirectionsAreRefused(GameTestHelper helper) {
        var hunter = new TestHunter(helper, START);
        helper.assertTrue(Rolls.start(hunter.player) != CombatState.INITIAL, "only the direction must be wrong");
        for (var bad : new RollRequest[] {new RollRequest(Float.NaN, 0), new RollRequest(100, 0), new RollRequest(0, 0)}) {
            Rolls.answer(hunter.player, bad);
            helper.assertValueEqual(Combat.get(hunter.player), CombatState.INITIAL, "state after " + bad);
        }
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void safeOnlyInsideTheWindow(GameTestHelper helper) {
        var hunter = rolling(helper, START);
        for (int tick = 0; tick < CombatRules.ROLL_TICKS; tick++) {
            boolean safe = tick >= CombatRules.ROLL_SAFE_FROM && tick < CombatRules.ROLL_SAFE_FROM + CombatRules.ROLL_SAFE_TICKS;
            helper.assertValueEqual(hit(hunter), !safe, "hurt at tick " + tick);
            hunter.ticks(1);
        }
        helper.assertTrue(hit(hunter), "hurt after the roll");
        hunter.succeed();
    }

    /** Clears the protections of the game itself, so that only the roll can stop the damage. */
    private static boolean hit(TestHunter hunter) {
        var player = hunter.player;
        player.setHealth(player.getMaxHealth());
        player.invulnerableTime = 0;
        player.hurt(player.damageSources().generic(), 1);
        return player.getHealth() < player.getMaxHealth();
    }

    @GameTest(template = "room")
    public static void voidIgnoresTheRoll(GameTestHelper helper) {
        var hunter = rolling(helper, START);
        hunter.ticks(CombatRules.ROLL_SAFE_FROM);
        helper.assertTrue(CombatRules.isInvulnerable(Combat.get(hunter.player)), "inside the window");
        float before = hunter.player.getHealth();
        hunter.player.hurt(hunter.player.damageSources().fellOutOfWorld(), 4);
        helper.assertValueEqual(hunter.player.getHealth(), before - 20, "health after the void");
        hunter.player.kill();
        helper.assertTrue(hunter.player.isDeadOrDying(), "/kill still works");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void wallsStopTheRoll(GameTestHelper helper) {
        for (int y = 2; y <= 3; y++) {
            helper.setBlock(new BlockPos(4, y, 4), Blocks.STONE);
        }
        var hunter = rolling(helper, START);
        rollTicks(hunter, CombatRules.ROLL_TICKS);
        double x = helper.relativeVec(hunter.player.position()).x;
        helper.assertTrue(x > 3.5 && x <= 3.71, "stopped at " + x + " instead of against the wall");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void rollFallsOffLedges(GameTestHelper helper) {
        for (int y = 2; y <= 3; y++) {
            helper.setBlock(new BlockPos(2, y, 4), Blocks.STONE);
        }
        var hunter = rolling(helper, new BlockPos(2, 4, 4));
        rollTicks(hunter, CombatRules.ROLL_TICKS);
        double y = helper.relativeVec(hunter.player.position()).y;
        helper.assertTrue(y < 3, "still at height " + y);
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void noRollInMidAir(GameTestHelper helper) {
        var hunter = new TestHunter(helper, START);
        hunter.player.setPos(hunter.player.position().add(0, 2, 0));
        hunter.ticks(2);
        Rolls.answer(hunter.player, EAST);
        helper.assertValueEqual(Combat.get(hunter.player), CombatState.INITIAL, "state in mid-air");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void unequippingEndsTheRoll(GameTestHelper helper) {
        var hunter = rolling(helper, START);
        hunter.ticks(CombatRules.ROLL_SAFE_FROM);
        hunter.equip(ItemStack.EMPTY);
        hunter.ticks(1);
        helper.assertValueEqual(stance(hunter), Stance.SHEATHED, "stance");
        helper.assertTrue(hit(hunter), "no safety left");
        hunter.succeed();
    }
}
