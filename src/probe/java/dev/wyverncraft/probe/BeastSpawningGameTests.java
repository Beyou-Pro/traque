package dev.wyverncraft.probe;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.beast.BeastSpawning;
import dev.wyverncraft.beast.Beasts;
import dev.wyverncraft.beast.Corvalith;
import dev.wyverncraft.beast.rules.Appearing;
import dev.wyverncraft.beast.rules.Appearing.Moment;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.function.Consumer;

/** Where a Corvalith appears by itself, and when it leaves. Far from the rooms of the other tests, on the bare ground of their world. */
@GameTestHolder(Wyverncraft.ID)
@PrefixGameTestTemplate(false)
public final class BeastSpawningGameTests {
    private static final int LOADED = 2;

    /** Loads the land around this place, plays the test there, and lets it go. */
    private static void at(GameTestHelper helper, int x, int z, Consumer<BlockPos> test) {
        ServerLevel level = helper.getLevel();
        hold(level, x, z, true);
        helper.runAfterDelay(20, () -> {
            var ground = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, new BlockPos(x, 0, z));
            try {
                test.accept(ground);
            } finally {
                level.getEntitiesOfClass(Corvalith.class, new AABB(ground).inflate(100)).forEach(Corvalith::discard);
                hold(level, x, z, false);
            }
            helper.succeed();
        });
    }

    private static void hold(ServerLevel level, int x, int z, boolean held) {
        for (int i = -LOADED; i <= LOADED; i++) {
            for (int j = -LOADED; j <= LOADED; j++) {
                level.setChunkForced((x >> 4) + i, (z >> 4) + j, held);
            }
        }
    }

    private static Corvalith beast(GameTestHelper helper, BlockPos where, MobSpawnType reason) {
        ServerLevel level = helper.getLevel();
        var beast = Beasts.CORVALITH.get().create(level);
        beast.moveTo(where.getX() + 0.5, where.getY(), where.getZ() + 0.5, 0, 0);
        beast.finalizeSpawn(level, level.getCurrentDifficultyAt(where), reason, null);
        level.addFreshEntity(beast);
        return beast;
    }

    @GameTest(template = "room", timeoutTicks = 200)
    public static void thePlaceHasToBeGood(GameTestHelper helper) {
        at(helper, 6000, 6000, ground -> {
            ServerLevel level = helper.getLevel();
            helper.assertTrue(BeastSpawning.isGoodPlace(level, ground), "flat, empty and far from everything: " + ground);
            helper.assertFalse(BeastSpawning.isGoodPlace(level, ground.above()), "in the air");
            helper.assertFalse(BeastSpawning.isGoodPlace(level, ground.below()), "in the ground");
            helper.assertFalse(BeastSpawning.isFarFromHomes(level, level.getSharedSpawnPos().offset(100, 0, 60)), "too close to the beginning");
            helper.assertTrue(BeastSpawning.isFarFromHomes(level, level.getSharedSpawnPos().offset(100, 0, 100)), "far enough from it");

            // A wall, a tree and a pond.
            for (var block : List.of(Blocks.STONE, Blocks.OAK_LEAVES, Blocks.WATER)) {
                BlockPos corner = ground.offset(3, block == Blocks.WATER ? -1 : 2, -3);
                var before = level.getBlockState(corner);
                level.setBlockAndUpdate(corner, block.defaultBlockState());
                helper.assertFalse(BeastSpawning.isGoodPlace(level, ground), "no room with " + block);
                level.setBlockAndUpdate(corner, before);
                helper.assertTrue(BeastSpawning.isGoodPlace(level, ground), "room again");
            }

            var hunter = new TestHunter(helper, new BlockPos(4, 2, 2));
            hunter.player.teleportTo(level, ground.getX() + 40, ground.getY(), ground.getZ(), 0, 0);
            helper.assertFalse(BeastSpawning.isGoodPlace(level, ground), "a player is too close");
            hunter.player.teleportTo(level, ground.getX() + 50, ground.getY(), ground.getZ(), 0, 0);
            helper.assertTrue(BeastSpawning.isGoodPlace(level, ground), "far enough from the player");
            hunter.player.setRespawnPosition(level.dimension(), ground.offset(60, 0, 60), 0, true, false);
            helper.assertFalse(BeastSpawning.isGoodPlace(level, ground), "a bed is close");
            hunter.leave();
        });
    }

    @GameTest(template = "room", timeoutTicks = 200)
    public static void theMomentDecidesAndEachRegionHoldsOne(GameTestHelper helper) {
        // The world of the tests is kept: a region that lost its beast in the last run is still empty.
        int far = 7000 + Appearing.REGION * helper.getLevel().random.nextInt(2000);
        at(helper, far, far, ground -> {
            ServerLevel level = helper.getLevel();
            var habitat = BeastSpawning.habitat(Beasts.CORVALITH.get());
            helper.assertTrue(level.getBiome(ground).is(habitat.biomes()), "one of its biomes");
            helper.assertTrue(habitat.at(Moment.CLEAR_DAY) > habitat.at(Moment.CLEAR_NIGHT) && habitat.at(Moment.CLEAR_NIGHT) > habitat.at(Moment.THUNDER),
                    "a beast of the day");
            float chance = habitat.at(BeastSpawning.moment(level, ground)) / 100;
            helper.assertTrue(BeastSpawning.tryAt(level, ground, chance + 0.001) == null, "bad luck");
            var beast = (Corvalith) BeastSpawning.tryAt(level, ground, chance - 0.001);
            helper.assertTrue(beast != null && beast.isNatural() && beast.getMaxHealth() == 500, "one appears");
            // Alone in its region, and its neighbours are not too close.
            helper.assertTrue(BeastSpawning.tryAt(level, ground.offset(30, 0, 0), 0) == null, "the region is taken");
            helper.assertFalse(BeastSpawning.isGoodPlace(level, ground.offset(-20, 0, 10)), "so the place is not good");
            beast.discard();
            helper.assertTrue(BeastSpawning.tryAt(level, ground, 0) == null, "it stays empty for a while");
        });
    }

    @GameTest(template = "room", timeoutTicks = 200)
    public static void aForgottenOneLeaves(GameTestHelper helper) {
        at(helper, 8000, 8000, ground -> {
            ServerLevel level = helper.getLevel();
            Corvalith natural = beast(helper, ground, MobSpawnType.NATURAL), egg = beast(helper, ground.offset(8, 0, 0), MobSpawnType.SPAWN_EGG),
                    wounded = beast(helper, ground.offset(0, 0, 8), MobSpawnType.NATURAL);
            for (Corvalith beast : List.of(natural, egg, wounded)) {
                beast.checkDespawn();
                helper.assertFalse(beast.isRemoved(), "not at once");
            }
            natural = later(helper, natural);
            egg = later(helper, egg);
            wounded.setHealth(400);
            wounded = later(helper, wounded);
            natural.checkDespawn();
            egg.checkDespawn();
            wounded.checkDespawn();
            helper.assertTrue(natural.isRemoved(), "nobody came");
            helper.assertFalse(egg.isRemoved(), "somebody wanted this one");
            helper.assertFalse(wounded.isRemoved(), "its hunters may come back");
        });
    }

    /** The same one, as if it had been saved long ago. */
    private static Corvalith later(GameTestHelper helper, Corvalith beast) {
        var saved = beast.saveWithoutId(new CompoundTag());
        saved.putString("id", "wyverncraft:corvalith");
        if (saved.contains("Seen")) {
            saved.putLong("Seen", saved.getLong("Seen") - Appearing.FORGOTTEN_TICKS);
        }
        beast.discard();
        Corvalith same = (Corvalith) EntityType.loadEntityRecursive(saved, helper.getLevel(), entity -> entity);
        helper.getLevel().addFreshEntity(same);
        return same;
    }

    @GameTest(template = "room", timeoutTicks = 200)
    public static void itCallsWhenItAppears(GameTestHelper helper) {
        at(helper, 9000, 9000, ground -> {
            var level = helper.getLevel();
            var beast = beast(helper, ground, MobSpawnType.NATURAL);
            var hunter = new TestHunter(helper, new BlockPos(4, 2, 2));
            hunter.player.teleportTo(level, ground.getX() + 100, ground.getY(), ground.getZ(), 0, 0);
            hunter.packets();
            // The level counts the age.
            beast.tickCount++;
            beast.tick();
            helper.assertValueEqual(hunter.sounds(SoundEvents.PARROT_AMBIENT), 1, "calls heard");
            // The level counts the age.
            beast.tickCount++;
            beast.tick();
            helper.assertValueEqual(hunter.sounds(SoundEvents.PARROT_AMBIENT), 0, "then it is quiet");
            hunter.leave();
        });
    }
}
