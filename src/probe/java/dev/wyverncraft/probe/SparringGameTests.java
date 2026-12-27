package dev.wyverncraft.probe;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.beast.CreaturePart;
import dev.wyverncraft.beast.rules.BeastMove;
import dev.wyverncraft.beast.rules.BodyPart;
import dev.wyverncraft.beast.rules.SparringMove;
import dev.wyverncraft.beast.rules.SparringProgram;
import dev.wyverncraft.combat.Combat;
import dev.wyverncraft.combat.Rolls;
import dev.wyverncraft.combat.rules.CombatAction;
import dev.wyverncraft.combat.rules.CombatRules;
import dev.wyverncraft.combat.rules.Stance;
import dev.wyverncraft.dummy.SparringChanged;
import dev.wyverncraft.dummy.SparringDummy;
import dev.wyverncraft.dummy.TrainingDummies;
import dev.wyverncraft.net.RollRequest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;
import java.util.stream.IntStream;

/** The dummy that hits back. Each test plays the ticks itself, in the order of the server: dummy, then player. */
@GameTestHolder(Wyverncraft.ID)
@PrefixGameTestTemplate(false)
public final class SparringGameTests {
    private static final Vec3 DUMMY = new Vec3(4.5, 2, 5);
    private static final BlockPos HUNTER = new BlockPos(4, 2, 2);

    /** A hunter in front of the dummy, 2.2 blocks away. They face each other. */
    private static final class Fight {
        final GameTestHelper helper;
        final TestHunter hunter;
        final SparringDummy dummy;

        Fight(GameTestHelper helper) {
            this.helper = helper;
            hunter = TestHunter.drawn(helper, HUNTER);
            place(4.5, 2.8);
            // Too hungry to heal, so that every loss of health can be read.
            hunter.player.getFoodData().setFoodLevel(10);
            dummy = spawn(helper);
        }

        void place(double x, double z) {
            var at = helper.absoluteVec(new Vec3(x, 2, z));
            hunter.player.setPos(at.x, at.y, at.z);
        }

        Fight wake() {
            dummy.hurt(hunter.player.damageSources().playerAttack(hunter.player), 1);
            helper.assertTrue(dummy.isAwake(), "must wake up");
            return this;
        }

        void tick() {
            dummy.tick();
            Rolls.push(hunter.player);
            hunter.fight(1);
        }

        void ticks(int count) {
            for (int i = 0; i < count; i++) tick();
        }

        /** Until the dummy has just played this tick of this attack, before the player's own tick. */
        void until(SparringMove move, int tick) {
            for (int i = 0; i < 1000; i++) {
                if (dummy.move() == move && dummy.moveTicks(0) >= tick) return;
                tick();
            }
            helper.fail("never reached tick " + tick + " of " + move);
        }

        /** The health this attack takes, from now to its end. */
        float loss(SparringMove move) {
            hunter.player.setHealth(hunter.player.getMaxHealth());
            hunter.player.invulnerableTime = 0;
            while (dummy.move() == move) tick();
            return hunter.player.getMaxHealth() - hunter.player.getHealth();
        }

        void roll(double x, double z) {
            Rolls.answer(hunter.player, new RollRequest((float) x, (float) z));
            helper.assertValueEqual(hunter.stance(), Stance.ROLLING, "stance");
        }

        void end() {
            dummy.discard();
            hunter.leave();
        }
    }

    private static SparringDummy spawn(GameTestHelper helper) {
        var dummy = TrainingDummies.SPARRING.get().create(helper.getLevel());
        var at = helper.absoluteVec(DUMMY);
        dummy.moveTo(at.x, at.y, at.z, 180, 0);
        helper.getLevel().addFreshEntity(dummy);
        return dummy;
    }

    private static CreaturePart<?> part(SparringDummy dummy, Predicate<CreaturePart<?>> wanted) {
        for (var part : dummy.getParts()) {
            if (part instanceof CreaturePart<?> ours && wanted.test(ours)) return ours;
        }
        throw new IllegalStateException("no such part");
    }

    // Behaviour

