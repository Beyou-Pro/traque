package dev.wyverncraft.probe;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.beast.Beasts;
import dev.wyverncraft.beast.BeastPart;
import dev.wyverncraft.beast.BloodClaw;
import dev.wyverncraft.beast.BloodClawBody;
import dev.wyverncraft.beast.CreaturePart;
import dev.wyverncraft.beast.SeveredPart;
import dev.wyverncraft.beast.rules.BloodClawMove;
import dev.wyverncraft.beast.rules.BloodClawTemper.Mood;
import dev.wyverncraft.combat.rules.Stance;
import dev.wyverncraft.harm.Bleeding;
import dev.wyverncraft.harm.rules.Wounds;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.EnumSet;
import java.util.Set;
import java.util.function.Consumer;

/** The BloodClaw. It needs room, so all of it happens on the bare ground of the world. Each test plays the ticks itself: beast, then player. */
@GameTestHolder(Wyverncraft.ID)
@PrefixGameTestTemplate(false)
public final class BloodClawGameTests {
    private static final class Hunt {
        final GameTestHelper helper;
        final BlockPos ground;
        final TestHunter hunter;
        final BloodClaw beast;

        /** The beast looks at the hunter, this far from it. */
        Hunt(GameTestHelper helper, BlockPos ground, double distance) {
            this.helper = helper;
            this.ground = ground;
            hunter = TestHunter.drawn(helper, new BlockPos(4, 2, 1));
            hunter.player.teleportTo(helper.getLevel(), ground.getX() + 0.5, ground.getY(), ground.getZ() + 0.5, 0, 0);
            hunter.ticks(2);
            beast = Beasts.BLOODCLAW.get().create(helper.getLevel());
            beast.moveTo(ground.getX() + 0.5, ground.getY(), ground.getZ() + 0.5 + distance, 180, 0);
            beast.setYBodyRot(180);
            beast.setYHeadRot(180);
            helper.getLevel().addFreshEntity(beast);
        }

        void ticks(int count) {
            for (int i = 0; i < count; i++) {
                // The world does this for what it ticks.
                beast.tickCount++;
                hunter.player.tickCount++;
                beast.tick();
                hunter.fight(1);
            }
        }

        float loss() {
            return hunter.player.getMaxHealth() - hunter.player.getHealth();
        }

        void wound(BeastPart part, float damage) {
            beast.invulnerableTime = 0;
            for (var each : beast.getParts()) {
                if (each instanceof CreaturePart<?> ours && ours.getBoundingBox().getCenter().equals(beast.position(part))) {
                    beast.hurt(ours, beast.damageSources().playerAttack(hunter.player), damage);
                    return;
                }
            }
            throw new IllegalStateException("no such part");
        }

        void end() {
            beast.discard();
            hunter.leave();
        }
    }

    private static void at(GameTestHelper helper, int z, Consumer<BlockPos> test) {
        BeastSpawningGameTests.at(helper, 20000, z, test);
    }

    /** Health lost to the whole of one attack, by somebody who does not move. */
    private static float taken(GameTestHelper helper, BlockPos ground, BloodClawMove move, double distance, Consumer<Hunt> before) {
        var hunt = new Hunt(helper, ground, distance);
        before.accept(hunt);
        hunt.beast.setTarget(hunt.hunter.player);
        hunt.beast.begin(move);
        for (int i = 0; i < move.recoversFrom() + 2; i++) hunt.ticks(1);
        float loss = hunt.loss();
        hunt.end();
        return loss;
    }

    @GameTest(template = "room", timeoutTicks = 200)
    public static void eachAttackHurts(GameTestHelper helper) {
        at(helper, 0, ground -> {
            helper.assertValueEqual(taken(helper, ground, BloodClawMove.SLASH, 3.5, hunt -> {}), 28f, "slashes");
            helper.assertValueEqual(taken(helper, ground, BloodClawMove.BITE, 7, hunt -> {}), 45f, "bite");
            helper.assertValueEqual(taken(helper, ground, BloodClawMove.FEINT, 3.5, hunt -> {}), 30f, "feint");
            helper.assertValueEqual(taken(helper, ground, BloodClawMove.POUNCE, 9, hunt -> {}), 30f, "pounce");
            helper.assertValueEqual(taken(helper, ground, BloodClawMove.SWEEP, 5, hunt -> {}), 45f, "sweep");
            helper.assertValueEqual(taken(helper, ground, BloodClawMove.SLAM, 3, hunt -> {}), 60f, "slam");
            helper.assertValueEqual(taken(helper, ground, BloodClawMove.SLAM, 6, hunt -> {}), 25f, "its wave");
            helper.assertValueEqual(taken(helper, ground, BloodClawMove.ROAR, 3, hunt -> {}), 0f, "roar");
        });
    }

