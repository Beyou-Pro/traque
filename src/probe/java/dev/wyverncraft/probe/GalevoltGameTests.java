package dev.wyverncraft.probe;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.beast.BeastPart;
import dev.wyverncraft.beast.Beasts;
import dev.wyverncraft.beast.CreaturePart;
import dev.wyverncraft.beast.BeastStorm;
import dev.wyverncraft.beast.Galevolt;
import dev.wyverncraft.beast.GalevoltBody;
import dev.wyverncraft.beast.SeveredPart;
import dev.wyverncraft.beast.rules.GalevoltCharge.Level;
import dev.wyverncraft.beast.rules.GalevoltMove;
import dev.wyverncraft.combat.rules.Stance;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.EnumSet;
import java.util.Set;
import java.util.function.Consumer;

/** The Galevolt, on the bare ground of the world like the BloodClaw. Each test plays the ticks itself: beast, then player. */
@GameTestHolder(Wyverncraft.ID)
@PrefixGameTestTemplate(false)
public final class GalevoltGameTests {
    private static final class Hunt {
        final GameTestHelper helper;
        final BlockPos ground;
        final TestHunter hunter;
        final Galevolt beast;

        /** The beast looks at the hunter, this far from it. It is of the ordinary size. */
        Hunt(GameTestHelper helper, BlockPos ground, double distance) {
            this.helper = helper;
            this.ground = ground;
            hunter = TestHunter.drawn(helper, new BlockPos(4, 2, 1));
            stand();
            hunter.ticks(2);
            beast = Beasts.GALEVOLT.get().create(helper.getLevel());
            beast.moveTo(ground.getX() + 0.5, ground.getY(), ground.getZ() + 0.5 + distance, 180, 0);
            beast.setYBodyRot(180);
            beast.setYHeadRot(180);
            helper.getLevel().addFreshEntity(beast);
        }

        void stand() {
            stand(0);
        }

        void stand(double aside) {
            hunter.player.teleportTo(helper.getLevel(), ground.getX() + 0.5 + aside, ground.getY(), ground.getZ() + 0.5, 0, 0);
        }

        void ticks(int count) {
            for (int i = 0; i < count; i++) {
                // The world does this for what it ticks.
                beast.tickCount++;
                hunter.player.tickCount++;
                hunter.player.invulnerableTime = Math.max(0, hunter.player.invulnerableTime - 1);
                beast.setOldPosAndRot();
                beast.tick();
                hunter.fight(1);
            }
        }

        /** Plays until then, and tells how long it took. */
        int until(GalevoltMove move, int most) {
            for (int i = 0; i < most; i++) {
                if (beast.move() == move) {
                    return i;
                }
                ticks(1);
            }
            throw new GameTestAssertException("never " + move + ", now " + beast.move() + " at " + beast.position()
                    + (beast.isAirborne() ? " in the sky" : ""));
        }

        void load(Consumer<CompoundTag> change) {
            var tag = new CompoundTag();
            beast.addAdditionalSaveData(tag);
            change.accept(tag);
            beast.readAdditionalSaveData(tag);
        }