    @GameTest(template = "room")
    public static void sleepsUntilAPlayerHurtsIt(GameTestHelper helper) {
        var fight = new Fight(helper);
        var pig = helper.spawnWithNoFreeWill(EntityType.PIG, new Vec3(1.5, 2, 1.5));
        fight.dummy.hurt(fight.dummy.damageSources().mobAttack(pig), 3);
        fight.dummy.invulnerableTime = 0;
        fight.dummy.hurt(fight.hunter.player.damageSources().playerAttack(fight.hunter.player), 0);
        fight.ticks(100);
        helper.assertFalse(fight.dummy.isAwake(), "must sleep");
        fight.hunter.player.setGameMode(GameType.CREATIVE);
        fight.wake();
        fight.end();
        helper.succeed();
    }

    @GameTest(template = "room")
    public static void repeatsItsPatternOnTime(GameTestHelper helper) {
        var fight = new Fight(helper).wake();
        var player = fight.hunter.player;
        List<String> seen = new ArrayList<>(), expected = new ArrayList<>();
        int start = 0;
        for (int step = 0; step < 7; step++) {
            var move = SparringProgram.CYCLE.at(step);
            start += SparringMove.REST_TICKS;
            // The spin comes from behind and passes in front in its third tick.
            int hit = move.move().hitsFrom() + (move == SparringMove.SPIN ? 2 : 0);
            expected.add(move + " at " + start);
            expected.add(move.move().damage() + " at " + (start + hit));
            start += move.move().ticks();
        }
        SparringMove last = null;
        for (int tick = 1; tick < start; tick++) {
            fight.place(4.5, 2.8);
            player.setHealth(20);
            player.invulnerableTime = 0;
            fight.dummy.tick();
            if (fight.dummy.move() != last) {
                last = fight.dummy.move();
                if (last != null) seen.add(last + " at " + tick);
            }
            if (player.getHealth() < 20) seen.add(20 - player.getHealth() + " at " + tick);
            fight.hunter.ticks(1);
        }
        helper.assertValueEqual(seen, expected, "attacks and blows");
        fight.end();
        helper.succeed();
    }

    @GameTest(template = "room")
    public static void turnsSlowlyThenNoLonger(GameTestHelper helper) {
        var fight = new Fight(helper).wake();
        fight.until(SparringMove.SLAM, 0);
        fight.place(6.7, 5);
        float last = fight.dummy.getYRot();
        for (int tick = 1; tick <= SparringMove.SLAM.move().ticks(); tick++) {
            fight.dummy.tick();
            float yaw = fight.dummy.getYRot();
            float turned = Math.abs(Mth.degreesDifference(last, yaw));
            boolean free = tick >= 1 && tick <= 15;
            helper.assertTrue(Math.abs(turned - (free ? 6 : 0)) < 0.01, "turned by " + turned + " at " + tick);
            helper.assertValueEqual(fight.dummy.yBodyRot, yaw, "body");
            last = yaw;
            // Right behind it, once it cannot follow any more.
            if (tick == SparringMove.SLAM.move().lockFrom() - 1) fight.place(2.3, 5);
        }
        helper.assertValueEqual(fight.hunter.player.getHealth(), 20f, "health of who stepped aside");
        fight.end();
        helper.succeed();
    }

    @GameTest(template = "room")
    public static void fallsAsleepWithoutATarget(GameTestHelper helper) {
        for (String reason : List.of("spectator", "dead", "gone")) {
            var fight = new Fight(helper).wake();
            fight.until(SparringMove.SLAM, 20);
            switch (reason) {
                case "spectator" -> fight.hunter.player.setGameMode(GameType.SPECTATOR);
                case "dead" -> fight.hunter.player.setHealth(0);
                default -> fight.hunter.leave();
            }
            for (int tick = 21; tick < SparringMove.SLAM.move().ticks(); tick++) {
                fight.dummy.tick();
                helper.assertTrue(fight.dummy.move() == SparringMove.SLAM, "must finish its move: " + reason);
            }
            fight.dummy.tick();
            fight.dummy.tick();
            helper.assertFalse(fight.dummy.isAwake(), "must sleep: " + reason);
            helper.assertTrue(fight.dummy.move() == null, "no more attack: " + reason);
            var weight = part(fight.dummy, part -> part.kind() == BodyPart.ARM);
            helper.assertTrue(weight.getY() - fight.dummy.getY() < 0.3, "weights down");
            fight.dummy.discard();
            if (!reason.equals("gone")) fight.hunter.leave();
        }
        helper.succeed();
    }

