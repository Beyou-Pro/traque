package dev.wyverncraft.probe;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.beast.BeastPart;
import dev.wyverncraft.beast.Beasts;
import dev.wyverncraft.beast.Corvalith;
import dev.wyverncraft.beast.CorvalithBody;
import dev.wyverncraft.beast.rules.BodyPart;
import dev.wyverncraft.beast.rules.CorvalithMove;
import dev.wyverncraft.beast.rules.CorvalithThought;
import dev.wyverncraft.combat.rules.CombatAction;
import dev.wyverncraft.probe.CorvalithGameTests.Hunt;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** The size of the Corvalith, what can be hit on it, and how it turns. */
@GameTestHolder(Wyverncraft.ID)
@PrefixGameTestTemplate(false)
public final class CorvalithBodyGameTests {
    private static final float MEAN = (CorvalithBody.SPECIES.size().smallest() + CorvalithBody.SPECIES.size().largest()) / 2;

    // Size

    @GameTest(template = "room")
    public static void eachOneHasItsOwnSizeAndKeepsIt(GameTestHelper helper) {
        var level = helper.getLevel();
        Set<Float> seen = new HashSet<>();
        for (int i = 0; i < 30; i++) {
            // What the egg does.
            Corvalith beast = Beasts.CORVALITH.get().spawn(level, helper.absolutePos(new BlockPos(4, 2, 4)), MobSpawnType.SPAWN_EGG);
            float height = beast.getHeight();
            helper.assertTrue(height >= CorvalithBody.SPECIES.size().smallest() - 1e-3 && height <= CorvalithBody.SPECIES.size().largest() + 1e-3, "height " + height);
            helper.assertValueEqual(beast.getMaxHealth(), 500f, "health does not follow the size");
            seen.add(height);
            var saved = beast.saveWithoutId(new CompoundTag());
            Corvalith loaded = (Corvalith) EntityType.loadEntityRecursive(withId(saved), level, entity -> entity);
            helper.assertTrue(Math.abs(loaded.getHeight() - height) < 1e-3, "same size once loaded");
            helper.assertTrue(Math.abs(loaded.getBbWidth() - beast.getBbWidth()) < 1e-3, "same box once loaded");
            beast.discard();
        }
        helper.assertTrue(seen.size() > 25, "all different: " + seen.size());
        helper.succeed();
    }

    private static CompoundTag withId(CompoundTag tag) {
        tag.putString("id", "wyverncraft:corvalith");
        return tag;
    }

