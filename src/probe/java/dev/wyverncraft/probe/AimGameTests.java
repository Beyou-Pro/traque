package dev.wyverncraft.probe;

import dev.wyverncraft.HunterData;
import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.beast.BeastPart;
import dev.wyverncraft.beast.Corvalith;
import dev.wyverncraft.beast.CorvalithBody;
import dev.wyverncraft.beast.CreaturePart;
import dev.wyverncraft.beast.rules.CorvalithMove;
import dev.wyverncraft.beast.rules.WheelPart;
import dev.wyverncraft.combat.Aim;
import dev.wyverncraft.combat.Aims;
import dev.wyverncraft.combat.Combat;
import dev.wyverncraft.combat.rules.Aiming;
import dev.wyverncraft.combat.rules.Attacks;
import dev.wyverncraft.combat.rules.CombatAction;
import dev.wyverncraft.combat.rules.Stance;
import dev.wyverncraft.damage.Zones;
import dev.wyverncraft.damage.rules.PhysicalType;
import dev.wyverncraft.dummy.SparringDummy;
import dev.wyverncraft.dummy.TrainingDummies;
import dev.wyverncraft.net.AimRequest;
import dev.wyverncraft.net.AttackAnswer;
import dev.wyverncraft.probe.CorvalithGameTests.Hunt;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Blows that go to the part a hunter chose. The hunters look away from it, so that only the choice can explain what is hit. */
@GameTestHolder(Wyverncraft.ID)
@PrefixGameTestTemplate(false)
public final class AimGameTests {
    /** From the shoulder, a little less than the blade: the edge of a box may be between two places of the blade. */
    private static final double SURE_REACH = 2.45, SHOULDER = 1.4;

    private static int place(LivingEntity creature, String part) {
        var wheel = ((CreaturePart.Owner) creature).wheel();
        for (int i = 0; i < wheel.size(); i++) {
            if (wheel.get(i).name().equals(part)) return i;
        }
        throw new IllegalArgumentException(part);
    }

    /** What the client of the wheel sends. */
    private static void aim(TestHunter hunter, LivingEntity creature, String part) {
        Aims.answer(hunter.player, new AimRequest(new Aim(creature.getId(), place(creature, part))));
    }

    private static void aim(TestHunter hunter, Corvalith beast, BeastPart part) {
        aim(hunter, beast, part.name());
    }

    /** It does not move, above the room: the barriers around it are too close for who goes around such a beast. */
    private static Hunt still(GameTestHelper helper, float height) {
        var hunt = new Hunt(helper, 4);
        hunt.beast.setHeight(height);
        hunt.beast.setNoAi(true);
        hunt.beast.setNoGravity(true);
        hunt.beast.moveTo(hunt.beast.getX(), hunt.beast.getY() + 20, hunt.beast.getZ(), 180, 0);
        hunt.beast.setYBodyRot(180);
        hunt.beast.setYHeadRot(180);
        hunt.beast.tick();
        hunt.hunter.player.setNoGravity(true);
        return hunt;
    }

    private static void stand(TestHunter hunter, Vec3 at, float look) {
        hunter.player.moveTo(at.x, at.y, at.z, look, 0);
        hunter.player.setYHeadRot(look);
        hunter.player.setDeltaMovement(Vec3.ZERO);
    }

    private static float yaw(Vec3 from, Vec3 to) {
        return (float) Math.toDegrees(Math.atan2(-(to.x - from.x), to.z - from.z));
    }

    private static void cleave(GameTestHelper helper, TestHunter hunter) {
        helper.assertTrue(hunter.asks(CombatAction.PRIMARY), "must charge");
        helper.assertTrue(hunter.asks(CombatAction.RELEASE), "must release");
        hold(hunter, 26);
    }