    @GameTest(template = "room")
    public static void givesUpOnWhoStaysFar(GameTestHelper helper) {
        var fight = new Fight(helper).wake();
        fight.place(4.5, -5.5);
        for (int i = 0; i < 59; i++) fight.dummy.tick();
        fight.place(4.5, -4.5);
        fight.dummy.tick();
        fight.place(4.5, -5.5);
        // The first attack ends at tick 70, the second one at tick 140. By then it has waited for 80 ticks.
        for (int i = 61; i <= 140; i++) {
            helper.assertTrue(fight.dummy.isAwake(), "asleep at " + i);
            fight.dummy.tick();
        }
        fight.dummy.tick();
        helper.assertFalse(fight.dummy.isAwake(), "must sleep");
        fight.place(4.5, 2.8);
        fight.wake().until(SparringMove.SLAM, 1);
        fight.end();
        helper.succeed();
    }

    @GameTest(template = "room")
    public static void keepsItsTarget(GameTestHelper helper) {
        var fight = new Fight(helper).wake();
        var other = new TestHunter(helper, new BlockPos(1, 2, 5));
        fight.dummy.invulnerableTime = 0;
        fight.dummy.hurt(other.player.damageSources().playerAttack(other.player), 5);
        fight.ticks(20);
        helper.assertTrue(Math.abs(Mth.degreesDifference(fight.dummy.getYRot(), 180)) < 1, "still faces the first hunter");
        other.leave();
        fight.end();
        helper.succeed();
    }

    // Defence

    @GameTest(template = "room")
    public static void guardStopsAllButPartOfTheCrush(GameTestHelper helper) {
        var fight = new Fight(helper).wake();
        for (var move : List.of(SparringMove.SLAM, SparringMove.SPIN)) {
            fight.until(move, 10);
            fight.place(4.5, 2.8);
            helper.assertTrue(fight.hunter.asks(CombatAction.GUARD), "must guard");
            helper.assertValueEqual(fight.loss(move), 0f, "health lost to " + move);
            float cost = 100 - Combat.get(fight.hunter.player).stamina();
            helper.assertValueEqual(cost, Math.max(10, move.move().damage() * 3), "stamina, paid once");
            helper.assertTrue(fight.hunter.asks(CombatAction.LOWER), "must lower the guard");
            fight.ticks(20);
        }
        fight.until(SparringMove.CRUSH, 10);
        fight.place(4.5, 2.8);
        helper.assertTrue(fight.hunter.asks(CombatAction.GUARD), "must guard");
        helper.assertTrue(Math.abs(fight.loss(SparringMove.CRUSH) - 3.6) < 0.01, "health lost to the crush");
        helper.assertValueEqual(Combat.get(fight.hunter.player).stamina(), 64f, "stamina");
        helper.assertValueEqual(fight.hunter.stance(), Stance.GUARDING, "stance");
        fight.end();
        helper.succeed();
    }

    @GameTest(template = "room")
    public static void perfectGuardOpensTheMountainfall(GameTestHelper helper) {
        var fight = new Fight(helper).wake();
        fight.until(SparringMove.SLAM, SparringMove.SLAM.move().hitsFrom() - 3);
        fight.hunter.asks(CombatAction.GUARD);
        fight.ticks(4);
        helper.assertTrue(Combat.get(fight.hunter.player).opening() > 0, "must open");
        helper.assertValueEqual(Combat.get(fight.hunter.player).stamina(), 100f, "stamina");
        helper.assertTrue(fight.hunter.asks(CombatAction.PRIMARY), "must charge");
        helper.assertValueEqual(Combat.get(fight.hunter.player).combo(), 2, "step");
        // The blow was stopped: leaving the guard at once does not make it hurt.
        helper.assertValueEqual(fight.loss(SparringMove.SLAM), 0f, "health lost");
        fight.end();
        helper.succeed();
    }