    @GameTest(template = "room")
    public static void anOldSaveGetsASizeAndACommandChoosesIt(GameTestHelper helper) {
        var level = helper.getLevel();
        var old = new CompoundTag();
        old.putBoolean("TailBroken", true);
        old.putFloat("TailDamage", 130);
        Set<Float> seen = new HashSet<>();
        for (int i = 0; i < 10; i++) {
            Corvalith beast = (Corvalith) EntityType.loadEntityRecursive(withId(old.copy()), level, entity -> entity);
            helper.assertTrue(beast.isTailBroken(), "the tail broken before 0.12.0 still is");
            helper.assertTrue(beast.getHeight() >= CorvalithBody.SPECIES.size().smallest() - 1e-3 && beast.getHeight() <= CorvalithBody.SPECIES.size().largest() + 1e-3, "height");
            seen.add(beast.getHeight());
        }
        helper.assertTrue(seen.size() > 5, "random");
        var hunter = new TestHunter(helper, new BlockPos(4, 2, 1));
        hunter.command("summon wyverncraft:corvalith ~ ~ ~4 {Height:6.5f,NoAI:1b}");
        var found = level.getEntitiesOfClass(Corvalith.class, hunter.player.getBoundingBox().inflate(8));
        helper.assertValueEqual(found.size(), 1, "summoned");
        helper.assertTrue(Math.abs(found.getFirst().getHeight() - 6.5) < 1e-3, "height " + found.getFirst().getHeight());
        found.getFirst().discard();
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void everythingGrowsWithIt(GameTestHelper helper) {
        for (float height : new float[] {CorvalithBody.SPECIES.size().smallest(), CorvalithBody.SPECIES.size().largest()}) {
            var hunt = new Hunt(helper, 3);
            float before = hunt.part(CorvalithBody.HEAD).getBbWidth(), body = hunt.beast.getBbWidth();
            double head = hunt.beast.position(CorvalithBody.HEAD).y - hunt.beast.getY();
            hunt.beast.setHeight(height);
            float scale = height / CorvalithBody.SPECIES.size().ordinary();
            helper.assertTrue(Math.abs(hunt.part(CorvalithBody.HEAD).getBbWidth() / before - scale) < 1e-3, "head box");
            helper.assertTrue(Math.abs(hunt.beast.getBbWidth() / body - scale) < 1e-3, "body box");
            helper.assertTrue(Math.abs((hunt.beast.position(CorvalithBody.HEAD).y - hunt.beast.getY()) / head - scale) < 1e-2, "place of the head");
            hunt.beast.discard();
            hunt.hunter.leave();
            // The kick of the largest reaches where the one of the smallest does not.
            hunt = new Hunt(helper, 4.9);
            hunt.beast.setHeight(height);
            hunt.beast.begin(CorvalithMove.KICK);
            hunt.ticks(20);
            helper.assertValueEqual(hunt.loss(), height == CorvalithBody.SPECIES.size().largest() ? CorvalithMove.KICK.move().damage() : 0f, "lost to a kick of " + height);
            hunt.beast.discard();
            hunt.hunter.leave();
        }
        helper.succeed();
    }

    // Parts

    /** Where a hunter stands to strike this part: beside it, away from the head, or in front of the head, wherever it is. */
    private static Vec3 stand(Corvalith beast, BeastPart part, double away) {
        Vec3 left = Vec3.directionFromRotation(0, beast.getYRot() - 90);
        Vec3 at = beast.position(part), out = switch (part.name()) {
            case "head" -> at.subtract(beast.position()).multiply(1, 0, 1).normalize();
            case "body" -> left.scale(beast.position(CorvalithBody.HEAD).subtract(beast.position()).dot(left) > 0 ? -1 : 1);
            case "right_leg" -> left.scale(-1);
            default -> left;
        };
        return new Vec3(at.x, beast.getY(), at.z).add(out.scale(away));
    }

    /** What one cleave from there hurts: the part, or null. */
    @Nullable
    private static BeastPart struck(GameTestHelper helper, Hunt hunt, BeastPart aimed, double away, int charge) {
        var player = hunt.hunter.player;
        Vec3 from = stand(hunt.beast, aimed, away), at = hunt.beast.position(aimed);
        float yaw = (float) Math.toDegrees(Math.atan2(-(at.x - from.x), at.z - from.z));
        player.moveTo(from.x, from.y, from.z, yaw, 0);
        player.setNoGravity(true);
        player.setDeltaMovement(Vec3.ZERO);
        float health = hunt.beast.getHealth();
        var before = damage(hunt.beast);
        helper.assertTrue(hunt.hunter.asks(CombatAction.PRIMARY), "must charge");
        hunt.hunter.ticks(charge == 0 ? 0 : 13);
        helper.assertTrue(hunt.hunter.asks(CombatAction.RELEASE), "must release");
        hunt.hunter.ticks(26);
        if (hunt.beast.getHealth() == health) {
            return null;
        }
        var after = damage(hunt.beast);
        for (BeastPart part : CorvalithBody.SPECIES.parts()) {
            if (part != CorvalithBody.BODY && after.getFloat(part.name()) > before.getFloat(part.name())) {
                return part;
            }
        }
        return CorvalithBody.BODY;
    }

    private static CompoundTag damage(Corvalith beast) {
        var saved = new CompoundTag();
        beast.addAdditionalSaveData(saved);
        return saved.getCompound("PartDamage");
    }

    private static void everyPartIsHit(GameTestHelper helper, float height) {
        List<CorvalithThought> states = new ArrayList<>(List.of(CorvalithThought.values()));
        states.add(null);
        List<String> wrong = new ArrayList<>();
        for (float yaw : new float[] {180, 145}) {
            for (CorvalithThought thought : states) {
                for (BeastPart aimed : CorvalithBody.SPECIES.parts()) {
                    // The end of the blade is for the legs: closer, it comes down on the back first.
                    for (double away : aimed.kind().equals(BodyPart.LEG) ? new double[] {2.5, 2.65, 2.8} : new double[] {1.7, 2, 2.3}) {
                        for (int charge = 0; charge <= 1; charge++) {
                            var hunt = new Hunt(helper, 4);
                            hunt.beast.setHeight(height);
                            // Above the room: the barriers around it are too close for such a beast and those who go around it.
                            hunt.beast.setNoGravity(true);
                            hunt.beast.moveTo(hunt.beast.getX(), hunt.beast.getY() + 20, hunt.beast.getZ());
                            hunt.beast.setYRot(yaw);
                            hunt.beast.setYBodyRot(yaw);
                            hunt.beast.setYHeadRot(yaw);
                            hunt.beast.setTarget(hunt.hunter.player);
                            hunt.hunter.player.setInvulnerable(true);
                            // Long enough not to start an attack.
                            hunt.beast.think(thought == null ? CorvalithThought.WATCH : thought, 60);
                            for (int i = 0; i < 24; i++) hunt.beast.tick();
                            if (thought == null) {
                                hunt.beast.think(null, 0);
                                hunt.beast.setNoAi(true);
                                hunt.beast.setYHeadRot(yaw);
                                hunt.beast.setXRot(0);
                                hunt.beast.tick();
                            }
                            BeastPart hit = struck(helper, hunt, aimed, away, charge);
                            if (hit != aimed) {
                                wrong.add((thought == null ? "at rest" : thought) + ", yaw " + yaw + ", charge " + charge + ", " + aimed + " from " + away + ": " + hit);
                            }
                            hunt.beast.discard();
                            hunt.hunter.leave();
                        }
                    }
                }
            }
        }
        wrong.forEach(line -> Wyverncraft.LOGGER.error("Height {}: {}", height, line));
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " wrong, first " + (wrong.isEmpty() ? "" : wrong.getFirst()));
        helper.succeed();
    }

