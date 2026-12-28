package dev.wyverncraft.probe;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.combat.Combat;
import dev.wyverncraft.combat.rules.CombatAction;
import dev.wyverncraft.combat.rules.Stance;
import dev.wyverncraft.hub.rules.Bout;
import dev.wyverncraft.hub.rules.Rival;
import dev.wyverncraft.hub.social.ArmWrestling;
import dev.wyverncraft.hub.social.BenchBlock;
import dev.wyverncraft.hub.social.BoutShown;
import dev.wyverncraft.hub.social.Seat;
import dev.wyverncraft.hub.social.Social;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.function.Consumer;

/** Arm wrestling and the stools. The matches follow the clock of the world, not the ticks of the test hunters. */
@GameTestHolder(Wyverncraft.ID)
@PrefixGameTestTemplate(false)
public final class SocialGameTests {
    private static final BlockPos BARREL = new BlockPos(4, 2, 4), STOOL = BARREL;
    /** Once the countdown is over, with some leeway. */
    private static final int STARTED = Bout.COUNTDOWN_TICKS + 5;

    private static TestHunter north(GameTestHelper helper) {
        return new TestHunter(helper, BARREL.north(), "north");
    }

    private static TestHunter south(GameTestHelper helper) {
        return new TestHunter(helper, BARREL.south(), "south");
    }

    private static boolean said(TestHunter hunter, String message) {
        return hunter.actionBar().stream().anyMatch(line -> line.getContents() instanceof TranslatableContents text
                && text.getKey().equals("message.wyverncraft." + message));
    }

    private static void says(GameTestHelper helper, TestHunter hunter, String message) {
        helper.assertTrue(said(hunter, message), hunter.player.getScoreboardName() + " must be told " + message);
    }

    private static void held(GameTestHelper helper, TestHunter hunter, boolean held) {
        helper.assertValueEqual(ArmWrestling.isHeld(hunter.player), held, hunter.player.getScoreboardName() + " held");
    }

    private record Two(TestHunter north, TestHunter south) {
        void leave() {
            north.leave();
            south.leave();
        }
    }

    private static Two match(GameTestHelper helper) {
        helper.setBlock(BARREL, Social.BARREL.get());
        var two = new Two(north(helper), south(helper));
        helper.useBlock(BARREL, two.north.player);
        says(helper, two.north, "wrestling_waiting");
        held(helper, two.north, false);
        helper.useBlock(BARREL, two.south.player);
        held(helper, two.north, true);
        held(helper, two.south, true);
        return two;
    }

    /** What was last sent to this hunter about their own match: the rooms are close enough to hear of the others too. */
    private static BoutShown last(TestHunter hunter) {
        int id = hunter.player.getId();
        return hunter.payloads(BoutShown.class).stream().filter(bout -> bout.firstId() == id || bout.secondId() == id).reduce((before, after) -> after)
                .orElseThrow(() -> new GameTestAssertException("no news of the match"));
    }

    private static void pull(TestHunter hunter, int times) {
        for (int i = 0; i < times; i++) {
            ArmWrestling.pull(hunter.player);
        }
    }

    @GameTest(template = "room", timeoutTicks = 300)
    public static void theFastestWins(GameTestHelper helper) {
        var two = match(helper);
        double apart = two.north.player.position().distanceTo(two.south.player.position());
        helper.assertTrue(Math.abs(apart - 1.8) < 0.01, "face to face: " + apart);
        helper.assertTrue(Math.abs(two.north.player.getYRot()) < 1, "looks south");
        helper.assertTrue(last(two.south).firstId() == two.north.player.getId(), "the clients know");
        helper.onEachTick(() -> {
            if (helper.getTick() % 2 == 0) {
                pull(two.south, 1);
            }
            if (helper.getTick() % 4 == 0) {
                pull(two.north, 1);
            }
        });
        helper.succeedWhen(() -> {
            held(helper, two.south, false);
            // The channel is emptied by what reads it, so one look at each has to be enough.
            var last = last(two.south);
            helper.assertValueEqual(last.balance(), -Bout.FULL_TILT, "balance");
            helper.assertTrue(!last.held(), "let go");
            says(helper, two.north, "wrestling_won");
            held(helper, two.north, false);
            two.leave();
        });
    }

    @GameTest(template = "room", timeoutTicks = 200)
    public static void anAutoClickerIsNoFasterThanAFastHuman(GameTestHelper helper) {
        var two = match(helper);
        helper.onEachTick(() -> {
            pull(two.north, 100);
            if (helper.getTick() % 2 == 0) {
                pull(two.south, 1);
            }
        });
        helper.runAfterDelay(STARTED + 100, () -> {
            held(helper, two.north, true);
            var last = last(two.north);
            helper.assertTrue(last.phase() == Bout.Phase.PULLING && Math.abs(last.balance()) <= 2, "nearly even: " + last);
            two.leave();
            helper.succeed();
        });
    }