    /** The first tick of the attack that hurts a hunter in front. */
    private static int firstHit(SparringMove move) {
        BeastMove rules = move.move();
        int tick = 0;
        while (!rules.hurts(tick, 0, 2.2, 0.3, 0, 1.8)) tick++;
        return tick;
    }

    @GameTest(template = "room")
    public static void rollsAvoidEveryAttack(GameTestHelper helper) {
        for (var move : SparringMove.values()) {
            for (Vec3 way : List.of(new Vec3(1, 0, 0), new Vec3(-1, 0, 0), new Vec3(0, 0, -1), new Vec3(0, 0, 1))) {
                var fight = new Fight(helper).wake();
                fight.until(move, firstHit(move) - 4);
                fight.place(4.5, 2.8);
                fight.roll(way.x, way.z);
                helper.assertValueEqual(fight.loss(move), 0f, "health lost to " + move + " rolling to " + way);
                fight.end();
            }
        }
        helper.succeed();
    }

    /** Without leaving the zone, only the safe part of the roll counts. */
    @GameTest(template = "room")
    public static void aBadlyTimedRollDoesNot(GameTestHelper helper) {
        for (var move : SparringMove.values()) {
            for (int early : new int[] {1, 4, 9}) {
                var fight = new Fight(helper).wake();
                fight.until(move, firstHit(move) - early);
                fight.hunter.player.setHealth(20);
                fight.hunter.player.invulnerableTime = 0;
                fight.roll(1, 0);
                while (fight.dummy.move() == move) {
                    fight.place(4.5, 2.8);
                    fight.dummy.tick();
                    fight.hunter.ticks(1);
                }
                float expected = early == 4 ? 0 : move.move().damage();
                helper.assertValueEqual(20 - fight.hunter.player.getHealth(), expected,
                        "health lost to " + move + " rolling " + early + " ticks before");
                fight.end();
            }
        }
        helper.succeed();
    }

    @GameTest(template = "room")
    public static void shoulderHalvesTheBlow(GameTestHelper helper) {
        for (var move : SparringMove.values()) {
            var fight = new Fight(helper).wake();
            fight.until(move, firstHit(move) - 5);
            fight.place(4.5, 2.8);
            fight.hunter.asks(CombatAction.PRIMARY);
            fight.hunter.asks(CombatAction.SECONDARY);
            helper.assertValueEqual(fight.hunter.stance(), Stance.TACKLING, "stance");
            float expected = move.move().damage() * CombatRules.BRACED_DAMAGE;
            helper.assertValueEqual(fight.loss(move), expected, "health lost to " + move);
            fight.end();
        }
        helper.succeed();
    }

    @GameTest(template = "room")
    public static void bodyStopsATackle(GameTestHelper helper) {
        var fight = new Fight(helper);
        fight.place(4.5, 3.4);
        fight.hunter.asks(CombatAction.PRIMARY);
        fight.hunter.asks(CombatAction.SECONDARY);
        fight.hunter.fight(12);
        double gap = fight.dummy.getZ() - 0.6 - fight.hunter.player.getZ() - 0.3;
        helper.assertTrue(gap > -0.01 && gap < 0.3, "stopped " + gap + " blocks before it");
        helper.assertValueEqual(fight.dummy.series().hits(), 1, "hits");
        fight.end();
        helper.succeed();
    }

    // Blows

    @GameTest(template = "room")
    public static void neverKills(GameTestHelper helper) {
        for (float health : new float[] {20, 5, 1.5f, 1}) {
            for (float absorption : new float[] {0, 4}) {
                var fight = new Fight(helper).wake();
                var player = fight.hunter.player;
                fight.until(SparringMove.CRUSH, 30);
                fight.place(4.5, 2.8);
                player.getAttribute(Attributes.MAX_ABSORPTION).setBaseValue(absorption);
                player.setAbsorptionAmount(absorption);
                player.setHealth(health);
                player.invulnerableTime = 0;
                String when = " with " + health + " and " + absorption;
                fight.until(SparringMove.CRUSH, 50);
                helper.assertValueEqual(fight.hunter.stance(), Stance.DOWNED, "thrown" + when);
                helper.assertValueEqual(player.getHealth(), Math.max(1, health - 12 + absorption), "health" + when);
                helper.assertValueEqual(player.getAbsorptionAmount(), 0f, "absorption" + when);
                fight.end();
            }
        }
        helper.succeed();
    }

