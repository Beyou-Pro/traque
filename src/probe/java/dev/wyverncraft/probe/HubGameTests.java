package dev.wyverncraft.probe;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.forge.Forge;
import dev.wyverncraft.hub.Hub;
import dev.wyverncraft.hub.HubPeace;
import dev.wyverncraft.hub.folk.Folk;
import dev.wyverncraft.hub.folk.Townsfolk;
import dev.wyverncraft.hub.rules.Grounds;
import dev.wyverncraft.hunt.Board;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.registries.DeferredHolder;

import java.util.stream.Collectors;

/** Builds the hub once, far from the rooms of the other tests: its peace would reach them. */
@GameTestHolder(Wyverncraft.ID)
@PrefixGameTestTemplate(false)
public final class HubGameTests {
    private static final int FAR = 20000, LOADED = 5;

    @GameTest(template = "room", timeoutTicks = 400)
    public static void theHubIsBuiltAndPeaceful(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        hold(level, true);
        // The townsfolk of an earlier run come a little after their chunks.
        helper.runAfterDelay(40, () -> {
            // Of an addon that was there before, and whose mod may be gone.
            Townsfolk guest = Folk.TOWNSFOLK.get().create(level);
            guest.setRole(ResourceLocation.fromNamespaceAndPath("gone", "guest"));
            guest.moveTo(FAR, level.getHeight(Heightmap.Types.WORLD_SURFACE, FAR, FAR) + 20, FAR);
            level.addFreshEntity(guest);
            BlockPos arrival = build(level);
            helper.assertFalse(guest.isRemoved(), "somebody from another mod must stay when the hub is built again");
            guest.discard();
            helper.runAfterDelay(20, () -> check(helper, level, arrival));
        });
    }

    private static void check(GameTestHelper helper, ServerLevel level, BlockPos arrival) {
        try {
            isWhole(helper, level, arrival);
            staysPeaceful(helper, level, arrival);
            nobodyFights(helper, level, arrival);
        } finally {
            hold(level, false);
        }
        helper.succeed();
    }

    /** @return where people arrive */
    private static BlockPos build(ServerLevel level) {
        var spawn = level.getSharedSpawnPos();
        int radius = level.getGameRules().getInt(GameRules.RULE_SPAWN_RADIUS);
        Hub.build(level, new BlockPos(FAR, level.getHeight(Heightmap.Types.WORLD_SURFACE, FAR, FAR) - 1, FAR));
        BlockPos arrival = level.getSharedSpawnPos();
        // The other tests go on in the same world.
        level.setDefaultSpawnPos(spawn, 0);
        level.getGameRules().getRule(GameRules.RULE_SPAWN_RADIUS).set(radius, level.getServer());
        return arrival;
    }

    private static void isWhole(GameTestHelper helper, ServerLevel level, BlockPos arrival) {
        BlockPos middle = Hub.middle(level);
        helper.assertTrue(level.getBlockState(arrival.below()).isFaceSturdy(level, arrival.below(), Direction.UP)
                && level.isEmptyBlock(arrival) && level.isEmptyBlock(arrival.above()), "people must be able to stand where they arrive");
        var box = new AABB(middle).inflate(Grounds.SIZE);
        helper.assertValueEqual(level.getEntitiesOfClass(Townsfolk.class, box).stream().map(Townsfolk::role).collect(Collectors.toSet()),
                FolkGameTests.OURS.stream().map(DeferredHolder::getId).collect(Collectors.toSet()), "roles");
        helper.assertValueEqual(level.getEntitiesOfClass(Townsfolk.class, box).size(), FolkGameTests.OURS.size(), "townsfolk");
        for (Block block : new Block[] {Forge.BLOCK.get(), Board.BLOCK.get()}) {
            helper.assertTrue(BlockPos.betweenClosedStream(box).anyMatch(at -> level.getBlockState(at).is(block)), "missing: " + block);
        }
    }

