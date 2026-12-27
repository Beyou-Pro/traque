package dev.wyverncraft.probe;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.dummy.TrainingDummies;
import dev.wyverncraft.dummy.TrainingDummy;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

@GameTestHolder(Wyverncraft.ID)
@PrefixGameTestTemplate(false)
public final class DummyGameTests {
    private static final BlockPos PLAYER = new BlockPos(4, 2, 2), DUMMY = new BlockPos(4, 2, 4);

    static InteractionResult useItem(GameTestHelper helper, TestHunter hunter, BlockPos floor) {
        var block = helper.absolutePos(floor);
        var top = new BlockHitResult(block.getCenter().add(0, 0.5, 0), Direction.UP, block, false);
        return hunter.player.gameMode.useItemOn(hunter.player, helper.getLevel(),
                hunter.player.getMainHandItem(), InteractionHand.MAIN_HAND, top);
    }

    private static TestHunter holding(GameTestHelper helper, ItemStack stack) {
        var hunter = new TestHunter(helper, PLAYER);
        hunter.player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        return hunter;
    }

    private static TrainingDummy place(GameTestHelper helper, TestHunter hunter) {
        hunter.player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(TrainingDummies.ITEM.get()));
        helper.assertTrue(useItem(helper, hunter, DUMMY.below()).consumesAction(), "must place the dummy");
        return only(helper);
    }

    private static TrainingDummy only(GameTestHelper helper) {
        var dummies = helper.getEntities(TrainingDummies.ENTITY.get());
        helper.assertValueEqual(dummies.size(), 1, "dummies in the room");
        return dummies.getFirst();
    }

    private static void strike(TestHunter hunter, TrainingDummy dummy, float damage) {
        dummy.invulnerableTime = 0;
        dummy.hurt(hunter.player.damageSources().playerAttack(hunter.player), damage);
    }

    private static void assertWell(GameTestHelper helper, TrainingDummy dummy, Vec3 position) {
        helper.assertTrue(dummy.isAlive(), "must be alive");
        helper.assertValueEqual(dummy.getHealth(), dummy.getMaxHealth(), "health");
        helper.assertValueEqual(dummy.position(), position, "position");
    }

    private static int items(GameTestHelper helper, TestHunter hunter) {
        return hunter.player.getInventory().countItem(TrainingDummies.ITEM.get())
                + helper.getEntities(EntityType.ITEM).stream().map(ItemEntity::getItem)
                .filter(stack -> stack.is(TrainingDummies.ITEM.get())).mapToInt(ItemStack::getCount).sum();
    }

    @GameTest(template = "room")
    public static void itemPlacesADummyFacingThePlayer(GameTestHelper helper) {
        var hunter = holding(helper, new ItemStack(TrainingDummies.ITEM.get(), 2));
        hunter.player.setYRot(30);
        helper.assertTrue(useItem(helper, hunter, DUMMY.below()).consumesAction(), "must place");
        var dummy = only(helper);
        helper.assertValueEqual(dummy.position(), helper.absoluteVec(DUMMY.getBottomCenter()), "position");
        for (float yaw : new float[] {dummy.getYRot(), dummy.yBodyRot, dummy.getYHeadRot()}) {
            helper.assertTrue(Math.abs(Mth.degreesDifference(yaw, 210)) < 0.01, "faces " + yaw);
        }
        helper.assertValueEqual(hunter.player.getMainHandItem().getCount(), 1, "items left");
        helper.assertFalse(useItem(helper, hunter, DUMMY.below()).consumesAction(), "the place is taken");
        only(helper);
        helper.assertValueEqual(hunter.player.getMainHandItem().getCount(), 1, "items left after the refusal");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void creativePlacingKeepsTheItem(GameTestHelper helper) {
        var hunter = holding(helper, new ItemStack(TrainingDummies.ITEM.get()));
        hunter.player.setGameMode(GameType.CREATIVE);
        useItem(helper, hunter, DUMMY.below());
        helper.assertTrue(only(helper).shouldBeSaved(), "saved like any other");
        helper.assertValueEqual(hunter.player.getMainHandItem().getCount(), 1, "items left");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void standsOnTheRealFloor(GameTestHelper helper) {
        helper.setBlock(DUMMY, Blocks.STONE_SLAB);
        var hunter = holding(helper, new ItemStack(TrainingDummies.ITEM.get()));
        helper.assertTrue(useItem(helper, hunter, DUMMY).consumesAction(), "must place on a slab");
        helper.assertValueEqual(helper.relativeVec(only(helper).position()).y, 2.5, "height on a slab");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void recordsDamageAndTellsPlayers(GameTestHelper helper) {
        var hunter = new TestHunter(helper, PLAYER);
        // The server only talks about the entities of chunks it has already sent, so play the client that receives them.
        helper.getLevel().getChunkSource().move(hunter.player);
        hunter.player.connection.chunkSender.onChunkBatchReceivedByClient(64);
        helper.runAfterDelay(10, () -> {
            var dummy = place(helper, hunter);
            hunter.packets();
            strike(hunter, dummy, 7);
            strike(hunter, dummy, 36);
            helper.assertValueEqual(dummy.series().total(), 43.0, "total");
            helper.assertValueEqual(dummy.series().hits(), 2, "hits");
            helper.assertValueEqual(hunter.packets(), 2, "packets, one per hit");
            assertWell(helper, dummy, helper.absoluteVec(DUMMY.getBottomCenter()));
            hunter.succeed();
        });
    }

    @GameTest(template = "room")
    public static void vanillaWeaponsWork(GameTestHelper helper) {
        var hunter = new TestHunter(helper, PLAYER);
        var dummy = place(helper, hunter);
        hunter.player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_SWORD));
        hunter.ticks(30);
        hunter.player.attack(dummy);
        helper.assertValueEqual(dummy.series().hits(), 1, "hits");
        helper.assertValueEqual(dummy.series().total(), 7.0, "damage of a diamond sword");
        hunter.succeed();
    }

    @GameTest(template = "room", timeoutTicks = 120)
    public static void summaryComesThreeSecondsAfterTheLastHit(GameTestHelper helper) {
        var hunter = new TestHunter(helper, PLAYER);
        var dummy = place(helper, hunter);
        strike(hunter, dummy, 10);
        hunter.actionBar();
        helper.runAfterDelay(55, () -> {
            helper.assertValueEqual(dummy.series().hits(), 1, "hits before the end");
            helper.assertTrue(summaries(hunter).isEmpty(), "too early");
        });
        helper.runAfterDelay(65, () -> {
            helper.assertValueEqual(summaries(hunter),
                    List.of(Component.translatable("message.wyverncraft.training_summary", "10", 1, "10")), "summary");
            helper.assertValueEqual(dummy.series().hits(), 0, "hits of the next series");
        });
        helper.runAfterDelay(100, () -> {
            helper.assertTrue(summaries(hunter).isEmpty(), "only one summary");
            hunter.succeed();
        });
    }

    /** Without what the hunts of the rooms around tell everybody close to them. */
    private static List<Component> summaries(TestHunter hunter) {
        return hunter.actionBar().stream().filter(line -> line.getContents() instanceof TranslatableContents text
                && text.getKey().equals("message.wyverncraft.training_summary")).toList();
    }

    @GameTest(template = "room")
    public static void neverDiesNorMoves(GameTestHelper helper) {
        var hunter = new TestHunter(helper, PLAYER);
        var dummy = place(helper, hunter);
        var where = dummy.position();
        for (float damage : new float[] {1_000, 1e9f, Float.MAX_VALUE, Float.POSITIVE_INFINITY, Float.NaN, 5}) {
            strike(hunter, dummy, damage);
            assertWell(helper, dummy, where);
        }
        dummy.invulnerableTime = 0;
        dummy.hurt(dummy.damageSources().lava(), 100);
        dummy.invulnerableTime = 0;
        dummy.hurt(dummy.damageSources().inWall(), 100);
        helper.assertValueEqual(dummy.series().hits(), 5, "hits, without nonsense, lava and walls");
        dummy.knockback(5, 1, 1);
        dummy.push(2, 2, 2);
        helper.getLevel().explode(hunter.player, where.x + 1, where.y, where.z, 3, Level.ExplosionInteraction.NONE);
        helper.runAfterDelay(20, () -> {
            assertWell(helper, dummy, where);
            hunter.succeed();
        });
    }

    @GameTest(template = "room")
    public static void killCommandRemovesIt(GameTestHelper helper) {
        var hunter = new TestHunter(helper, PLAYER);
        var dummy = place(helper, hunter);
        var server = helper.getLevel().getServer();
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "kill " + dummy.getStringUUID());
        helper.assertTrue(dummy.isRemoved(), "must be gone");
        helper.assertValueEqual(items(helper, hunter), 0, "items dropped");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void pickupGivesExactlyOneItem(GameTestHelper helper) {
        var hunter = new TestHunter(helper, PLAYER);
        var player = hunter.player;
        var dummy = place(helper, hunter);
        dummy.setCustomName(Component.literal("Bob"));

        player.interactOn(dummy, InteractionHand.MAIN_HAND);
        helper.assertTrue(dummy.isAlive(), "standing players leave it");
        player.setShiftKeyDown(true);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
        player.interactOn(dummy, InteractionHand.MAIN_HAND);
        helper.assertTrue(dummy.isAlive(), "the hand must be empty");

        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.interactOn(dummy, InteractionHand.MAIN_HAND);
        helper.assertTrue(dummy.isRemoved(), "must be picked up");
        // A second request about the same dummy, even with a free hand again.
        player.getInventory().setItem(20, player.getMainHandItem());
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.interactOn(dummy, InteractionHand.MAIN_HAND);
        helper.assertValueEqual(items(helper, hunter), 1, "items");
        helper.assertValueEqual(player.getInventory().getItem(20).getHoverName().getString(), "Bob", "name");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void survivesSaveAndReload(GameTestHelper helper) {
        var hunter = new TestHunter(helper, PLAYER);
        hunter.player.setYRot(30);
        var dummy = place(helper, hunter);
        strike(hunter, dummy, 1_000);
        var where = dummy.position();
        var saved = new CompoundTag();
        helper.assertTrue(dummy.save(saved), "must be saved");
        dummy.discard();

        Entity loaded = EntityType.loadEntityRecursive(saved, helper.getLevel(), entity -> entity);
        helper.assertTrue(helper.getLevel().addFreshEntity(loaded), "must come back");
        helper.runAfterDelay(5, () -> {
            var again = only(helper);
            assertWell(helper, again, where);
            helper.assertTrue(Math.abs(Mth.degreesDifference(again.yBodyRot, 210)) < 0.01, "faces " + again.yBodyRot);
            strike(hunter, again, 5);
            helper.assertValueEqual(again.series().total(), 5.0, "total after the reload");
            hunter.succeed();
        });
    }
}