    @GameTest(template = "room")
    public static void armourProtects(GameTestHelper helper) {
        var fight = new Fight(helper).wake();
        fight.hunter.player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
        fight.until(SparringMove.SLAM, 1);
        float loss = fight.loss(SparringMove.SLAM);
        helper.assertTrue(loss > 3 && loss < 6, "lost " + loss);
        fight.end();
        helper.succeed();
    }

    @GameTest(template = "room")
    public static void creativePlayersAreNotHurt(GameTestHelper helper) {
        var fight = new Fight(helper).wake();
        fight.hunter.player.setGameMode(GameType.CREATIVE);
        fight.until(SparringMove.SLAM, 1);
        helper.assertValueEqual(fight.loss(SparringMove.SLAM), 0f, "health lost");
        helper.assertTrue(fight.dummy.isAwake(), "still aims at them");
        fight.end();
        helper.succeed();
    }

    @GameTest(template = "room")
    public static void wallsStopTheBlows(GameTestHelper helper) {
        var fight = new Fight(helper).wake();
        fight.place(4.5, 2.6);
        for (int y = 2; y <= 3; y++) helper.setBlock(new BlockPos(4, y, 3), Blocks.STONE);
        fight.until(SparringMove.SLAM, 1);
        helper.assertValueEqual(fight.loss(SparringMove.SLAM), 0f, "health lost behind a wall");
        for (int y = 2; y <= 3; y++) helper.setBlock(new BlockPos(4, y, 3), Blocks.AIR);
        fight.until(SparringMove.SLAM, 1);
        helper.assertValueEqual(fight.loss(SparringMove.SLAM), 6f, "health lost without it");
        fight.end();
        helper.succeed();
    }

    @GameTest(template = "room")
    public static void onlyTheCrushThrows(GameTestHelper helper) {
        for (var move : SparringMove.values()) {
            var fight = new Fight(helper).wake();
            fight.until(move, firstHit(move) - 1);
            fight.place(4.5, 2.8);
            fight.hunter.player.invulnerableTime = 0;
            fight.ticks(2);
            helper.assertValueEqual(fight.hunter.stance(), move == SparringMove.CRUSH ? Stance.DOWNED : Stance.DRAWN, "after " + move);
            fight.end();
        }
        helper.succeed();
    }

    // Programs

    /** The next attacks, while the hunter stays out of the way. */
    private static List<SparringMove> moves(Fight fight, int count) {
        List<SparringMove> seen = new ArrayList<>();
        SparringMove last = fight.dummy.move();
        fight.place(4.5, -3.5);
        for (int i = 0; i < 2000 && seen.size() < count; i++) {
            fight.dummy.tick();
            if (fight.dummy.move() != last && fight.dummy.move() != null) seen.add(fight.dummy.move());
            last = fight.dummy.move();
        }
        return seen;
    }

    @GameTest(template = "room")
    public static void playsItsProgram(GameTestHelper helper) {
        for (var program : List.of(SparringProgram.CYCLE, SparringProgram.NORMAL, SparringProgram.HEAVY)) {
            var fight = new Fight(helper);
            fight.dummy.setProgram(program);
            fight.wake();
            helper.assertValueEqual(moves(fight, 6), IntStream.range(0, 6).mapToObj(program::at).toList(), "attacks of " + program);
            fight.end();
        }
        helper.succeed();
    }