        /** In the sky, this high. */
        void lift(double high) {
            load(tag -> tag.putBoolean("Airborne", true));
            beast.setPos(beast.getX(), ground.getY() + high, beast.getZ());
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
    private static float taken(GameTestHelper helper, BlockPos ground, GalevoltMove move, double distance, Consumer<Hunt> before) {
        var hunt = new Hunt(helper, ground, distance);
        before.accept(hunt);
        hunt.beast.setTarget(hunt.hunter.player);
        hunt.beast.begin(move);
        int ticks = move == GalevoltMove.PIN ? GalevoltMove.RELEASES : move.move().hitsTo();
        float loss = 0;
        for (int i = 0; i < ticks + 2; i++) {
            hunt.ticks(1);
            // They may already heal during a long beam.
            loss = Math.max(loss, hunt.loss());
        }
        hunt.end();
        return loss;
    }

    @GameTest(template = "room", timeoutTicks = 200)
    public static void galevoltAttacksHurt(GameTestHelper helper) {
        at(helper, 6000, ground -> {
            for (var move : EnumSet.of(GalevoltMove.LEFT_SWEEP, GalevoltMove.RIGHT_SWEEP, GalevoltMove.LEFT_SLAM, GalevoltMove.RIGHT_SLAM,
                    GalevoltMove.TAIL_SWEEP, GalevoltMove.DISCHARGE)) {
                helper.assertValueEqual(taken(helper, ground, move, 5, hunt -> {}), move.move().damage(), move.name());
            }
            for (var move : EnumSet.of(GalevoltMove.HORN_CHARGE, GalevoltMove.LEAP, GalevoltMove.BEAM)) {
                helper.assertValueEqual(taken(helper, ground, move, 13, hunt -> {}), move.move().damage(), move.name());
            }
            for (var move : EnumSet.of(GalevoltMove.AIR_BEAM, GalevoltMove.ULTIMATE, GalevoltMove.DIVE, GalevoltMove.SWOOP)) {
                helper.assertValueEqual(taken(helper, ground, move, 12, hunt -> hunt.lift(9)), move.move().damage(), move.name());
            }
            helper.assertValueEqual(taken(helper, ground, GalevoltMove.PIN, 7, hunt -> {}), 60f, "pin, bite and shock");
            helper.assertValueEqual(taken(helper, ground, GalevoltMove.ROAR, 5, hunt -> {}), 0f, "roar");
        });
    }

    @GameTest(template = "room", timeoutTicks = 200)
    public static void galevoltChargedAndEnragedHurtsMore(GameTestHelper helper) {
        at(helper, 6400, ground -> {
            float charged = taken(helper, ground, GalevoltMove.LEFT_SWEEP, 5, hunt -> hunt.load(tag -> tag.putInt("Charge", 70)));
            helper.assertTrue(Math.abs(charged - 35 * 1.15f) < 0.01f, "charged " + charged);
            float both = taken(helper, ground, GalevoltMove.LEFT_SWEEP, 5, hunt -> {
                hunt.load(tag -> tag.putInt("Charge", 70));
                hunt.beast.setHealth(hunt.beast.getMaxHealth() / 2);
                hunt.ticks(1);
                helper.assertTrue(hunt.beast.isEnraged(), "in its rage");
            });
            helper.assertTrue(Math.abs(both - 35 * 1.15f * 1.15f) < 0.01f, "charged and enraged " + both);
        });
    }

    /** It rises as the beam is gathered, stays ten seconds after it, then the weather is as before. It does not feed the beast. */
    @GameTest(template = "room", timeoutTicks = 200)
    public static void galevoltRaisesAStormForItsBeam(GameTestHelper helper) {
        at(helper, 11600, ground -> {
            var level = helper.getLevel();
            var weather = level.getLevelData();
            while (BeastStorm.left(level) > 0) BeastStorm.tick(level);
            level.setWeatherParameters(6000, 0, false, false);
            var hunt = new Hunt(helper, ground, 20);
            hunt.load(tag -> tag.putInt("Charge", 30));
            hunt.beast.setTarget(hunt.hunter.player);
            hunt.beast.begin(GalevoltMove.BEAM);
            hunt.ticks(2);
            helper.assertTrue(weather.isThundering() && weather.isRaining(), "a storm");
            hunt.ticks(80);
            for (int i = 0; i < 82; i++) BeastStorm.tick(level);
            helper.assertTrue(hunt.beast.charge(0) < 0.33f, "it charges as without a storm, " + hunt.beast.charge(0));
            hunt.ticks(12);
            helper.assertTrue(hunt.beast.beamEnd() != null, "its beam");
            helper.assertValueEqual(BeastStorm.left(level), 240, "ten seconds after its beam");
            hunt.end();
            for (int i = 0; i < 239; i++) BeastStorm.tick(level);
            helper.assertTrue(weather.isThundering(), "until then");
            BeastStorm.tick(level);
            helper.assertFalse(weather.isThundering() || weather.isRaining(), "over");
        });
    }

    private static void wall(ServerLevel level, BlockPos from, BlockState block) {
        BlockPos.betweenClosed(from.offset(-6, 0, 0), from.offset(6, 8, 0)).forEach(at -> level.setBlock(at, block, Block.UPDATE_CLIENTS));
    }

    @GameTest(template = "room", timeoutTicks = 200)
    public static void galevoltBeamGoesFarAndStopsAtWalls(GameTestHelper helper) {
        at(helper, 6800, ground -> {
            helper.assertValueEqual(taken(helper, ground, GalevoltMove.BEAM, 27, hunt -> {}), 55f, "from far away");
            wall(helper.getLevel(), ground.offset(0, 0, 3), Blocks.STONE.defaultBlockState());
            float behind = taken(helper, ground, GalevoltMove.BEAM, 20, hunt -> {}), ultimate = taken(helper, ground, GalevoltMove.ULTIMATE, 20, hunt -> hunt.lift(9));
            wall(helper.getLevel(), ground.offset(0, 0, 3), Blocks.AIR.defaultBlockState());
            helper.assertValueEqual(behind, 0f, "behind a wall");
            helper.assertValueEqual(ultimate, 0f, "the great one either");

            // Whoever leaves its line once it no longer turns is safe.
            var hunt = new Hunt(helper, ground, 20);
            hunt.beast.setTarget(hunt.hunter.player);
            hunt.beast.begin(GalevoltMove.BEAM);
            hunt.ticks(GalevoltMove.BEAM.move().lockFrom() + 1);
            helper.assertTrue(hunt.beast.beamEnd() == null, "not yet");
            hunt.hunter.player.teleportTo(helper.getLevel(), ground.getX() + 4.5, ground.getY(), ground.getZ() + 0.5, 0, 0);
            hunt.ticks(8);
            helper.assertTrue(hunt.beast.beamEnd() != null, "now");
            hunt.ticks(20);
            helper.assertValueEqual(hunt.loss(), 0f, "beside it");
            hunt.end();
        });
    }

    @GameTest(template = "room", timeoutTicks = 200)
    public static void galevoltChargesIntoAWall(GameTestHelper helper) {
        at(helper, 7200, ground -> {
            wall(helper.getLevel(), ground.offset(0, 0, 3), Blocks.STONE.defaultBlockState());
            var hunt = new Hunt(helper, ground, 14);
            hunt.beast.setTarget(hunt.hunter.player);
            hunt.beast.begin(GalevoltMove.HORN_CHARGE);
            hunt.until(GalevoltMove.STAGGER, 60);
            helper.assertValueEqual(hunt.loss(), 0f, "behind the wall");
            wall(helper.getLevel(), ground.offset(0, 0, 3), Blocks.AIR.defaultBlockState());
            hunt.end();
        });
    }

    @GameTest(template = "room", timeoutTicks = 200)
    public static void galevoltPinHoldsThenReleases(GameTestHelper helper) {
        at(helper, 7600, ground -> {
            var hunt = new Hunt(helper, ground, 6);
            var player = hunt.hunter.player;
            hunt.beast.setTarget(player);
            hunt.beast.begin(GalevoltMove.PIN);
            hunt.ticks(GalevoltMove.PIN.move().hitsTo() + 2);
            helper.assertValueEqual(hunt.loss(), 15f, "caught");
            var held = player.position();
            hunt.ticks(GalevoltMove.SHOCKS - GalevoltMove.PIN.move().hitsTo());
            helper.assertTrue(player.position().distanceTo(held) < 1, "held in place");
            helper.assertValueEqual(hunt.loss(), 60f, "bitten and shocked");
            hunt.ticks(20);
            helper.assertTrue(player.position().distanceTo(hunt.beast.position()) > held.distanceTo(hunt.beast.position()) + 0.7, "thrown away");
            hunt.end();

            // Nobody there: it bites nobody.
            var missed = new Hunt(helper, ground, 20);
            missed.beast.begin(GalevoltMove.PIN);
            missed.ticks(GalevoltMove.PIN.length(false) + 1);
            helper.assertValueEqual(missed.loss(), 0f, "missed");
            helper.assertTrue(missed.beast.move() != GalevoltMove.PIN, "it ends");
            missed.end();
        });
    }

    @GameTest(template = "room", timeoutTicks = 200)
    public static void galevoltRoarsFirstAndPushes(GameTestHelper helper) {
        at(helper, 8000, ground -> {
            var hunt = new Hunt(helper, ground, 7);
            hunt.beast.setTarget(hunt.hunter.player);
            hunt.ticks(2);
            helper.assertValueEqual(hunt.beast.move(), GalevoltMove.ROAR, "move");
            double before = hunt.hunter.player.position().distanceTo(hunt.beast.position());
            hunt.ticks(40);
            helper.assertTrue(hunt.hunter.player.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "slowed");
            helper.assertTrue(hunt.hunter.player.position().distanceTo(hunt.beast.position()) > before + 0.4, "pushed");
            hunt.end();
        });
    }

    @GameTest(template = "room", timeoutTicks = 200)
    public static void galevoltGivesEverythingThenIsExhausted(GameTestHelper helper) {
        at(helper, 8400, ground -> {
            var hunt = new Hunt(helper, ground, 12);
            hunt.load(tag -> {
                tag.putInt("Charge", 100);
                tag.putBoolean("Met", true);
            });
            hunt.hunter.player.setInvulnerable(true);
            hunt.beast.setTarget(hunt.hunter.player);
            hunt.until(GalevoltMove.ULTIMATE, 60);
            hunt.ticks(80);
            helper.assertTrue(hunt.beast.charge(0) == 1, "it still holds everything");
            helper.assertTrue(hunt.beast.isAirborne() && hunt.beast.getY() > ground.getY() + 5, "from the sky, " + hunt.beast.position());
            var there = hunt.beast.position();
            hunt.ticks(GalevoltMove.ULTIMATE.move().lockFrom() - 80);
            helper.assertTrue(hunt.beast.position().distanceTo(there) < 0.5, "it does not move, " + there + " then " + hunt.beast.position());
            hunt.ticks(1);
            // It aimed at where its target was then, wherever they go now.
            var aimed = hunt.beast.beamEnds();
            helper.assertTrue(aimed.distanceTo(hunt.hunter.player.position()) < 3, "at its target, " + aimed);
            hunt.stand(6);
            hunt.ticks(30);
            helper.assertTrue(hunt.beast.beamEnds().distanceTo(aimed) < 0.5, "it does not follow, " + aimed + " then " + hunt.beast.beamEnds());
            hunt.until(GalevoltMove.LANDING, 60);
            hunt.until(GalevoltMove.EXHAUSTED, 60);
            helper.assertTrue(!hunt.beast.isAirborne() && hunt.beast.onGround(), "on the ground");
            helper.assertValueEqual(hunt.beast.chargeLevel(), Level.DISCHARGED, "level");
            helper.assertTrue(hunt.beast.charge(0) == 0, "nothing is left");
            hunt.wound(GalevoltBody.HEAD, 10);
            helper.assertTrue(Math.abs(hunt.beast.getMaxHealth() - hunt.beast.getHealth() - 13) < 0.01, "its head takes more");
            hunt.wound(GalevoltBody.TAIL, 10);
            helper.assertTrue(Math.abs(hunt.beast.getMaxHealth() - hunt.beast.getHealth() - 23) < 0.01, "not its tail");
            hunt.ticks(78);
            helper.assertValueEqual(hunt.beast.move(), GalevoltMove.EXHAUSTED, "four seconds");
            hunt.ticks(3);
            helper.assertTrue(hunt.beast.move() != GalevoltMove.EXHAUSTED, "it recovers");
            hunt.end();
        });
    }

    @GameTest(template = "room", timeoutTicks = 200)
    public static void galevoltChargesOnSand(GameTestHelper helper) {
        at(helper, 8800, ground -> {
            float earth = dragged(helper, ground);
            var level = helper.getLevel();
            var before = level.getBlockState(ground.below());
            BlockPos.betweenClosed(ground.offset(-25, -1, -25), ground.offset(25, -1, 25)).forEach(at -> level.setBlock(at, Blocks.SAND.defaultBlockState(), 2));
            float sand = dragged(helper, ground);
            BlockPos.betweenClosed(ground.offset(-25, -1, -25), ground.offset(25, -1, 25)).forEach(at -> level.setBlock(at, before, 2));
            helper.assertTrue(sand > earth + 0.02f, "on sand " + sand + ", on earth " + earth);
        });
    }

    /** What it holds after some walking and two sweeps. */
    private static float dragged(GameTestHelper helper, BlockPos ground) {
        var hunt = new Hunt(helper, ground, 20);
        hunt.hunter.player.setInvulnerable(true);
        hunt.load(tag -> tag.putBoolean("Met", true));
        hunt.beast.setTarget(hunt.hunter.player);
        hunt.beast.begin(GalevoltMove.LEFT_SWEEP);
        hunt.ticks(GalevoltMove.LEFT_SWEEP.move().ticks() + 1);
        for (int i = 0; i < 30; i++) {
            hunt.beast.getNavigation().moveTo(ground.getX(), ground.getY(), ground.getZ(), 1.4);
            hunt.ticks(1);
        }
        hunt.beast.begin(GalevoltMove.LEFT_SWEEP);
        hunt.ticks(30);
        float held = hunt.beast.charge(0);
        hunt.end();
        return held;
    }

    /** Hunted for long by somebody who goes from one place to another from time to time: it uses all that it knows, flies and comes down by itself. */
    @GameTest(template = "room", timeoutTicks = 200)
    public static void galevoltHuntsWithAllItKnows(GameTestHelper helper) {
        at(helper, 9200, ground -> {
            var hunt = new Hunt(helper, ground, 10);
            var seen = EnumSet.noneOf(GalevoltMove.class);
            var expected = EnumSet.allOf(GalevoltMove.class);
            expected.removeAll(EnumSet.of(GalevoltMove.STAGGER, GalevoltMove.FALL, GalevoltMove.CRASH));
            int hurt = 0, flights = 0, longest = 0, airborne = 0, flown = 0, ticks = 0;
            double highest = 0;
            // It draws its attacks at random: a rare one may take longer to come.
            for (int i = 0; i < 12000 || i < 160000 && !seen.containsAll(expected); i++, ticks++) {
                boolean flew = hunt.beast.isAirborne();
                // It may lose sight of somebody who is moved like this.
                hunt.beast.setTarget(hunt.hunter.player);
                hunt.ticks(1);
                var move = hunt.beast.move();
                if (move != null) seen.add(move);
                if (hunt.loss() > 0) hurt++;
                if (hunt.beast.isAirborne()) {
                    airborne++;
                    flown++;
                    highest = Math.max(highest, hunt.beast.getY() - ground.getY());
                    if (!flew) flights++;
                } else {
                    longest = Math.max(longest, airborne);
                    airborne = 0;
                }
                hunt.hunter.player.setHealth(hunt.hunter.player.getMaxHealth());
                if (i % 40 == 0 && hunt.hunter.stance() != Stance.DOWNED) hunt.stand(i / 200 % 2 * 14);
            }
            expected.removeAll(seen);
            helper.assertTrue(expected.isEmpty(), "never did " + expected);
            helper.assertTrue(hurt > 40, "hurt only " + hurt);
            helper.assertTrue(flights >= ticks / 2400 && flights <= ticks / 500, flights + " flights in " + ticks);
            helper.assertTrue(longest < 900, "in the sky for " + longest);
            helper.assertTrue(flown > ticks * 0.45 && flown < ticks * 0.75, "in the sky for " + flown + " of " + ticks);
            helper.assertTrue(highest > 7 && highest < 16, "as high as " + highest);
            hunt.end();
        });
    }

    /** Nobody is there. */
    @GameTest(template = "room", timeoutTicks = 200)
    public static void galevoltSpendsMostOfItsTimeInTheSky(GameTestHelper helper) {
        at(helper, 14400, ground -> {
            var hunt = new Hunt(helper, ground, 10);
            hunt.hunter.player.setGameMode(GameType.CREATIVE);
            int flown = 0, flights = 0, ticks = 16000;
            double furthest = 0;
            for (int i = 0; i < ticks; i++) {
                boolean flew = hunt.beast.isAirborne();
                hunt.ticks(1);
                flown += hunt.beast.isAirborne() ? 1 : 0;
                flights += hunt.beast.isAirborne() && !flew ? 1 : 0;
                furthest = Math.max(furthest, hunt.beast.position().subtract(ground.getBottomCenter()).horizontalDistance());
            }
            helper.assertTrue(flown > ticks * 0.65 && flown < ticks * 0.77, "in the sky for " + flown + " of " + ticks);
            helper.assertTrue(flights >= 8, "it comes down between its flights, " + flights);
            helper.assertTrue(furthest > 20 && furthest < 64, "around its home, " + furthest);
            hunt.end();
        });
    }

    @GameTest(template = "room", timeoutTicks = 200)
    public static void galevoltFallsWhenWoundedInTheSky(GameTestHelper helper) {
        at(helper, 9600, ground -> {
            var hunt = new Hunt(helper, ground, 12);
            hunt.lift(9);
            hunt.beast.setTarget(hunt.hunter.player);
            hunt.ticks(3);
            hunt.wound(GalevoltBody.BODY, 40);
            helper.assertTrue(hunt.beast.move() != GalevoltMove.FALL, "not yet");
            hunt.wound(GalevoltBody.BODY, 25);
            helper.assertValueEqual(hunt.beast.move(), GalevoltMove.FALL, "move");
            float health = hunt.beast.getHealth();
            hunt.until(GalevoltMove.CRASH, 80);
            helper.assertFalse(hunt.beast.isAirborne() || hunt.beast.isNoGravity(), "on the ground");
            helper.assertTrue(hunt.beast.getY() < ground.getY() + 1, "really");
            helper.assertValueEqual(hunt.beast.getHealth(), health, "the fall itself does not hurt");
            hunt.end();

            var broken = new Hunt(helper, ground, 12);
            broken.lift(9);
            broken.wound(GalevoltBody.LEFT_WING, 131);
            helper.assertValueEqual(broken.beast.move(), GalevoltMove.FALL, "a wing less");
            broken.until(GalevoltMove.CRASH, 80);
            broken.end();

            var killed = new Hunt(helper, ground, 12);
            killed.lift(9);
            killed.wound(GalevoltBody.BODY, 10000);
            killed.ticks(60);
            helper.assertTrue(killed.beast.getY() < ground.getY() + 1, "its body falls");
            helper.assertTrue(killed.beast.isCarvable(), "to carve");
            killed.end();
        });
    }

    @GameTest(template = "room", timeoutTicks = 200)
    public static void galevoltLandsWithoutAPrey(GameTestHelper helper) {
        at(helper, 10000, ground -> {
            var hunt = new Hunt(helper, ground, 12);
            hunt.hunter.player.setInvulnerable(true);
            hunt.hunter.player.getAbilities().invulnerable = true;
            hunt.lift(20);
            // As it was saved.
            var saved = new CompoundTag();
            hunt.beast.addAdditionalSaveData(saved);
            helper.assertTrue(saved.getBoolean("Airborne"), "saved in the sky");
            // Not before the end of its stroll.
            hunt.until(GalevoltMove.LANDING, 1500);
            hunt.ticks(GalevoltMove.LANDING.move().ticks() + 2);
            helper.assertTrue(!hunt.beast.isAirborne() && hunt.beast.onGround(), "on the ground");
            hunt.end();
        });
    }

    @GameTest(template = "room", timeoutTicks = 200)
    public static void galevoltNeverFliesUnderARoof(GameTestHelper helper) {
        at(helper, 10400, ground -> {
            var level = helper.getLevel();
            var roof = ground.above(12);
            BlockPos.betweenClosed(roof.offset(-20, 0, -20), roof.offset(20, 0, 20)).forEach(at -> level.setBlock(at, Blocks.STONE.defaultBlockState(), 2));
            var hunt = new Hunt(helper, ground, 10);
            hunt.hunter.player.setInvulnerable(true);
            // Even with its great beam ready.
            hunt.load(tag -> tag.putInt("Charge", 100));
            boolean flew = false;
            for (int i = 0; i < 1500; i++) {
                hunt.ticks(1);
                hunt.beast.setTarget(hunt.hunter.player);
                flew |= hunt.beast.isAirborne();
                if (i % 40 == 0) hunt.stand();
            }
            BlockPos.betweenClosed(roof.offset(-20, 0, -20), roof.offset(20, 0, 20)).forEach(at -> level.setBlock(at, Blocks.AIR.defaultBlockState(), 2));
            hunt.end();
            helper.assertFalse(flew, "under a roof");
        });
    }

    @GameTest(template = "room", timeoutTicks = 200)
    public static void galevoltPartsBreakAndAreRemembered(GameTestHelper helper) {
        at(helper, 10800, ground -> {
            var hunt = new Hunt(helper, ground, 8);
            hunt.load(tag -> tag.putInt("Charge", 100));
            hunt.beast.setTarget(hunt.hunter.player);
            hunt.beast.begin(GalevoltMove.BEAM);
            hunt.ticks(30);
            hunt.wound(GalevoltBody.HEAD, 151);
            helper.assertValueEqual(hunt.beast.move(), GalevoltMove.STAGGER, "its beam stops");
            helper.assertTrue(Math.abs(hunt.beast.charge(0) - 0.7f) < 0.011, "it loses some, " + hunt.beast.charge(0));
            hunt.beast.loseCharge(30);
            helper.assertTrue(Math.abs(hunt.beast.charge(0) - 0.4f) < 0.011, "a deposit was destroyed, " + hunt.beast.charge(0));
            hunt.wound(GalevoltBody.TAIL, 151);
            Set<SeveredPart> fallen = Set.copyOf(helper.getLevel().getEntitiesOfClass(SeveredPart.class, hunt.beast.getBoundingBox().inflate(12)));

            var saved = new CompoundTag();
            hunt.beast.addAdditionalSaveData(saved);
            var loaded = Beasts.GALEVOLT.get().create(helper.getLevel());
            loaded.readAdditionalSaveData(saved);
            helper.assertTrue(loaded.isBroken(GalevoltBody.HEAD) && loaded.isBroken(GalevoltBody.TAIL), "still broken once loaded");
            loaded.loseCharge(-1000);
            helper.assertTrue(Math.abs(loaded.charge(0) - 0.8f) < 0.001, "the most it holds then, " + loaded.charge(0));
            fallen.forEach(SeveredPart::discard);
            hunt.end();
        });
    }

    @GameTest(template = "room", timeoutTicks = 200)
    public static void galevoltIsSummonedCharged(GameTestHelper helper) {
        at(helper, 11200, ground -> {
            var hunt = new Hunt(helper, ground, 30);
            hunt.hunter.command("summon wyverncraft:galevolt " + ground.getX() + " " + ground.getY() + " " + (ground.getZ() + 15) + " {Charge:80}");
            var all = helper.getLevel().getEntitiesOfClass(Galevolt.class, new AABB(ground.offset(0, 0, 15)).inflate(4));
            helper.assertValueEqual(all.size(), 1, "summoned");
            helper.assertTrue(all.getFirst().charge(0) == 0.8f, "charge");
            all.forEach(Galevolt::discard);
            hunt.end();
        });
    }
}