    @GameTest(template = "room", timeoutTicks = 600)
    public static void nobodyPullingIsADraw(GameTestHelper helper) {
        var two = match(helper);
        // Too early, so for nothing.
        pull(two.north, 50);
        helper.succeedWhen(() -> {
            held(helper, two.north, false);
            says(helper, two.north, "wrestling_draw");
            two.leave();
        });
    }

    /** Starts a match, lets the northern hunter do something in the middle of it, and expects the other one to win at once. */
    private static void forfeits(GameTestHelper helper, Consumer<TestHunter> how) {
        var two = match(helper);
        helper.runAfterDelay(STARTED, () -> {
            held(helper, two.north, true);
            two.south.packets();
            how.accept(two.north);
        });
        helper.runAfterDelay(STARTED + 3, () -> {
            held(helper, two.north, false);
            held(helper, two.south, false);
            says(helper, two.south, "wrestling_given_up");
            two.south.leave();
            if (!two.north.player.hasDisconnected() && helper.getLevel().getServer().getPlayerList().getPlayers().contains(two.north.player)) {
                two.north.leave();
            }
            helper.succeed();
        });
    }

    @GameTest(template = "room", timeoutTicks = 200)
    public static void sneakingGivesUp(GameTestHelper helper) {
        forfeits(helper, hunter -> hunter.player.setShiftKeyDown(true));
    }

    @GameTest(template = "room", timeoutTicks = 200)
    public static void movingAwayGivesUp(GameTestHelper helper) {
        forfeits(helper, hunter -> hunter.player.setPos(hunter.player.position().add(0, 0, -1)));
    }

    @GameTest(template = "room", timeoutTicks = 200)
    public static void beingHurtGivesUp(GameTestHelper helper) {
        forfeits(helper, hunter -> hunter.player.hurt(helper.getLevel().damageSources().generic(), 1));
    }

    @GameTest(template = "room", timeoutTicks = 200)
    public static void dyingGivesUp(GameTestHelper helper) {
        forfeits(helper, hunter -> hunter.player.kill());
    }

    @GameTest(template = "room", timeoutTicks = 200)
    public static void disconnectingGivesUp(GameTestHelper helper) {
        forfeits(helper, TestHunter::leave);
    }

    @GameTest(template = "room")
    public static void withoutItsBarrelAMatchHasNoWinner(GameTestHelper helper) {
        var two = match(helper);
        helper.setBlock(BARREL, Blocks.AIR);
        helper.runAfterDelay(2, () -> {
            held(helper, two.north, false);
            held(helper, two.south, false);
            helper.assertTrue(!said(two.north, "wrestling_given_up"), "nobody gave up");
            two.leave();
            helper.succeed();
        });
    }

    @GameTest(template = "room")
    public static void aThirdHunterIsRefused(GameTestHelper helper) {
        var two = match(helper);
        var third = new TestHunter(helper, BARREL.east(), "third");
        helper.useBlock(BARREL, third.player);
        says(helper, third, "wrestling_busy");
        held(helper, third, false);
        held(helper, two.north, true);
        // Messages of somebody who is not in the match.
        pull(third, 50);
        third.leave();
        two.leave();
        helper.succeed();
    }

    @GameTest(template = "room", timeoutTicks = 200)
    public static void messagesOutsideAMatchDoNothing(GameTestHelper helper) {
        var alone = north(helper);
        helper.setBlock(BARREL, Social.BARREL.get());
        pull(alone, 10);
        helper.useBlock(BARREL, alone.player);
        pull(alone, 10);
        held(helper, alone, false);
        // A second click gives the place back.
        helper.useBlock(BARREL, alone.player);
        says(helper, alone, "wrestling_left");
        alone.leave();

        var two = match(helper);
        var third = new TestHunter(helper, BARREL.east(), "third");
        helper.runAfterDelay(STARTED, () -> {
            pull(third, 50);
            helper.runAfterDelay(4, () -> {
                helper.assertValueEqual(last(two.north).balance(), 0, "balance");
                third.leave();
                two.leave();
                helper.succeed();
            });
        });
    }

    @GameTest(template = "room")
    public static void whoeverWalksAwayNoLongerWaits(GameTestHelper helper) {
        helper.setBlock(BARREL, Social.BARREL.get());
        var first = north(helper);
        helper.useBlock(BARREL, first.player);
        first.packets();
        first.player.setPos(first.player.position().add(0, 0, -2));
        helper.runAfterDelay(2, () -> {
            says(helper, first, "wrestling_left");
            var second = south(helper);
            helper.useBlock(BARREL, second.player);
            says(helper, second, "wrestling_waiting");
            second.leave();
            first.succeed();
        });
    }