    @GameTest(template = "room")
    public static void changesProgramAfterItsAttack(GameTestHelper helper) {
        var fight = new Fight(helper).wake();
        helper.assertValueEqual(moves(fight, 3).getLast(), SparringMove.SPIN, "third attack");
        fight.dummy.setProgram(SparringProgram.NORMAL);
        for (int tick = 1; tick < SparringMove.SPIN.move().ticks(); tick++) {
            fight.dummy.tick();
            helper.assertTrue(fight.dummy.move() == SparringMove.SPIN, "must finish, at " + tick);
        }
        for (int tick = 0; tick < SparringMove.REST_TICKS; tick++) {
            fight.dummy.tick();
            helper.assertTrue(fight.dummy.move() == null, "must rest, at " + tick);
        }
        helper.assertValueEqual(moves(fight, 3), SparringProgram.NORMAL.moves(), "from the beginning");
        fight.dummy.setProgram(SparringProgram.HEAVY);
        helper.assertValueEqual(moves(fight, 1), List.of(SparringMove.CRUSH), "heavy");
        fight.dummy.setProgram(SparringProgram.IDLE);
        for (int tick = 1; tick < SparringMove.CRUSH.move().ticks(); tick++) fight.dummy.tick();
        helper.assertTrue(fight.dummy.move() == SparringMove.CRUSH, "still finishing");
        fight.dummy.tick();
        fight.dummy.tick();
        helper.assertFalse(fight.dummy.isAwake(), "must sleep");
        fight.end();
        helper.succeed();
    }

    @GameTest(template = "room")
    public static void idleOnlyCounts(GameTestHelper helper) {
        var fight = new Fight(helper);
        fight.dummy.setProgram(SparringProgram.IDLE);
        fight.hunter.asks(CombatAction.PRIMARY);
        fight.hunter.asks(CombatAction.RELEASE);
        fight.ticks(20);
        helper.assertFalse(fight.dummy.isAwake(), "must sleep");
        helper.assertTrue(Math.abs(fight.dummy.series().total() - 15) < 0.01, "a cleave on the head counts " + fight.dummy.series().total());
        fight.dummy.setProgram(SparringProgram.HEAVY);
        fight.dummy.invulnerableTime = 0;
        fight.wake();
        fight.end();
        helper.succeed();
    }

    @GameTest(template = "room")
    public static void anEmptyHandChangesTheProgram(GameTestHelper helper) {
        var fight = new Fight(helper);
        var player = fight.hunter.player;
        var body = part(fight.dummy, part -> part.kind() == BodyPart.BODY);
        player.interactOn(body, InteractionHand.MAIN_HAND);
        helper.assertValueEqual(fight.dummy.program(), SparringProgram.CYCLE, "program after a click with the weapon");
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        fight.hunter.ticks(1);
        fight.hunter.actionBar();
        for (var expected : List.of(SparringProgram.IDLE, SparringProgram.NORMAL, SparringProgram.HEAVY, SparringProgram.CYCLE)) {
            player.interactOn(body, InteractionHand.MAIN_HAND);
            player.interactOn(body, InteractionHand.OFF_HAND);
            helper.assertValueEqual(fight.dummy.program(), expected, "program");
            helper.assertValueEqual(fight.hunter.actionBar(), List.of(Component.translatable("message.wyverncraft.sparring_program",
                    Component.translatable("program.wyverncraft." + expected.name().toLowerCase(Locale.ROOT)))), "message");
        }
        player.setGameMode(GameType.SPECTATOR);
        player.interactOn(body, InteractionHand.MAIN_HAND);
        helper.assertValueEqual(fight.dummy.program(), SparringProgram.CYCLE, "program after a spectator");
        fight.end();
        helper.succeed();
    }

    // Body parts

