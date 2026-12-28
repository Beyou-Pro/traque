package dev.wyverncraft.probe;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.combat.Combat;
import dev.wyverncraft.combat.rules.CombatAction;
import dev.wyverncraft.content.Greatswords;
import dev.wyverncraft.content.Supplies;
import dev.wyverncraft.damage.Weapons;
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

@GameTestHolder(Wyverncraft.ID)
@PrefixGameTestTemplate(false)
public final class WhetstoneGameTests {
    private static final int TICKS = 60;

    private static TestHunter hunter(GameTestHelper helper, ItemStack weapon, ItemStack main, ItemStack off) {
        var hunter = new TestHunter(helper, new BlockPos(4, 2, 2));
        hunter.equip(weapon);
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
    public static void sharpensTheEquippedWeaponFromEitherHand(GameTestHelper helper) {
        for (var hand : InteractionHand.values()) {
            var weapon = EdgeGameTests.worn(Greatswords.HUNTERS_GREATSWORD, 70);
            // More worn, but only carried.
            var held = EdgeGameTests.worn(Greatswords.EMBER_GREATSWORD, 90);
            var carried = EdgeGameTests.worn(Greatswords.KEEN_GREATSWORD, 100);
            var stone = Supplies.WHETSTONE.toStack();
            var hunter = hand == MAIN_HAND ? hunter(helper, weapon, stone, held) : hunter(helper, weapon, held, stone);
            hunter.player.getInventory().setItem(5, carried);
            helper.assertTrue(use(hunter, hand), "must start, " + hand);
            hunter.ticks(TICKS - 1);
            helper.assertValueEqual(Weapons.edgeLost(weapon), 70, "points lost one tick too early, " + hand);
            hunter.ticks(1);
            helper.assertValueEqual(List.of(Weapons.edgeLost(weapon), Weapons.edgeLost(held), Weapons.edgeLost(carried)), List.of(0, 90, 100),
                    "points lost, " + hand);
            helper.assertFalse(hunter.player.isUsingItem(), "must end");
            helper.assertValueEqual(hunter.player.getItemInHand(hand).getCount(), 1, "stones left");
            helper.assertValueEqual(hunter.sounds(SoundEvents.TRIDENT_RETURN), 1, "rings");
            helper.assertFalse(use(hunter, hand), "nothing to do on a sharp weapon");
            hunter.equip(ItemStack.EMPTY);
            helper.assertFalse(use(hunter, hand), "nothing to do without a weapon");
            hunter.leave();
        }
        helper.succeed();
    }

    @GameTest(template = "room")
    public static void stoppedWithoutGain(GameTestHelper helper) {
        var weapon = EdgeGameTests.worn(Greatswords.HUNTERS_GREATSWORD, 70);
        var hunter = hunter(helper, weapon, ItemStack.EMPTY, Supplies.WHETSTONE.toStack());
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
        helper.assertTrue(recipe.isPresent() && recipe.get().value().getResultItem(level.registryAccess()).is(Supplies.WHETSTONE), "flint above stone");
        helper.assertTrue(level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, CraftingInput.of(1, 2, List.of(stone, flint)), level).isEmpty(),
                "not the other way round");
        helper.succeed();
    }
}