    /** The beast pushes whoever stands against it. Nothing stops them in the air, so they are put back. */
    private static void hold(TestHunter hunter, int ticks) {
        Vec3 at = hunter.player.position();
        for (int i = 0; i < ticks; i++) {
            hunter.player.setPos(at);
            hunter.player.setDeltaMovement(Vec3.ZERO);
            hunter.ticks(1);
        }
    }

    private static CompoundTag damage(Corvalith beast) {
        var saved = new CompoundTag();
        beast.addAdditionalSaveData(saved);
        return saved.getCompound("PartDamage");
    }

    /** The part hurt by this, or null. */
    @Nullable
    private static BeastPart hurt(Corvalith beast, Runnable blow) {
        float health = beast.getHealth();
        var before = damage(beast);
        blow.run();
        if (beast.getHealth() == health) return null;
        var after = damage(beast);
        for (BeastPart part : CorvalithBody.SPECIES.parts()) {
            if (part != CorvalithBody.BODY && after.getFloat(part.name()) > before.getFloat(part.name())) return part;
        }
        return CorvalithBody.BODY;
    }

    private static double reach(Vec3 feet, AABB box) {
        return Math.sqrt(box.distanceToSqr(feet.add(0, SHOULDER, 0)));
    }

    // Which part

    private static void everyPartFromEverySide(GameTestHelper helper, float height) {
        List<String> wrong = new ArrayList<>();
        Map<BeastPart, Integer> reached = new LinkedHashMap<>();
        int without = 0;
        for (BeastPart part : CorvalithBody.SPECIES.parts()) {
            for (int side = 0; side < 360; side += 45) {
                for (double away : new double[] {1.4, 1.9, 2.4}) {
                    for (boolean aims : new boolean[] {true, false}) {
                        var hunt = still(helper, height);
                        Vec3 middle = hunt.beast.position(part);
                        Vec3 from = new Vec3(middle.x, hunt.beast.getY(), middle.z).add(Vec3.directionFromRotation(0, side).scale(away));
                        float look = yaw(from, middle);
                        boolean near = hunt.beast.boxes(hunt.beast.wheel().get(place(hunt.beast, part.name()))).stream()
                                .anyMatch(box -> box == hunt.part(part) && reach(from, box.getBoundingBox()) < SURE_REACH);
                        // Without the choice, the look goes to the part. With it, the look goes the other way.
                        stand(hunt.hunter, from, aims ? look + 170 : look);
                        if (aims) aim(hunt.hunter, hunt.beast, part);
                        BeastPart hit = hurt(hunt.beast, () -> cleave(helper, hunt.hunter));
                        if (near && aims) {
                            reached.merge(part, 1, Integer::sum);
                            if (hit != part) wrong.add(part + " from " + side + " degrees at " + away + ": " + hit);
                        } else if (near && hit != part) {
                            without++;
                        }
                        hunt.beast.discard();
                        hunt.hunter.leave();
                    }
                }
            }
        }
        wrong.forEach(line -> Wyverncraft.LOGGER.error("Aiming at one of {}: {}", height, line));
        Wyverncraft.LOGGER.info("Aiming at one of {}: reached from {}, {} of these blows go to another part without the choice", height, reached, without);
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " wrong, first " + (wrong.isEmpty() ? "" : wrong.getFirst()));
        for (BeastPart part : CorvalithBody.SPECIES.parts()) {
            helper.assertTrue(reached.getOrDefault(part, 0) >= 8, part + " within reach from " + reached.get(part) + " places");
        }
        helper.assertTrue(without > 0, "the choice must change something");
        helper.succeed();
    }

    @GameTest(template = "room", skyAccess = true)
    public static void everyPartOfTheSmallestFromEverySide(GameTestHelper helper) {
        everyPartFromEverySide(helper, CorvalithBody.SPECIES.size().smallest());
    }

    @GameTest(template = "room", skyAccess = true)
    public static void everyPartOfAnOrdinaryOneFromEverySide(GameTestHelper helper) {
        everyPartFromEverySide(helper, CorvalithBody.SPECIES.size().ordinary());
    }

    @GameTest(template = "room", skyAccess = true)
    public static void everyPartOfTheLargestFromEverySide(GameTestHelper helper) {
        everyPartFromEverySide(helper, CorvalithBody.SPECIES.size().largest());
    }

    /** Where the blade meets something else on its way to a leg, that one is spared, and the leg takes the one blow, whole. */
    @GameTest(template = "room", skyAccess = true)
    public static void theBlowWaitsForTheChosenPart(GameTestHelper helper) {
        int found = 0;
        for (int side = 0; side < 360; side += 45) {
            for (double away : new double[] {1, 1.6}) {
                BeastPart[] hits = new BeastPart[2];
                for (int i = 0; i < 2; i++) {
                    var hunt = still(helper, CorvalithBody.SPECIES.size().ordinary());
                    Vec3 leg = hunt.beast.position(CorvalithBody.LEFT_LEG);
                    Vec3 from = new Vec3(leg.x, hunt.beast.getY(), leg.z).add(Vec3.directionFromRotation(0, side).scale(away));
                    stand(hunt.hunter, from, yaw(from, leg));
                    if (i == 1) aim(hunt.hunter, hunt.beast, CorvalithBody.LEFT_LEG);
                    hits[i] = hurt(hunt.beast, () -> cleave(helper, hunt.hunter));
                    if (i == 1) helper.assertValueEqual(hunt.beast.getMaxHealth() - hunt.beast.getHealth(), 8f, "one blow on a leg");
                    hunt.beast.discard();
                    hunt.hunter.leave();
                }
                helper.assertValueEqual(hits[1], CorvalithBody.LEFT_LEG, "with the choice, from " + side + " at " + away);
                found += hits[0] == CorvalithBody.LEFT_LEG ? 0 : 1;
            }
        }
        helper.assertTrue(found >= 5, "places where the choice changes the part: " + found);
        helper.succeed();
    }

    /** Behind the beast, the blow leaves towards the head and meets the tail. Once, and with all its strength. */
    @GameTest(template = "room", skyAccess = true)
    public static void outOfReachAnotherPartTakesTheBlow(GameTestHelper helper) {
        float[] lost = new float[2];
        for (int i = 0; i < 2; i++) {
            var hunt = still(helper, CorvalithBody.SPECIES.size().ordinary());
            Vec3 tail = hunt.beast.position(CorvalithBody.TAIL), head = hunt.beast.position(CorvalithBody.HEAD);
            Vec3 from = new Vec3(tail.x, hunt.beast.getY(), tail.z + 2);
            stand(hunt.hunter, from, i == 0 ? yaw(from, head) : 0);
            if (i == 1) aim(hunt.hunter, hunt.beast, CorvalithBody.HEAD);
            BeastPart hit = hurt(hunt.beast, () -> cleave(helper, hunt.hunter));
            helper.assertValueEqual(hit, CorvalithBody.TAIL, "hit");
            lost[i] = hunt.beast.getMaxHealth() - hunt.beast.getHealth();
            hunt.beast.discard();
            hunt.hunter.leave();
        }
        helper.assertValueEqual(lost[1], lost[0], "the same damage as without the choice");
        helper.succeed();
    }

    /** From too far, the look decides again, and nothing is hit. */
    @GameTest(template = "room", skyAccess = true)
    public static void nothingIsHitFromTooFar(GameTestHelper helper) {
        for (double away : new double[] {4.5, Aiming.GUIDES_WITHIN + 1}) {
            var hunt = still(helper, CorvalithBody.SPECIES.size().ordinary());
            Vec3 leg = hunt.beast.position(CorvalithBody.LEFT_LEG), from = new Vec3(leg.x - away, hunt.beast.getY(), leg.z);
            stand(hunt.hunter, from, -20);
            aim(hunt.hunter, hunt.beast, CorvalithBody.LEFT_LEG);
            helper.assertTrue(hurt(hunt.beast, () -> cleave(helper, hunt.hunter)) == null, "out of reach at " + away);
            float went = hunt.hunter.player.getData(HunterData.SWING).yaw();
            helper.assertTrue(Math.abs(Mth.wrapDegrees(went - (away > Aiming.GUIDES_WITHIN ? -20 : -90))) < 1, "went to " + went + " from " + away);
            hunt.beast.discard();
            hunt.hunter.leave();
        }
        helper.succeed();
    }

    @GameTest(template = "room", skyAccess = true)
    public static void aWallProtectsTheChosenPart(GameTestHelper helper) {
        for (boolean wall : new boolean[] {false, true}) {
            var hunt = still(helper, CorvalithBody.SPECIES.size().ordinary());
            Vec3 leg = hunt.beast.position(CorvalithBody.LEFT_LEG), from = new Vec3(leg.x - 2.4, hunt.beast.getY(), leg.z);
            stand(hunt.hunter, from, 0);
            aim(hunt.hunter, hunt.beast, CorvalithBody.LEFT_LEG);
            var level = helper.getLevel();
            // Between the box of the leg and the hunter.
            double edge = hunt.part(CorvalithBody.LEFT_LEG).getBoundingBox().minX;
            BlockPos middle = BlockPos.containing((edge + from.x + 0.3) / 2, from.y, from.z);
            List<BlockPos> stones = new ArrayList<>();
            for (int y = 0; y <= 5; y++) {
                for (int z = -3; z <= 3; z++) stones.add(middle.offset(0, y, z));
            }
            if (wall) stones.forEach(at -> level.setBlock(at, Blocks.STONE.defaultBlockState(), 2));
            BeastPart hit = hurt(hunt.beast, () -> cleave(helper, hunt.hunter));
            stones.forEach(at -> level.setBlock(at, Blocks.AIR.defaultBlockState(), 2));
            helper.assertTrue(wall ? hit == null : hit == CorvalithBody.LEFT_LEG, "wall: " + wall + ", hit " + hit);
            hunt.beast.discard();
            hunt.hunter.leave();
        }
        helper.succeed();
    }

    // The whole range of attacks

    /** Each blow of the three combos goes to the leg, wherever the hunter looks meanwhile. */
    @GameTest(template = "room", skyAccess = true)
    public static void everyBlowOfACombo(GameTestHelper helper) {
        var hunt = still(helper, CorvalithBody.SPECIES.size().ordinary());
        var hunter = hunt.hunter;
        aim(hunter, hunt.beast, CorvalithBody.LEFT_LEG);
        for (List<CombatAction> combo : List.of(List.of(CombatAction.PRIMARY, CombatAction.PRIMARY, CombatAction.PRIMARY),
                List.of(CombatAction.SECONDARY, CombatAction.SECONDARY, CombatAction.SECONDARY), List.of(CombatAction.BOTH))) {
            Vec3 leg = hunt.beast.position(CorvalithBody.LEFT_LEG), from = new Vec3(leg.x - 1.9, hunt.beast.getY(), leg.z);
            stand(hunter, from, 90);
            for (CombatAction action : combo) {
                BeastPart hit = hurt(hunt.beast, () -> {
                    helper.assertTrue(hunter.asks(action), action + " must start");
                    if (action != CombatAction.SECONDARY) {
                        helper.assertTrue(hunter.asks(CombatAction.RELEASE), "must release");
                    }
                    hunter.player.setYRot(hunter.player.getYRot() + 77);
                    var move = Attacks.move(Combat.get(hunter.player));
                    hold(hunter, move.cancelFrom());
                });
                helper.assertValueEqual(hit, CorvalithBody.LEFT_LEG, "hit by " + hunter.stance());
            }
            hunter.fight(60);
            helper.assertValueEqual(hunter.stance(), Stance.DRAWN, "over");
        }
        // The wound is the business of another test.
        hunt.end();
    }

    @GameTest(template = "room", skyAccess = true)
    public static void aChargeHeldTooLongGoesThereToo(GameTestHelper helper) {
        var hunt = still(helper, CorvalithBody.SPECIES.size().ordinary());
        Vec3 leg = hunt.beast.position(CorvalithBody.RIGHT_LEG), from = new Vec3(leg.x + 2.2, hunt.beast.getY(), leg.z);
        stand(hunt.hunter, from, 120);
        aim(hunt.hunter, hunt.beast, CorvalithBody.RIGHT_LEG);
        BeastPart hit = hurt(hunt.beast, () -> {
            hunt.hunter.asks(CombatAction.PRIMARY);
            hold(hunt.hunter, Attacks.FORCED_RELEASE_TICKS + 26);
        });
        helper.assertValueEqual(hit, CorvalithBody.RIGHT_LEG, "hit");
        hunt.end();
    }

    /** The attacks that carry the hunter forward stop at the part, even at one high above the ground. */
    @GameTest(template = "room", skyAccess = true)
    public static void aLungeNeverPassesThePart(GameTestHelper helper) {
        for (BeastPart part : CorvalithBody.SPECIES.parts()) {
            for (double away : new double[] {1.3, 2, 3}) {
                var hunt = still(helper, CorvalithBody.SPECIES.size().largest());
                Vec3 middle = hunt.beast.position(part);
                Vec3 out = part == CorvalithBody.HEAD ? new Vec3(0, 0, -1) : part == CorvalithBody.TAIL ? new Vec3(0, 0, 1) : new Vec3(part == CorvalithBody.RIGHT_LEG ? 1 : -1, 0, 0);
                Vec3 from = new Vec3(middle.x, hunt.beast.getY(), middle.z).add(out.scale(away));
                stand(hunt.hunter, from, 30);
                aim(hunt.hunter, hunt.beast, part);
                for (int i = 0; i < 3; i++) {
                    helper.assertTrue(hunt.hunter.asks(CombatAction.SECONDARY), "sweep, tackle, bound");
                    hunt.hunter.fight(18);
                }
                hunt.hunter.fight(20);
                double left = hunt.hunter.player.position().subtract(middle).dot(out);
                helper.assertTrue(left > 0.5, part + " from " + away + ": ends " + left + " before it");
                hunt.beast.discard();
                hunt.hunter.leave();
            }
        }
        helper.succeed();
    }

    // Not trusted

    @GameTest(template = "room", skyAccess = true)
    public static void theServerChecksWhatIsAimedAt(GameTestHelper helper) {
        var hunt = still(helper, CorvalithBody.SPECIES.size().ordinary());
        var player = hunt.hunter.player;
        var golem = hunt.hunter.golem(4.5, 6);
        stand(hunt.hunter, hunt.beast.position().add(-4, 0, 0), 0);
        int beast = hunt.beast.getId();
        for (Aim wrong : List.of(new Aim(beast, -1), new Aim(beast, 5), new Aim(beast, Integer.MAX_VALUE), new Aim(beast + 1, 0), new Aim(golem.getId(), 0),
                new Aim(player.getId(), 0), new Aim(Integer.MAX_VALUE, 0), new Aim(-7, 2))) {
            aim(hunt.hunter, hunt.beast, CorvalithBody.HEAD);
            Aims.answer(player, new AimRequest(wrong));
            helper.assertValueEqual(Aims.get(player), Aim.NONE, "after " + wrong);
            helper.assertTrue(Aims.of(player) == null, "nothing aimed at");
            helper.assertTrue(hunt.hunter.asks(CombatAction.SECONDARY), "still fights");
            helper.assertValueEqual(player.getData(HunterData.SWING).yaw(), 0f, "goes where the player looks");
            hunt.hunter.ticks(20);
        }
        // Chosen from near, then too far: it means nothing any more, but comes back with the hunter.
        aim(hunt.hunter, hunt.beast, CorvalithBody.HEAD);
        Vec3 near = player.position();
        player.moveTo(near.x - Aiming.LOST_BEYOND - Aiming.LEEWAY - 1, near.y, near.z);
        helper.assertTrue(Aims.of(player) == null, "too far");
        Aims.answer(player, new AimRequest(Aims.get(player)));
        helper.assertValueEqual(Aims.get(player), Aim.NONE, "refused from too far");
        player.moveTo(near.x, near.y, near.z);
        aim(hunt.hunter, hunt.beast, CorvalithBody.HEAD);
        helper.assertTrue(Aims.of(player) != null, "aimed at again");
        hunt.beast.hurt(player.damageSources().genericKill(), Float.MAX_VALUE);
        helper.assertTrue(hunt.beast.isDeadOrDying() && Aims.of(player) == null, "not once dead");
        helper.assertTrue(hunt.hunter.asks(CombatAction.SECONDARY), "still fights");
        hunt.hunter.fight(20);
        golem.discard();
        hunt.end();
    }

    /** The one who strikes is told which way the blow really goes. */
    @GameTest(template = "room", skyAccess = true)
    public static void theAnswerTellsTheWay(GameTestHelper helper) {
        var hunt = still(helper, CorvalithBody.SPECIES.size().ordinary());
        Vec3 leg = hunt.beast.position(CorvalithBody.LEFT_LEG);
        stand(hunt.hunter, new Vec3(leg.x - 2, hunt.beast.getY(), leg.z), 10);
        aim(hunt.hunter, hunt.beast, CorvalithBody.LEFT_LEG);
        hunt.hunter.packets();
        hunt.hunter.asks(CombatAction.PRIMARY);
        hunt.hunter.asks(CombatAction.RELEASE);
        var answers = hunt.hunter.payloads(AttackAnswer.class);
        helper.assertValueEqual(answers.size(), 2, "answers");
        helper.assertTrue(Math.abs(answers.get(0).yaw() - 10) < 1e-3, "a charge follows the look: " + answers.get(0).yaw());
        helper.assertTrue(Math.abs(answers.get(1).yaw() + 90) < 1e-3, "the blow goes to the leg: " + answers.get(1).yaw());
        helper.assertTrue(hunt.hunter.player.getYRot() == 10, "the look does not move");
        hunt.end();
    }

    // Several

    @GameTest(template = "room", skyAccess = true)
    public static void twoHuntersOnTwoParts(GameTestHelper helper) {
        var hunt = still(helper, CorvalithBody.SPECIES.size().ordinary());
        var other = TestHunter.drawn(helper, new BlockPos(6, 2, 1));
        other.player.setNoGravity(true);
        Vec3 left = hunt.beast.position(CorvalithBody.LEFT_LEG), right = hunt.beast.position(CorvalithBody.RIGHT_LEG);
        stand(hunt.hunter, new Vec3(left.x - 2, hunt.beast.getY(), left.z), 0);
        stand(other, new Vec3(right.x + 2, hunt.beast.getY(), right.z), 0);
        aim(hunt.hunter, hunt.beast, CorvalithBody.LEFT_LEG);
        aim(other, hunt.beast, CorvalithBody.RIGHT_LEG);
        for (TestHunter each : List.of(hunt.hunter, other)) {
            each.asks(CombatAction.PRIMARY);
            each.asks(CombatAction.RELEASE);
        }
        for (int i = 0; i < 26; i++) {
            hunt.hunter.fight(1);
            other.fight(1);
        }
        var damage = damage(hunt.beast);
        helper.assertTrue(damage.getFloat("left_leg") > 0 && damage.getFloat("left_leg") == damage.getFloat("right_leg"), "each its own leg: " + damage);
        helper.assertValueEqual(damage.size(), 2, "nothing else");
        other.leave();
        hunt.end();
    }

    /** A golem in the way of the blade takes its own share as before, and keeps nothing from the part. */
    @GameTest(template = "room", skyAccess = true)
    public static void theOthersAroundAreStillHit(GameTestHelper helper) {
        var hunt = still(helper, CorvalithBody.SPECIES.size().ordinary());
        Vec3 leg = hunt.beast.position(CorvalithBody.LEFT_LEG), from = new Vec3(leg.x - 1.7, hunt.beast.getY(), leg.z);
        var golem = hunt.hunter.golem(4.5, 6);
        golem.moveTo(from.x + 1.5, from.y, from.z);
        stand(hunt.hunter, from, 0);
        aim(hunt.hunter, hunt.beast, CorvalithBody.LEFT_LEG);
        BeastPart hit = hurt(hunt.beast, () -> cleave(helper, hunt.hunter));
        helper.assertValueEqual(hit, CorvalithBody.LEFT_LEG, "the leg");
        helper.assertValueEqual(golem.getMaxHealth() - golem.getHealth(), 10f, "the golem");
        golem.discard();
        hunt.end();
    }

    /** During an attack the parts move with the pose: the blow still finds the chosen one. */
    @GameTest(template = "room", skyAccess = true)
    public static void whileTheBeastMoves(GameTestHelper helper) {
        for (BeastPart part : List.of(CorvalithBody.TAIL, CorvalithBody.LEFT_LEG, CorvalithBody.RIGHT_LEG)) {
            var hunt = still(helper, CorvalithBody.SPECIES.size().ordinary());
            hunt.hunter.player.setInvulnerable(true);
            hunt.beast.setNoAi(false);
            hunt.beast.begin(CorvalithMove.STAGGER);
            for (int i = 0; i < 5; i++) hunt.beast.tick();
            Vec3 middle = hunt.beast.position(part);
            double out = part == CorvalithBody.RIGHT_LEG ? 1.9 : -1.9;
            stand(hunt.hunter, new Vec3(middle.x + out, hunt.beast.getY(), middle.z), 0);
            aim(hunt.hunter, hunt.beast, part);
            BeastPart hit = hurt(hunt.beast, () -> {
                hunt.hunter.asks(CombatAction.PRIMARY);
                hunt.hunter.asks(CombatAction.RELEASE);
                for (int i = 0; i < 26; i++) {
                    hunt.beast.tick();
                    hold(hunt.hunter, 1);
                }
            });
            helper.assertValueEqual(hit, part, "hit");
            hunt.beast.discard();
            hunt.hunter.leave();
        }
        helper.succeed();
    }

    @GameTest(template = "room")
    public static void everyPartOfTheSparringDummy(GameTestHelper helper) {
        for (String part : List.of("body", "head", "left_arm", "right_arm")) {
            var hunter = TestHunter.drawn(helper, new BlockPos(4, 2, 2));
            SparringDummy dummy = helper.spawn(TrainingDummies.SPARRING.get(), new Vec3(4.5, 2, 4.3));
            dummy.setYRot(180);
            dummy.tick();
            helper.assertValueEqual(dummy.wheel().size(), 4, "parts");
            WheelPart chosen = dummy.wheel().get(place(dummy, part));
            aim(hunter, dummy, part);
            hunter.player.setYRot(-100);
            cleave(helper, hunter);
            helper.assertValueEqual(dummy.series().hits(), 1, "one blow on " + part);
            // 10 on an ordinary body.
            helper.assertTrue(Math.abs(dummy.series().total() - Zones.of(dummy, chosen.kind()).of(PhysicalType.SEVERING) / 5) < 1e-3,
                    "on the " + part + ": " + dummy.series().total());
            dummy.remove(Entity.RemovalReason.DISCARDED);
            hunter.leave();
        }
        helper.succeed();
    }
}