    @GameTest(template = "room", timeoutTicks = 200)
    public static void whatIsBrokenHurtsLess(GameTestHelper helper) {
        at(helper, 400, ground -> {
            helper.assertValueEqual(taken(helper, ground, BloodClawMove.BITE, 7, hunt -> hunt.wound(BloodClawBody.HEAD, 111)), 36f, "bite");
            helper.assertValueEqual(taken(helper, ground, BloodClawMove.SLAM, 3, hunt -> hunt.wound(BloodClawBody.LEFT_FORELEG, 81)), 36f, "slam");
            helper.assertValueEqual(taken(helper, ground, BloodClawMove.SWEEP, 5, hunt -> hunt.wound(BloodClawBody.TAIL, 111)), 0f, "sweep");
        });
    }

    @GameTest(template = "room", timeoutTicks = 200)
    public static void aBrokenPawMakesItFallAndIsRemembered(GameTestHelper helper) {
        at(helper, 800, ground -> {
            var hunt = new Hunt(helper, ground, 6);
            hunt.wound(BloodClawBody.RIGHT_FORELEG, 70);
            helper.assertValueEqual(hunt.beast.brokenForelegs(), 0, "not yet");
            hunt.wound(BloodClawBody.RIGHT_FORELEG, 15);
            helper.assertValueEqual(hunt.beast.move(), BloodClawMove.TOPPLE, "move");
            helper.assertTrue(hunt.hunter.player.getInventory().countItem(Beasts.CLAW.get()) > 0, "its claws are for the hunter");
            var saved = new CompoundTag();
            hunt.beast.addAdditionalSaveData(saved);
            var loaded = Beasts.BLOODCLAW.get().create(helper.getLevel());
            loaded.readAdditionalSaveData(saved);
            helper.assertTrue(loaded.isBroken(BloodClawBody.RIGHT_FORELEG), "still broken once loaded");
            hunt.end();
        });
    }

    @GameTest(template = "room", timeoutTicks = 200)
    public static void itsTailFallsAndCanBeCarved(GameTestHelper helper) {
        at(helper, 3600, ground -> {
            var hunt = new Hunt(helper, ground, 6);
            hunt.wound(BloodClawBody.TAIL, 111);
            helper.assertValueEqual(hunt.beast.move(), BloodClawMove.STAGGER, "move");
            var fallen = helper.getLevel().getEntitiesOfClass(SeveredPart.class, hunt.beast.getBoundingBox().inflate(8));
            helper.assertValueEqual(fallen.size(), 1, "tails on the ground");
            helper.assertValueEqual(fallen.getFirst().getType(), Beasts.BLOODCLAW_TAIL.get(), "what fell");
            helper.assertTrue(fallen.getFirst().isCarvable(), "to carve");
            helper.assertValueEqual(hunt.hunter.player.getInventory().countItem(Beasts.TAIL_SPUR.get()), 0, "nothing before that");
            fallen.forEach(SeveredPart::discard);
            hunt.end();
        });
    }

    @GameTest(template = "room", timeoutTicks = 200)
    public static void itsClawsMakeBleedUntilOneRests(GameTestHelper helper) {
        at(helper, 1200, ground -> {
            var hunt = new Hunt(helper, ground, 30);
            var player = hunt.hunter.player;
            Bleeding.claw(player, false, 0);
            Bleeding.claw(player, false, 0);
            helper.assertFalse(Bleeding.isBleeding(player), "not yet");
            Bleeding.claw(player, false, 0);
            helper.assertTrue(Bleeding.isBleeding(player), "three claws");
            hunt.beast.setNoAi(true);
            hunt.ticks(100);
            helper.assertTrue(hunt.loss() >= 4 * Wounds.LOSS && hunt.loss() <= 6 * Wounds.LOSS, "loss " + hunt.loss());
            player.setShiftKeyDown(true);
            hunt.ticks(Wounds.CLOSES + 2);
            helper.assertFalse(Bleeding.isBleeding(player), "closed");

            for (int i = 0; i < 3; i++) Bleeding.claw(player, false, 0);
            player.setShiftKeyDown(false);
            player.setHealth(1);
            hunt.ticks(25);
            helper.assertTrue(player.isDeadOrDying(), "it kills");
            hunt.end();
        });
    }

    @GameTest(template = "room", timeoutTicks = 200)
    public static void itRagesThenFeasts(GameTestHelper helper) {
        at(helper, 1600, ground -> {
            var hunt = new Hunt(helper, ground, 6);
            hunt.hunter.player.setInvulnerable(true);
            hunt.beast.setTarget(hunt.hunter.player);
            hunt.beast.setHealth(hunt.beast.getMaxHealth() * 0.35f);
            hunt.ticks(1);
            helper.assertValueEqual(hunt.beast.mood(), Mood.FURY, "mood");
            Set<BloodClawMove> seen = play(hunt, 902);
            helper.assertValueEqual(hunt.beast.mood(), Mood.TIRED, "mood");
            helper.assertTrue(seen.contains(BloodClawMove.ROAR), "in its fury: " + seen);
            boolean flurry = seen.contains(BloodClawMove.FLURRY);
            var meat = new ItemEntity(helper.getLevel(), ground.getX() + 8, ground.getY() + 0.5, ground.getZ() + 8, Items.PORKCHOP.getDefaultInstance());
            helper.getLevel().addFreshEntity(meat);
            seen = play(hunt, 700);
            helper.assertTrue(seen.contains(BloodClawMove.FEAST), "must have eaten: " + seen);
            helper.assertTrue(meat.isRemoved(), "the meat is gone");
            helper.assertValueEqual(hunt.beast.mood(), Mood.FURY, "again");
            // It draws its attacks: a whole fury can pass without this one, hardly two.
            helper.assertTrue(flurry || seen.contains(BloodClawMove.FLURRY) || play(hunt, 800).contains(BloodClawMove.FLURRY), "never a flurry");
            hunt.end();
        });
    }