    @GameTest(template = "room")
    public static void theHandsAreBusy(GameTestHelper helper) {
        helper.setBlock(BARREL, Social.BARREL.get());
        var north = north(helper);
        Combat.tryStart(north.player, CombatAction.DRAW);
        north.ticks(10);
        helper.useBlock(BARREL, north.player);
        var south = south(helper);
        helper.useBlock(BARREL, south.player);
        held(helper, north, true);
        north.ticks(2);
        helper.assertValueEqual(north.stance(), Stance.SHEATHED, "the weapon is put away");
        helper.assertTrue(!Combat.tryStart(south.player, CombatAction.DRAW), "and stays there");
        helper.assertTrue(!south.asks(CombatAction.PRIMARY), "no attack");
        float health = north.player.getHealth();
        south.player.attack(north.player);
        helper.assertTrue(north.player.getHealth() == health, "no blow with the fist either");
        north.leave();
        south.succeed();
    }

    /** Between two walls that leave only the barrel, the other side cannot be reached by clicking. */
    @GameTest(template = "room")
    public static void aBarrelIsNoWayThroughAWall(GameTestHelper helper) {
        for (int x = 0; x < 9; x++) {
            for (int y = 2; y < 5; y++) {
                if (x != BARREL.getX() || y > 3) {
                    helper.setBlock(new BlockPos(x, y, BARREL.getZ()), Blocks.STONE);
                }
            }
        }
        helper.setBlock(BARREL, Social.BARREL.get());
        var first = north(helper);
        var second = new TestHunter(helper, BARREL.north().west(), "second");
        helper.useBlock(BARREL, first.player);
        helper.useBlock(BARREL, second.player);
        says(helper, second, "wrestling_too_far");
        held(helper, first, false);
        first.leave();
        second.succeed();
    }

    // Against the computer

    @GameTest(template = "room", timeoutTicks = 400)
    public static void theComputerBeatsWhoeverDoesNothing(GameTestHelper helper) {
        helper.setBlock(BARREL, Social.BARREL.get());
        LivingEntity stand = helper.spawn(EntityType.ARMOR_STAND, BARREL.south());
        var hunter = new TestHunter(helper, BARREL.north().west());
        helper.assertTrue(ArmWrestling.challenge(hunter.player, stand), "begins");
        helper.assertTrue(!ArmWrestling.challenge(hunter.player, stand), "only once");
        held(helper, hunter, true);
        helper.succeedWhen(() -> {
            held(helper, hunter, false);
            helper.assertValueEqual(last(hunter).balance(), -Bout.FULL_TILT, "balance");
            helper.assertValueEqual(ArmWrestling.nextLevel(hunter.player), Rival.Level.EASY, "next");
            hunter.leave();
        });
    }

    @GameTest(template = "room", timeoutTicks = 600)
    public static void theComputerGetsHarderAfterAWin(GameTestHelper helper) {
        helper.setBlock(BARREL, Social.BARREL.get());
        LivingEntity stand = helper.spawn(EntityType.ARMOR_STAND, BARREL.south());
        var hunter = north(helper);
        helper.assertTrue(ArmWrestling.challenge(hunter.player, stand, helper.absolutePos(BARREL)), "begins");
        helper.onEachTick(() -> pull(hunter, 1));
        helper.succeedWhen(() -> {
            held(helper, hunter, false);
            helper.assertValueEqual(ArmWrestling.nextLevel(hunter.player), Rival.Level.MEDIUM, "next");
            hunter.leave();
        });
    }

    // Stools and benches

    private static List<Seat> seats(GameTestHelper helper) {
        return helper.getLevel().getEntitiesOfClass(Seat.class, new AABB(helper.absolutePos(STOOL)).inflate(1.5));
    }