    private static void staysPeaceful(GameTestHelper helper, ServerLevel level, BlockPos arrival) {
        helper.assertFalse(comes(level, arrival, MobSpawnType.NATURAL), "nothing may appear at the hub");
        helper.assertFalse(comes(level, arrival.offset(60, 0, 0), MobSpawnType.SPAWNER), "nor from a spawner, further away");
        helper.assertTrue(comes(level, arrival.offset(-Grounds.PEACE - 20, 0, 0), MobSpawnType.NATURAL), "outside, everything goes on");
        helper.assertTrue(comes(level, arrival, MobSpawnType.SPAWN_EGG), "an egg is wanted");
        // One that walked in, one that has a name.
        Mob stray = EntityType.ZOMBIE.create(level), named = EntityType.ZOMBIE.create(level);
        for (Mob mob : new Mob[] {stray, named}) {
            mob.moveTo(arrival.getX(), arrival.getY(), arrival.getZ());
            level.addFreshEntity(mob);
        }
        named.setCustomName(Component.literal("Bob"));
        var pig = EntityType.PIG.create(level);
        pig.moveTo(arrival.getX(), arrival.getY(), arrival.getZ());
        level.addFreshEntity(pig);
        HubPeace.sendAway(level);
        helper.assertTrue(stray.isRemoved(), "a monster that walked in must go");
        helper.assertFalse(named.isRemoved() || pig.isRemoved(), "a named one and an animal must stay");
        named.discard();
        pig.discard();
    }

    private static boolean comes(ServerLevel level, BlockPos at, MobSpawnType reason) {
        Mob mob = EntityType.ZOMBIE.create(level);
        mob.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
        EventHooks.finalizeMobSpawn(mob, level, level.getCurrentDifficultyAt(at), reason, null);
        boolean added = level.addFreshEntity(mob);
        if (added && reason == MobSpawnType.SPAWN_EGG) {
            HubPeace.sendAway(level);
            added = !mob.isRemoved();
        }
        mob.discard();
        return added;
    }

    private static void nobodyFights(GameTestHelper helper, ServerLevel level, BlockPos arrival) {
        // The test server starts without it.
        boolean pvp = level.getServer().isPvpAllowed();
        level.getServer().setPvpAllowed(true);
        TestHunter first = TestHunter.drawn(helper, new BlockPos(2, 2, 2)), second = TestHunter.drawn(helper, new BlockPos(5, 2, 5));
        try {
            fight(helper, level, arrival, first.player, second.player);
        } finally {
            level.getServer().setPvpAllowed(pvp);
            first.leave();
            second.leave();
        }
    }

    private static void fight(GameTestHelper helper, ServerLevel level, BlockPos arrival, ServerPlayer one, ServerPlayer other) {
        helper.assertTrue(hurts(one, other), "elsewhere, players may fight");
        other.teleportTo(level, arrival.getX(), arrival.getY(), arrival.getZ(), 0, 0);
        helper.assertFalse(hurts(one, other), "nobody hurts somebody who is at the hub");
        helper.assertFalse(hurts(other, one), "nor from the hub");
        var wolf = EntityType.WOLF.create(level);
        wolf.tame(one);
        other.invulnerableTime = 0;
        helper.assertFalse(other.hurt(level.damageSources().mobAttack(wolf), 4), "nor with a pet");
        other.addEffect(new MobEffectInstance(MobEffects.POISON, 100), one);
        helper.assertFalse(other.hasEffect(MobEffects.POISON), "nor with poison");
        other.invulnerableTime = 0;
        helper.assertTrue(other.hurt(level.damageSources().fall(), 4), "a fall still hurts");
    }

    private static boolean hurts(ServerPlayer attacker, ServerPlayer victim) {
        victim.invulnerableTime = 0;
        return victim.hurt(attacker.damageSources().playerAttack(attacker), 4);
    }

    private static void hold(ServerLevel level, boolean held) {
        for (int i = -LOADED; i <= LOADED; i++) {
            for (int j = -LOADED; j <= LOADED; j++) {
                level.setChunkForced((FAR >> 4) + i, (FAR >> 4) + j, held);
            }
        }
    }
}