    @GameTest(template = "room")
    public static void eachPartTakesItsShare(GameTestHelper helper) {
        var fight = new Fight(helper);
        var player = fight.hunter.player;
        fight.hunter.equip(ItemStack.EMPTY);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_SWORD));
        fight.hunter.ticks(30);
        double total = 0;
        for (var kind : List.of(BodyPart.HEAD, BodyPart.BODY, BodyPart.ARM)) {
            fight.dummy.invulnerableTime = 0;
            player.resetAttackStrengthTicker();
            fight.hunter.ticks(20);
            player.attack(part(fight.dummy, part -> part.kind() == kind));
            total += 7 * switch (kind) {
                case HEAD -> 1.5;
                case BODY -> 1;
                case ARM -> 0.6;
                default -> throw new IllegalStateException("no such part");
            };
            helper.assertTrue(Math.abs(fight.dummy.series().total() - total) < 0.01, "total " + fight.dummy.series().total() + " after " + kind);
        }
        fight.dummy.invulnerableTime = 0;
        fight.hunter.ticks(20);
        player.attack(fight.dummy);
        helper.assertTrue(Math.abs(fight.dummy.series().total() - total - 7) < 0.01, "the creature itself counts as its body");
        helper.assertValueEqual(fight.dummy.series().hits(), 4, "hits");
        fight.end();
        helper.succeed();
    }

    /** Distance to the dummy, degrees to turn, attack, damage. */
    private static void swings(GameTestHelper helper, double x, double z, float yaw, CombatAction action, double damage, String what) {
        var fight = new Fight(helper);
        fight.place(x, z);
        fight.hunter.player.setYRot(yaw);
        fight.hunter.asks(action);
        if (action == CombatAction.PRIMARY) fight.hunter.asks(CombatAction.RELEASE);
        fight.hunter.ticks(20);
        helper.assertValueEqual(fight.dummy.series().hits(), 1, "hits, " + what);
        helper.assertTrue(Math.abs(fight.dummy.series().total() - damage) < 0.01, what + " took " + fight.dummy.series().total());
        fight.end();
    }

    @GameTest(template = "room")
    public static void aSwingHurtsOnlyTheFirstPartItMeets(GameTestHelper helper) {
        swings(helper, 4.5, 2.8, 0, CombatAction.PRIMARY, 15, "a cleave falls on the head");
        swings(helper, 4.5, 2.8, 0, CombatAction.SECONDARY, 4.2, "a sweep meets a weight");
        swings(helper, 3.65, 2.8, 0, CombatAction.PRIMARY, 6, "a cleave beside the head falls on a weight");
        helper.succeed();
    }

    /** The reward for whoever stays in front: guard, then strike the head that comes down. */
    @GameTest(template = "room")
    public static void headCanBeHitAfterAGuardedSlam(GameTestHelper helper) {
        var fight = new Fight(helper).wake();
        fight.until(SparringMove.SLAM, SparringMove.SLAM.move().hitsFrom() - 3);
        fight.hunter.asks(CombatAction.GUARD);
        fight.ticks(4);
        fight.hunter.asks(CombatAction.PRIMARY);
        fight.hunter.asks(CombatAction.RELEASE);
        fight.dummy.invulnerableTime = 0;
        double before = fight.dummy.series().total();
        while (fight.dummy.move() != null) fight.tick();
        helper.assertValueEqual(fight.dummy.series().total() - before, 27.0, "damage of a mountainfall on the head");
        fight.end();
        helper.succeed();
    }

    @GameTest(template = "room")
    public static void partsFollowTheDummy(GameTestHelper helper) {
        var fight = new Fight(helper).wake();
        var dummy = fight.dummy;
        for (int i = 0; i < dummy.getParts().length; i++) {
            helper.assertValueEqual(dummy.getParts()[i].getId(), dummy.getId() + i + 1, "id of a part");
            var found = helper.getLevel().getEntityOrPart(dummy.getId() + i + 1);
            helper.assertTrue(found == dummy.getParts()[i], "known to the world as " + found);
        }
        // It looks towards -z, so its right weight is on the side of +x.
        var weight = part(dummy, part -> part.kind() == BodyPart.ARM);
        var head = part(dummy, part -> part.kind() == BodyPart.HEAD);
        helper.assertTrue(weight.getX() > dummy.getX() + 0.8 && weight.getZ() < dummy.getZ() - 1, "right weight at rest");
        fight.until(SparringMove.SLAM, 22);
        helper.assertTrue(weight.getY() > dummy.getY() + 3, "raised");
        fight.until(SparringMove.SLAM, 26);
        helper.assertTrue(weight.getZ() < dummy.getZ() - 2.7 && weight.getY() < dummy.getY() + 0.1, "on the ground");
        helper.assertTrue(head.getZ() < dummy.getZ() - 1.1, "head forward");
        dummy.moveTo(dummy.getX() + 1, dummy.getY(), dummy.getZ(), 0, 0);
        dummy.tick();
        helper.assertTrue(head.getZ() > dummy.getZ() + 1.1 && Math.abs(head.getX() - dummy.getX()) < 0.5, "moved and turned with it");
        fight.end();
        helper.succeed();
    }

    @GameTest(template = "room")
    public static void dragonIsHurtOnce(GameTestHelper helper) {
        var hunter = TestHunter.drawn(helper, HUNTER);
        var dragon = new EnderDragon(EntityType.ENDER_DRAGON, helper.getLevel());
        var at = hunter.player.position().add(0, 0, 2.5);
        dragon.setPos(at);
        helper.getLevel().addFreshEntity(dragon);
        for (var part : dragon.getParts()) part.setPos(at);
        hunter.asks(CombatAction.PRIMARY);
        hunter.asks(CombatAction.RELEASE);
        hunter.ticks(20);
        float lost = dragon.getMaxHealth() - dragon.getHealth();
        dragon.discard();
        // Full damage on the head, a quarter and one more elsewhere.
        helper.assertTrue(lost == 10 || lost == 3.5f, "lost " + lost);
        hunter.succeed();
    }

    // World

    @GameTest(template = "room")
    public static void isPlacedAndPickedUp(GameTestHelper helper) {
        var hunter = new TestHunter(helper, HUNTER);
        var player = hunter.player;
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(TrainingDummies.SPARRING_ITEM.get()));
        helper.assertTrue(DummyGameTests.useItem(helper, hunter, new BlockPos(4, 1, 5)).consumesAction(), "must place");
        SparringDummy dummy = null;
        for (Entity entity : helper.getLevel().getAllEntities()) {
            if (entity instanceof SparringDummy found && found.distanceTo(player) < 5) dummy = found;
        }
        helper.assertTrue(dummy != null, "must stand there");
        helper.assertTrue(Math.abs(Mth.degreesDifference(dummy.getYRot(), 180)) < 0.01, "faces the player");
        helper.assertTrue(player.getMainHandItem().isEmpty(), "item used");
        player.setShiftKeyDown(true);
        // Players can only aim at the parts.
        player.interactOn(part(dummy, part -> part.kind() == BodyPart.BODY), InteractionHand.MAIN_HAND);
        helper.assertTrue(dummy.isRemoved(), "must be picked up");
        helper.assertTrue(player.getMainHandItem().is(TrainingDummies.SPARRING_ITEM.get()), "item");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void sleepsAfterAReload(GameTestHelper helper) {
        var fight = new Fight(helper).wake();
        fight.until(SparringMove.SLAM, 20);
        fight.dummy.setProgram(SparringProgram.HEAVY);
        var saved = new CompoundTag();
        helper.assertTrue(fight.dummy.save(saved), "must be saved");
        fight.dummy.discard();
        var again = (SparringDummy) EntityType.loadEntityRecursive(saved, helper.getLevel(), entity -> entity);
        helper.getLevel().addFreshEntity(again);
        helper.assertFalse(again.isAwake(), "must sleep");
        helper.assertValueEqual(again.program(), SparringProgram.HEAVY, "program");
        saved.putString("Program", "nonsense");
        again.discard();
        again = (SparringDummy) EntityType.loadEntityRecursive(saved, helper.getLevel(), entity -> entity);
        helper.assertValueEqual(again.program(), SparringProgram.CYCLE, "unknown program");
        helper.assertValueEqual(again.position(), helper.absoluteVec(DUMMY), "position");
        again.discard();
        fight.hunter.succeed();
    }

    @GameTest(template = "room")
    public static void newcomersLearnTheCurrentTick(GameTestHelper helper) {
        var fight = new Fight(helper);
        fight.hunter.packets();
        fight.dummy.startSeenByPlayer(fight.hunter.player);
        helper.assertValueEqual(fight.hunter.packets(), 0, "packets about a sleeping dummy");
        fight.wake().until(SparringMove.SLAM, 13);
        fight.hunter.packets();
        fight.dummy.startSeenByPlayer(fight.hunter.player);
        helper.assertValueEqual(fight.hunter.payloads(SparringChanged.class),
                List.of(new SparringChanged(fight.dummy.getId(), true, SparringMove.SLAM, 13)), "messages");
        fight.end();
        helper.succeed();
    }
}