    @GameTest(template = "room")
    public static void oneSitsAndGetsUpBesideTheStool(GameTestHelper helper) {
        helper.setBlock(STOOL, Social.STOOL.get());
        var hunter = north(helper);
        hunter.player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.APPLE));
        helper.useBlock(STOOL, hunter.player);
        helper.assertTrue(!hunter.player.isPassenger(), "not with something in the hand");
        hunter.player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        helper.useBlock(STOOL, hunter.player);
        helper.assertTrue(hunter.player.getVehicle() instanceof Seat, "sits");
        var other = south(helper);
        helper.useBlock(STOOL, other.player);
        says(helper, other, "seat_taken");
        helper.assertTrue(!other.player.isPassenger(), "one person each");
        hunter.player.stopRiding();
        Vec3 stool = helper.absoluteVec(STOOL.getBottomCenter());
        double away = hunter.player.position().distanceTo(stool);
        helper.assertTrue(away > 0.7 && away < 1.6, "beside the stool: " + away);
        helper.assertTrue(hunter.player.getZ() < stool.z, "on the side they came from");
        helper.assertTrue(helper.getLevel().noCollision(hunter.player), "inside nothing");
        // At once, although the game makes one wait before riding again.
        helper.useBlock(STOOL, other.player);
        helper.assertTrue(other.player.isPassenger(), "free again");
        other.player.stopRiding();
        other.leave();
        helper.runAfterDelay(10, () -> {
            helper.assertTrue(seats(helper).isEmpty(), "nothing is left behind");
            hunter.succeed();
        });
    }

    @GameTest(template = "room")
    public static void breakingTheStoolMakesOneStand(GameTestHelper helper) {
        helper.setBlock(STOOL, Social.STOOL.get());
        var hunter = north(helper);
        helper.useBlock(STOOL, hunter.player);
        helper.setBlock(STOOL, Blocks.STONE);
        helper.runAfterDelay(10, () -> {
            helper.assertTrue(!hunter.player.isPassenger() && seats(helper).isEmpty(), "up");
            helper.assertTrue(helper.getLevel().noCollision(hunter.player), "not inside the stone");
            hunter.succeed();
        });
    }

    @GameTest(template = "room")
    public static void leavingTheGameLeavesTheStool(GameTestHelper helper) {
        helper.setBlock(STOOL, Social.STOOL.get());
        var hunter = north(helper);
        helper.useBlock(STOOL, hunter.player);
        hunter.leave();
        helper.assertTrue(!hunter.player.isPassenger(), "up before the player is saved");
        double away = hunter.player.position().distanceTo(helper.absoluteVec(STOOL.getBottomCenter()));
        helper.assertTrue(away > 0.7, "beside it: " + away);
        helper.runAfterDelay(10, () -> {
            helper.assertTrue(seats(helper).isEmpty(), "nothing is left behind");
            helper.succeed();
        });
    }

    /** A stool under a gap in a wall: one gets up on the side they came from, and cannot sit from behind the wall. */
    @GameTest(template = "room")
    public static void aStoolIsNoWayThroughAWall(GameTestHelper helper) {
        for (int x = 0; x < 9; x++) {
            for (int y = 2; y < 5; y++) {
                if (x != STOOL.getX()) {
                    helper.setBlock(new BlockPos(x, y, STOOL.getZ()), Blocks.STONE);
                }
            }
        }
        helper.setBlock(STOOL, Social.STOOL.get());
        var hunter = north(helper);
        helper.useBlock(STOOL, hunter.player);
        helper.assertTrue(hunter.player.isPassenger(), "sits");
        hunter.player.stopRiding();
        helper.assertTrue(hunter.player.getZ() < helper.absolutePos(STOOL).getZ(), "same side");

        helper.setBlock(STOOL.north(), Blocks.GLASS);
        helper.setBlock(STOOL.north().above(), Blocks.GLASS);
        var behind = new TestHunter(helper, STOOL.north(2), "behind");
        helper.useBlock(STOOL, behind.player);
        says(helper, behind, "seat_too_far");
        behind.leave();
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void benchesOfARowAreJoined(GameTestHelper helper) {
        var bench = Social.BENCH.get().defaultBlockState();
        for (int x = 3; x < 6; x++) {
            helper.setBlock(new BlockPos(x, 2, 4), bench);
        }
        helper.setBlock(new BlockPos(6, 2, 4), bench.setValue(BenchBlock.AXIS, Direction.Axis.Z));
        helper.assertBlockProperty(new BlockPos(3, 2, 4), BenchBlock.JOINED_LOW, false);
        helper.assertBlockProperty(new BlockPos(3, 2, 4), BenchBlock.JOINED_HIGH, true);
        helper.assertBlockProperty(new BlockPos(4, 2, 4), BenchBlock.JOINED_LOW, true);
        helper.assertBlockProperty(new BlockPos(5, 2, 4), BenchBlock.JOINED_HIGH, false);
        var one = north(helper);
        var two = new TestHunter(helper, new BlockPos(5, 2, 3), "two");
        helper.useBlock(new BlockPos(4, 2, 4), one.player);
        helper.useBlock(new BlockPos(5, 2, 4), two.player);
        helper.assertTrue(one.player.isPassenger() && two.player.isPassenger(), "one seat per block");
        one.player.stopRiding();
        two.player.stopRiding();
        two.leave();
        one.succeed();
    }

    @GameTest(template = "room")
    public static void theFurnitureCanBeMade(GameTestHelper helper) {
        for (String name : List.of("arm_wrestling_barrel", "stool", "bench")) {
            helper.assertTrue(helper.getLevel().getRecipeManager().byKey(Wyverncraft.id(name)).isPresent(), name);
        }
        helper.succeed();
    }
}
