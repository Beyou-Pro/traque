package dev.traque.probe;

import dev.traque.Traque;
import dev.traque.combat.Combat;
import dev.traque.combat.rules.CombatAction;
import dev.traque.damage.Weapons;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

import static net.minecraft.world.InteractionHand.MAIN_HAND;
import static net.minecraft.world.InteractionHand.OFF_HAND;

@GameTestHolder(Traque.ID)
@PrefixGameTestTemplate(false)
public final class WhetstoneGameTests {
    private static final int TICKS = 60;

    private static TestHunter hunter(GameTestHelper helper, ItemStack main, ItemStack off) {
        var hunter = new TestHunter(helper, new BlockPos(4, 2, 2));
        hunter.player.setItemInHand(MAIN_HAND, main);
        hunter.player.setItemInHand(OFF_HAND, off);
        hunter.ticks(1);
        return hunter;
    }

    /** What the server does when a client clicks, and whether the stone is then in use. */
    private static boolean use(TestHunter hunter, InteractionHand hand) {
        var player = hunter.player;
        player.gameMode.useItem(player, player.level(), player.getItemInHand(hand), hand);
        return player.isUsingItem();
    }

    @GameTest(template = "room")
    public static void sharpensTheWeaponInTheOtherHand(GameTestHelper helper) {
        for (var hand : InteractionHand.values()) {
            var weapon = EdgeGameTests.worn(Traque.HUNTERS_GREATSWORD, 70);
            var stone = Traque.WHETSTONE.toStack();
            var hunter = hand == MAIN_HAND ? hunter(helper, stone, weapon) : hunter(helper, weapon, stone);
            // More worn, but not in a hand.
            var other = EdgeGameTests.worn(Traque.EMBER_GREATSWORD, 90);
            hunter.player.getInventory().setItem(5, other);
            helper.assertTrue(use(hunter, hand), "must start, " + hand);
            hunter.ticks(TICKS - 1);
            helper.assertValueEqual(Weapons.edgeLost(weapon), 70, "points lost one tick too early, " + hand);
            hunter.ticks(1);
            helper.assertValueEqual(Weapons.edgeLost(weapon), 0, "points lost, " + hand);
            helper.assertValueEqual(Weapons.edgeLost(other), 90, "points lost by the other, " + hand);
            helper.assertFalse(hunter.player.isUsingItem(), "must end");
            helper.assertValueEqual(hunter.player.getItemInHand(hand).getCount(), 1, "stones left");
            helper.assertValueEqual(hunter.sounds(SoundEvents.TRIDENT_RETURN), 1, "rings");
            helper.assertFalse(use(hunter, hand), "nothing to do on a sharp weapon");
            hunter.leave();
        }
        helper.succeed();
    }

    @GameTest(template = "room")
    public static void choosesTheMostWornOfTheHotbar(GameTestHelper helper) {
        var hunter = hunter(helper, Traque.WHETSTONE.toStack(), ItemStack.EMPTY);
        helper.assertFalse(use(hunter, MAIN_HAND), "nothing to sharpen");
        var little = EdgeGameTests.worn(Traque.HUNTERS_GREATSWORD, 10);
        var most = EdgeGameTests.worn(Traque.KEEN_GREATSWORD, 40);
        var away = EdgeGameTests.worn(Traque.HUNTERS_GREATSWORD, 100);
        hunter.player.getInventory().setItem(3, little);
        hunter.player.getInventory().setItem(8, most);
        hunter.player.getInventory().setItem(9, away);
        for (var expected : List.of(List.of(10, 0, 100), List.of(0, 0, 100))) {
            helper.assertTrue(use(hunter, MAIN_HAND), "must start");
            hunter.ticks(TICKS);
            helper.assertValueEqual(List.of(Weapons.edgeLost(little), Weapons.edgeLost(most), Weapons.edgeLost(away)), expected, "points lost");
        }
        helper.assertFalse(use(hunter, MAIN_HAND), "the bag does not count");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void stoppedWithoutGain(GameTestHelper helper) {
        var weapon = EdgeGameTests.worn(Traque.HUNTERS_GREATSWORD, 70);
        var hunter = hunter(helper, weapon, Traque.WHETSTONE.toStack());
        List<Runnable> stops = List.of(hunter.player::releaseUsingItem,
                () -> hunter.player.hurt(hunter.player.damageSources().generic(), 1),
                () -> Combat.tryStart(hunter.player, CombatAction.DRAW));
        for (var stop : stops) {
            helper.assertTrue(use(hunter, OFF_HAND), "must start");
            hunter.ticks(TICKS - 1);
            stop.run();
            helper.assertFalse(hunter.player.isUsingItem(), "must stop");
            hunter.ticks(5);
            helper.assertValueEqual(Weapons.edgeLost(weapon), 70, "points lost");
        }
        hunter.ticks(10);
        helper.assertFalse(use(hunter, OFF_HAND), "not with the weapon out");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void isCrafted(GameTestHelper helper) {
        var level = helper.getLevel();
        var flint = new ItemStack(Items.FLINT);
        var stone = new ItemStack(Items.SMOOTH_STONE);
        var recipe = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, CraftingInput.of(1, 2, List.of(flint, stone)), level);
        helper.assertTrue(recipe.isPresent() && recipe.get().value().getResultItem(level.registryAccess()).is(Traque.WHETSTONE), "flint above stone");
        helper.assertTrue(level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, CraftingInput.of(1, 2, List.of(stone, flint)), level).isEmpty(),
                "not the other way round");
        helper.succeed();
    }
}