    private static Set<BloodClawMove> play(Hunt hunt, int ticks) {
        var seen = EnumSet.noneOf(BloodClawMove.class);
        for (int i = 0; i < ticks; i++) {
            hunt.ticks(1);
            if (hunt.beast.move() != null) seen.add(hunt.beast.move());
        }
        return seen;
    }

    /** A wall on one side: it uses it, and everything else that it knows in its ordinary state. */
    @GameTest(template = "room", timeoutTicks = 200)
    public static void itHuntsByItselfWithAllItKnows(GameTestHelper helper) {
        at(helper, 2000, ground -> {
            wall(helper.getLevel(), ground, Blocks.STONE.defaultBlockState());
            var hunt = new Hunt(helper, ground, 10);
            var seen = EnumSet.noneOf(BloodClawMove.class);
            var expected = EnumSet.of(BloodClawMove.ROAR, BloodClawMove.SLASH, BloodClawMove.BITE, BloodClawMove.FEINT, BloodClawMove.POUNCE,
                    BloodClawMove.RICOCHET, BloodClawMove.SWEEP, BloodClawMove.SLAM);
            int hurt = 0, high = 0, longest = 0;
            // It draws its attacks at random: a rare one may take longer to come.
            for (int i = 0; i < 4000 || i < 16000 && !(seen.containsAll(expected) && longest > 30); i++) {
                hunt.ticks(1);
                var move = hunt.beast.move();
                if (move != null) seen.add(move);
                if (move == BloodClawMove.RICOCHET && hunt.beast.getY() > ground.getY() + 1.8) longest = Math.max(longest, ++high);
                else high = 0;
                if (hunt.loss() > 0) hurt++;
                hunt.hunter.player.setHealth(hunt.hunter.player.getMaxHealth());
                if (hunt.hunter.stance() == Stance.DOWNED) continue;
                hunt.hunter.player.teleportTo(helper.getLevel(), ground.getX() + 0.5, ground.getY(), ground.getZ() + 0.5, 0, 0);
            }
            wall(helper.getLevel(), ground, Blocks.AIR.defaultBlockState());
            seen.remove(BloodClawMove.STAGGER);
            helper.assertTrue(seen.containsAll(expected), "only did " + seen);
            helper.assertTrue(longest > 30, "must stay on the wall, high enough, " + longest);
            helper.assertTrue(hurt > 30, "hurt only " + hurt);
            hunt.end();
        });
    }

    private static void wall(ServerLevel level, BlockPos ground, BlockState block) {
        BlockPos.betweenClosed(ground.offset(9, 0, -10), ground.offset(9, 7, 10)).forEach(at -> level.setBlock(at, block, Block.UPDATE_CLIENTS));
    }

    @GameTest(template = "room", timeoutTicks = 200)
    public static void itsRoarStuns(GameTestHelper helper) {
        at(helper, 2400, ground -> {
            var hunt = new Hunt(helper, ground, 6);
            hunt.beast.setTarget(hunt.hunter.player);
            hunt.ticks(12);
            helper.assertTrue(hunt.hunter.player.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "it begins with a roar");
            hunt.end();
        });
    }

    @GameTest(template = "room", timeoutTicks = 200)
    public static void itLeavesItsBody(GameTestHelper helper) {
        at(helper, 2800, ground -> {
            var hunt = new Hunt(helper, ground, 6);
            hunt.wound(BloodClawBody.BODY, 10000);
            hunt.ticks(60);
            helper.assertTrue(hunt.beast.isCarvable(), "to carve");
            hunt.end();
        });
    }

    @GameTest(template = "room", timeoutTicks = 200)
    public static void itComesFromItsEggAndACommand(GameTestHelper helper) {
        at(helper, 3200, ground -> {
            var hunt = new Hunt(helper, ground, 40);
            hunt.hunter.command("summon wyverncraft:bloodclaw " + ground.getX() + " " + ground.getY() + " " + (ground.getZ() + 20));
            var all = helper.getLevel().getEntitiesOfClass(BloodClaw.class, new AABB(ground.offset(0, 0, 20)).inflate(4));
            helper.assertValueEqual(all.size(), 1, "summoned");
            float height = all.getFirst().getHeight();
            helper.assertTrue(height >= BloodClawBody.SPECIES.size().smallest() && height <= BloodClawBody.SPECIES.size().largest(), "height " + height);
            all.forEach(BloodClaw::discard);
            hunt.end();
        });
    }
}