    @GameTest(template = "room", skyAccess = true)
    public static void everyPartOfTheSmallestIsHit(GameTestHelper helper) {
        everyPartIsHit(helper, CorvalithBody.SPECIES.size().smallest());
    }

    @GameTest(template = "room", skyAccess = true)
    public static void everyPartOfAMeanOneIsHit(GameTestHelper helper) {
        everyPartIsHit(helper, MEAN);
    }

    @GameTest(template = "room", skyAccess = true)
    public static void everyPartOfTheLargestIsHit(GameTestHelper helper) {
        everyPartIsHit(helper, CorvalithBody.SPECIES.size().largest());
    }

    // Turning

    @GameTest(template = "room")
    public static void itsBodyDoesNotFollowWhileItThinks(GameTestHelper helper) {
        for (CorvalithThought thought : CorvalithThought.values()) {
            var hunt = new Hunt(helper, 4);
            hunt.beast.setTarget(hunt.hunter.player);
            hunt.hunter.player.setInvulnerable(true);
            hunt.beast.think(thought, 40);
            // On its right flank.
            Vec3 side = hunt.beast.position().add(-4, 0, 0);
            hunt.hunter.player.moveTo(side.x, side.y, side.z, -90, 0);
            for (int i = 0; i < 38; i++) {
                hunt.beast.tick();
                helper.assertValueEqual(hunt.beast.thought(), thought, "thought at " + i);
                helper.assertValueEqual(hunt.beast.getYRot(), 180f, "the body, " + thought);
            }
            float head = Mth.wrapDegrees(hunt.beast.getYHeadRot() - hunt.beast.getYRot());
            helper.assertTrue(thought.isWatching() ? head < -50 : Math.abs(head) < 15, "the head, " + thought + ": " + head);
            for (int i = 0; i < 4; i++) hunt.beast.tick();
            helper.assertTrue(hunt.beast.thought() == null, "over");
            hunt.beast.discard();
            hunt.hunter.leave();
        }
        helper.succeed();
    }

