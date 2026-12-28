package dev.wyverncraft.probe;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.beast.Beasts;
import dev.wyverncraft.beast.Fulgurite;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The glass that a Galevolt leaves on the sand: where it can be, and how it goes away. */
@GameTestHolder(Wyverncraft.ID)
@PrefixGameTestTemplate(false)
public final class FulguriteGameTests {
    private static final BlockPos GROUND = new BlockPos(4, 2, 4);

    /** Leaves one on this block, and says if it is there. */
    private static boolean leaves(GameTestHelper helper, Block ground) {
        helper.setBlock(GROUND, ground);
        helper.setBlock(GROUND.above(), Blocks.AIR);
        Fulgurite.leave(helper.getLevel(), helper.absolutePos(GROUND), helper.getLevel().random);
        return isThere(helper);
    }

    private static boolean isThere(GameTestHelper helper) {
        return helper.getBlockState(GROUND.above()).is(Beasts.FULGURITE);
    }

    @GameTest(template = "room")
    public static void onlyStaysOnSand(GameTestHelper helper) {
        helper.assertTrue(leaves(helper, Blocks.SAND) && leaves(helper, Blocks.RED_SAND), "must be left on sand");
        helper.assertFalse(leaves(helper, Blocks.STONE), "nothing melts on stone");
        leaves(helper, Blocks.SAND);
        helper.setBlock(GROUND, Blocks.AIR);
        helper.assertFalse(isThere(helper), "goes with its ground");
        helper.setBlock(GROUND, Blocks.SAND);
        helper.setBlock(GROUND.above(), Blocks.CHEST);
        Fulgurite.leave(helper.getLevel(), helper.absolutePos(GROUND), helper.getLevel().random);
        helper.assertBlockPresent(Blocks.CHEST, GROUND.above());
        helper.succeed();
    }

    @GameTest(template = "room")
    public static void nothingWithoutGriefing(GameTestHelper helper) {
        var griefing = helper.getLevel().getGameRules().getRule(GameRules.RULE_MOBGRIEFING);
        griefing.set(false, helper.getLevel().getServer());
        try {
            helper.assertFalse(leaves(helper, Blocks.SAND), "the rule forbids it");
        } finally {
            griefing.set(true, helper.getLevel().getServer());
        }
        helper.succeed();
    }

    @GameTest(template = "room")
    public static void crumblesByItself(GameTestHelper helper) {
        leaves(helper, Blocks.SAND);
        ServerLevel level = helper.getLevel();
        var pos = helper.absolutePos(GROUND.above());
        helper.assertTrue(level.getBlockTicks().hasScheduledTick(pos, Beasts.FULGURITE.get()), "its end must be planned");
        level.getBlockState(pos).tick(level, pos, level.random);
        helper.assertFalse(isThere(helper), "must be gone");
        helper.assertTrue(level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(2)).isEmpty(), "leaves nothing");
        helper.succeed();
    }

    @GameTest(template = "room")
    public static void aHunterShattersIt(GameTestHelper helper) {
        var hunter = TestHunter.drawn(helper, new BlockPos(2, 2, 2));
        var level = helper.getLevel();
        var pos = helper.absolutePos(GROUND.above());
        leaves(helper, Blocks.SAND);
        var golem = hunter.golem(6, 6);
        level.getBlockState(pos).entityInside(level, pos, golem);
        helper.assertTrue(isThere(helper), "only hunters shatter it");
        level.getBlockState(pos).entityInside(level, pos, hunter.player);
        helper.assertFalse(isThere(helper), "by running through it, weapon in hand");
        leaves(helper, Blocks.SAND);
        hunter.player.gameMode.destroyBlock(pos);
        helper.assertFalse(isThere(helper), "by hand");
        hunter.succeed();
    }
}