    /** Walking around it with the weapon out is enough to stay behind it for a good part of the fight. */
    @GameTest(template = "room", timeoutTicks = 200)
    public static void itLeavesItsBackToAHunterWhoCirclesIt(GameTestHelper helper) {
        int behind = 0, flank = 0, all = 0, attacks = 0, longestBehind = 0, run = 0;
        for (int fight = 0; fight < 6; fight++) {
            var hunt = new Hunt(helper, 4);
            var player = hunt.hunter.player;
            player.setInvulnerable(true);
            hunt.beast.setTarget(player);
            double angle = 0;
            CorvalithMove move = null;
            for (int tick = 0; tick < 400; tick++) {
                // 0.13 blocks in a tick, the pace of a hunter with the weapon out, at 4 blocks from the middle of the beast.
                angle += Math.toDegrees(0.13 / 4);
                Vec3 at = hunt.beast.position().add(Vec3.directionFromRotation(0, (float) angle).scale(4));
                player.moveTo(at.x, hunt.beast.getY(), at.z);
                float before = hunt.beast.getYRot();
                hunt.beast.tick();
                float turned = Math.abs(Mth.wrapDegrees(hunt.beast.getYRot() - before));
                helper.assertTrue(turned < 3.6, "turned by " + turned + " in one tick");
                float away = Math.abs(hunt.beast.angleTo(player));
                all++;
                flank += away > 60 ? 1 : 0;
                behind += away > 110 ? 1 : 0;
                run = away > 60 ? run + 1 : 0;
                longestBehind = Math.max(longestBehind, run);
                if (hunt.beast.move() != move) {
                    move = hunt.beast.move();
                    attacks += move == null ? 0 : 1;
                }
            }
            hunt.beast.discard();
            hunt.hunter.leave();
        }
        Wyverncraft.LOGGER.info("Circling a Corvalith: {} ticks, on its flank or behind {}, behind {}, longest {}, attacks {}", all, flank, behind,
                longestBehind, attacks);
        helper.assertTrue(flank > all * 0.3, "on its flank or behind for " + flank + " ticks out of " + all);
        helper.assertTrue(behind > all * 0.08, "behind for " + behind + " ticks out of " + all);
        helper.assertTrue(longestBehind > 40, "in a row: " + longestBehind);
        helper.assertTrue(attacks >= 6 * 3, "it still fights: " + attacks + " attacks");
        helper.succeed();
    }

    /** The pauses leave openings, they do not put it to sleep. */
    @GameTest(template = "room")
    public static void itStillAttacksAHunterWhoFacesIt(GameTestHelper helper) {
        var hunt = new Hunt(helper, 4);
        var player = hunt.hunter.player;
        player.setInvulnerable(true);
        hunt.beast.setTarget(player);
        int attacks = 0, thinking = 0, idle = 0;
        CorvalithMove move = null;
        Vec3 place = hunt.beast.position(), front = player.position();
        for (int tick = 0; tick < 1200; tick++) {
            // Both keep their places, or it would wander into the walls of the room.
            hunt.beast.setPos(place.x, hunt.beast.getY(), place.z);
            player.moveTo(front.x, hunt.beast.getY(), front.z);
            hunt.beast.tick();
            idle += hunt.beast.move() == null && hunt.beast.thought() == null ? 1 : 0;
            thinking += hunt.beast.thought() == null ? 0 : 1;
            if (hunt.beast.move() != move) {
                move = hunt.beast.move();
                attacks += move == null ? 0 : 1;
            }
        }
        Wyverncraft.LOGGER.info("Facing a Corvalith for 1200 ticks: {} attacks, {} ticks of thinking, {} of neither", attacks, thinking, idle);
        helper.assertTrue(attacks >= 10, "only " + attacks + " attacks in a minute");
        helper.assertTrue(thinking >= 240, "only " + thinking + " ticks of thinking in a minute");
        hunt.end();
    }

    /** From far away it comes, and turns towards its target before it leaps or strikes. */
    @GameTest(template = "room")
    public static void itTurnsBeforeItAttacks(GameTestHelper helper) {
        var hunt = new Hunt(helper, 3.5);
        var player = hunt.hunter.player;
        player.setInvulnerable(true);
        hunt.beast.setTarget(player);
        // It looks the other way.
        hunt.beast.setYRot(0);
        hunt.beast.setYBodyRot(0);
        int ticks = 0;
        while (hunt.beast.move() == null && ticks++ < 200) hunt.beast.tick();
        helper.assertTrue(hunt.beast.move() != null, "must attack");
        float away = Math.abs(hunt.beast.angleTo(player));
        helper.assertTrue(hunt.beast.move() == CorvalithMove.SWEEP || away <= 40, hunt.beast.move() + " at " + away + " degrees");
        hunt.end();
    }
}
