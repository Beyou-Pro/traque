package dev.wyverncraft.probe;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.armour.Armour;
import dev.wyverncraft.armour.Skills;
import dev.wyverncraft.armour.rules.Condition;
import dev.wyverncraft.armour.rules.Protection;
import dev.wyverncraft.armour.rules.SkillTimers;
import dev.wyverncraft.beast.Beasts;
import dev.wyverncraft.beast.Corvalith;
import dev.wyverncraft.beast.CreaturePart;
import dev.wyverncraft.beast.rules.BeastPart;
import dev.wyverncraft.beast.rules.BodyPart;
import dev.wyverncraft.beast.rules.CorvalithBreaks;
import dev.wyverncraft.combat.Combat;
import dev.wyverncraft.combat.Rolls;
import dev.wyverncraft.combat.rules.CombatAction;
import dev.wyverncraft.combat.rules.CombatRules;
import dev.wyverncraft.combat.rules.Stamina;
import dev.wyverncraft.combat.rules.Stance;
import dev.wyverncraft.content.Greatswords;
import dev.wyverncraft.content.Jewels;
import dev.wyverncraft.content.Supplies;
import dev.wyverncraft.damage.Strike;
import dev.wyverncraft.damage.Weapons;
import dev.wyverncraft.damage.rules.Blow;
import dev.wyverncraft.damage.rules.Critical;
import dev.wyverncraft.damage.rules.Edge;
import dev.wyverncraft.damage.rules.Element;
import dev.wyverncraft.damage.rules.PhysicalType;
import dev.wyverncraft.damage.rules.Sharpness;
import dev.wyverncraft.damage.rules.WeaponStats;
import dev.wyverncraft.dummy.SparringDummy;
import dev.wyverncraft.dummy.TrainingDummies;
import dev.wyverncraft.equipment.Equipment;
import dev.wyverncraft.equipment.Place;
import dev.wyverncraft.forge.Forge;
import dev.wyverncraft.harm.HarmSource;
import dev.wyverncraft.harm.rules.HarmProfile;
import dev.wyverncraft.net.RollRequest;
import dev.wyverncraft.net.SkillTimersChanged;
import dev.wyverncraft.vitals.Recovery;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.HashSet;
import java.util.Map;
import java.util.Optional;

/** Each of our skills at its first and at its last level, on a real player, and without what it waits for. */
@GameTestHolder(Wyverncraft.ID)
@PrefixGameTestTemplate(false)
public final class EffectGameTests {
    private static final BlockPos PLACE = new BlockPos(4, 2, 2);
    private static final Blow CUT = new Blow(PhysicalType.SEVERING, 1, 1), KICK = new Blow(PhysicalType.SEVERING, 1, 0);

    private static void near(GameTestHelper helper, double real, double expected, String what) {
        helper.assertTrue(Math.abs(real - expected) < 1e-3, what + ": " + real + ", not " + expected);
    }

    /** From a talisman, instead of whatever was worn. Level 0 for nothing. */
    private static void skill(TestHunter hunter, String name, int level) {
        Equipment.of(hunter.player).set(Place.TALISMAN, level == 0 ? ItemStack.EMPTY : ArmourGameTests.talisman(Map.of("wyverncraft:" + name, level)));
    }

    /** The next number that chance gives this player is just under this one, or just above. */
    private static void luck(TestHunter hunter, double number, boolean under) {
        for (long seed = 0; ; seed++) {
            hunter.player.getRandom().setSeed(seed);
            float next = hunter.player.getRandom().nextFloat();
            if (under ? next < number && next > number - 0.01 : next >= number && next < number + 0.01) {
                hunter.player.getRandom().setSeed(seed);
                return;
            }
        }
    }

    private static Strike strike(TestHunter hunter, WeaponStats weapon, Blow blow, Entity target) {
        return Strike.of(hunter.player, weapon, Sharpness.YELLOW, blow, target, target.position());
    }

    private static WeaponStats weapon(float affinity) {
        return new WeaponStats(100, PhysicalType.SEVERING, Optional.empty(), affinity);
    }

    /** Whether this skill gives exactly this chance of a critical hit. */
    private static void affinity(GameTestHelper helper, TestHunter hunter, Entity target, int percent, String what) {
        for (boolean under : new boolean[] {true, false}) {
            if (percent == 0 && under || percent == 100 && !under) continue;
            luck(hunter, percent / 100.0, under);
            helper.assertValueEqual(strike(hunter, weapon(0), CUT, target).damage.critical(), under ? Critical.CRITICAL : Critical.NONE,
                    what + ", " + (under ? "under " : "above ") + percent);
        }
    }

    private static CreaturePart<?> part(Entity creature, BodyPart kind) {
        for (var part : creature.getParts()) {
            if (part instanceof CreaturePart<?> ours && ours.kind() == kind) return ours;
        }
        throw new IllegalStateException("no such part");
    }

    private static SparringDummy dummy(GameTestHelper helper) {
        var dummy = TrainingDummies.SPARRING.get().create(helper.getLevel());
        var at = helper.absoluteVec(new Vec3(4.5, 2, 6));
        dummy.moveTo(at.x, at.y, at.z, 180, 0);
        helper.getLevel().addFreshEntity(dummy);
        return dummy;
    }

    private static float sweep(TestHunter hunter) {
        var golem = hunter.golem(4.5, 4.5);
        hunter.asks(CombatAction.SECONDARY);
        hunter.ticks(30);
        float loss = golem.getMaxHealth() - golem.getHealth();
        golem.discard();
        return loss;
    }

    private static final class Hit extends DamageSource implements HarmSource {
        private final HarmProfile harm;

        Hit(TestHunter hunter, float impact) {
            super(hunter.player.damageSources().source(SparringDummy.BLOW).typeHolder(), hunter.player.position().add(0, 0, 2));
            harm = new HarmProfile(1, Map.of(), 0, false, HarmProfile.Blocking.ORDINARY, impact, false, true);
        }

        @Override
        public HarmProfile harm() {
            return harm;
        }
    }

    /** Health lost to this, from full health. */
    private static float hurt(TestHunter hunter, DamageSource source, float damage) {
        hunter.player.setHealth(100);
        hunter.player.invulnerableTime = 0;
        hunter.player.hurt(source, damage);
        return 100 - hunter.player.getHealth();
    }

    // The weapon

    @GameTest(template = "room")
    public static void theAffinityOfABlow(GameTestHelper helper) {
        var hunter = TestHunter.drawn(helper, PLACE);
        var dummy = dummy(helper);
        var head = part(dummy, BodyPart.HEAD);
        var arm = part(dummy, BodyPart.ARM);
        for (int[] level : new int[][] {{1, 5}, {5, 30}}) {
            skill(hunter, "weak_point", level[0]);
            affinity(helper, hunter, head, level[1], "weak point on a head of 75");
            affinity(helper, hunter, arm, 0, "weak point on an arm of 30");
        }
        for (int[] level : new int[][] {{1, 50}, {3, 100}}) {
            skill(hunter, "swift_draw", level[0]);
            affinity(helper, hunter, arm, level[1], "just drawn");
            hunter.ticks(CombatRules.FRESH_TICKS + 1);
            hunter.asks(CombatAction.SECONDARY);
            affinity(helper, hunter, arm, 0, "drawn long ago");
            hunter.ticks(40);
            Combat.tryStart(hunter.player, CombatAction.SHEATHE);
            hunter.ticks(CombatRules.SHEATHE_TICKS);
            Combat.tryStart(hunter.player, CombatAction.DRAW);
            hunter.ticks(CombatRules.DRAW_TICKS);
        }
        for (int[] level : new int[][] {{1, 10}, {3, 30}}) {
            skill(hunter, "quiet_strength", level[0]);
            affinity(helper, hunter, arm, 0, "not rested yet");
            hunter.stamina(100);
            hunter.ticks(SkillTimers.REST_TICKS);
            affinity(helper, hunter, arm, level[1], "rested");
            hunter.stamina(20);
            hunter.ticks(SkillTimers.GRACE_TICKS - 1);
            affinity(helper, hunter, arm, level[1], "39 ticks of effort");
            hunter.stamina(20);
            hunter.ticks(1);
            affinity(helper, hunter, arm, 0, "the 40th");
        }
        dummy.discard();
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void theStrengthOfABlow(GameTestHelper helper) {
        var hunter = TestHunter.drawn(helper, PLACE);
        var dummy = dummy(helper);
        var head = part(dummy, BodyPart.HEAD);
        var arm = part(dummy, BodyPart.ARM);
        for (double[] level : new double[][] {{1, 1.1}, {3, 1.3}}) {
            skill(hunter, "stubborn_blade", (int) level[0]);
            near(helper, strike(hunter, weapon(0), CUT, arm).damage.physical(), 30 * level[1], "on a hard part");
            near(helper, strike(hunter, weapon(0), KICK, arm).damage.physical(), 30, "with the foot");
            near(helper, strike(hunter, weapon(0), CUT, head).damage.physical(), 75, "on a soft part");
        }
        for (double[] level : new double[][] {{1, 1.28}, {5, 1.4}}) {
            skill(hunter, "masters_blow", (int) level[0]);
            near(helper, strike(hunter, weapon(100), CUT, head).damage.physical(), Math.round(750 * level[1]) / 10.0, "critical");
            near(helper, strike(hunter, weapon(0), CUT, head).damage.physical(), 75, "ordinary");
        }
        var fire = new WeaponStats(100, PhysicalType.SEVERING, Optional.of(new WeaponStats.Charge(Element.FIRE, 1000)), 0);
        float without = strike(hunter, fire, CUT, head).damage.elemental();
        skill(hunter, "ice_attack", 3);
        near(helper, strike(hunter, fire, CUT, head).damage.elemental(), without, "ice for a weapon of fire");
        skill(hunter, "fire_attack", 1);
        near(helper, strike(hunter, fire, CUT, head).damage.elemental(), without * 1.04, "fire I");
        skill(hunter, "fire_attack", 3);
        near(helper, strike(hunter, fire, CUT, head).damage.elemental(), Math.round(without * 12.6) / 10.0, "fire III");
        near(helper, strike(hunter, weapon(0), CUT, head).damage.elemental(), 0, "nothing for a weapon without element");
        skill(hunter, "elemental_critical", 3);
        near(helper, strike(hunter, fire, CUT, head).damage.elemental(), without, "no critical hit");
        var sure = new WeaponStats(100, PhysicalType.SEVERING, fire.element(), 100);
        near(helper, strike(hunter, sure, CUT, head).damage.elemental(), Math.round(without * 12.1) / 10.0, "critical element III");
        dummy.discard();
        hunter.succeed();
    }

    /** A sweep on a golem takes 7 % of the raw strength. */
    @GameTest(template = "room")
    public static void theStateOfTheHunterCounts(GameTestHelper helper) {
        var hunter = TestHunter.drawn(helper, PLACE);
        var player = hunter.player;
        skill(hunter, "full_health", 5);
        near(helper, sweep(hunter), 8.4, "full health");
        player.setHealth(99);
        near(helper, sweep(hunter), 7, "a scratch");
        skill(hunter, "last_breath", 5);
        player.setHealth(36);
        near(helper, sweep(hunter), 7, "36 of 100");
        player.setHealth(35);
        near(helper, sweep(hunter), 9.1, "35 of 100");
        skill(hunter, "grudge", 5);
        near(helper, sweep(hunter), 7, "no red health");
        hunter.player.invulnerableTime = 0;
        player.setHealth(90);
        player.hurt(player.damageSources().source(SparringDummy.BLOW), 40);
        helper.assertTrue(Recovery.get(player).red().amount() > 0, "red health");
        near(helper, sweep(hunter), 8.8, "with red health");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void theChainOfSwings(GameTestHelper helper) {
        var hunter = TestHunter.drawn(helper, PLACE);
        near(helper, sweep(hunter), 7, "without the skill");
        helper.assertValueEqual(Skills.timers(hunter.player), SkillTimers.NONE, "nothing to count");
        for (float[] level : new float[][] {{1, 7.4f, 7.7f}, {5, 7.4f, 8.3f}}) {
            skill(hunter, "chain", (int) level[0]);
            hunter.packets();
            for (int swing = 1; swing <= 7; swing++) {
                near(helper, sweep(hunter), swing == 1 ? 7 : swing <= 5 ? level[1] : level[2], "swing " + swing);
            }
            helper.assertValueEqual(hunter.payloads(SkillTimersChanged.class).size(), 7, "told of each swing");
            hunter.ticks(100);
            near(helper, sweep(hunter), 7, "after 5 seconds");
            hunter.ticks(100);
        }
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void answersToAPerfectGuardAndToAFall(GameTestHelper helper) {
        var hunter = TestHunter.drawn(helper, PLACE);
        var player = hunter.player;
        for (float[] level : new float[][] {{0, 0, 7}, {1, 240, 7.4f}, {3, 240, 8.1f}}) {
            skill(hunter, "riposte", (int) level[0]);
            for (boolean perfect : new boolean[] {false, true}) {
                hunter.asks(CombatAction.GUARD);
                hunter.ticks(perfect ? 1 : 10);
                near(helper, hurt(hunter, new Hit(hunter, 20), 10), 0, "guarded");
                helper.assertValueEqual(Skills.timers(player).left(Condition.RIPOSTE), perfect ? (int) level[1] : 0, "ticks, perfect: " + perfect);
                hunter.ticks(12);
                hunter.asks(CombatAction.LOWER);
            }
            hunter.ticks(1);
            near(helper, sweep(hunter), level[2], "riposte " + level[0]);
            hunter.ticks(240);
            near(helper, sweep(hunter), 7, "too late");
            hunter.stamina(100);
        }
        for (float[] level : new float[][] {{1, 600, 7.7f}, {3, 900, 8.8f}}) {
            skill(hunter, "payback", (int) level[0]);
            hurt(hunter, new Hit(hunter, 20), 10);
            helper.assertValueEqual(Skills.timers(player).left(Condition.COUNTER), 0, "still standing");
            hurt(hunter, player.damageSources().source(SparringDummy.CRUSHING), 10);
            helper.assertValueEqual(Skills.timers(player).left(Condition.COUNTER), (int) level[1], "ticks");
            hunter.ticks(CombatRules.DOWNED_TICKS);
            var at = helper.absoluteVec(PLACE.getBottomCenter());
            player.setPos(at.x, at.y, at.z);
            near(helper, sweep(hunter), level[2], "payback " + level[0]);
            hunter.ticks((int) level[1]);
            helper.assertValueEqual(Skills.timers(player), SkillTimers.NONE, "over");
        }
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void theEdgeAndTheStone(GameTestHelper helper) {
        var hunter = new TestHunter(helper, PLACE);
        var player = hunter.player;
        for (int[] level : new int[][] {{0, 60}, {1, 40}, {2, 20}}) {
            skill(hunter, "quick_sharpening", level[0]);
            var weapon = EdgeGameTests.worn(Greatswords.HUNTERS_GREATSWORD, 70);
            hunter.equip(weapon);
            player.setItemInHand(InteractionHand.MAIN_HAND, Supplies.WHETSTONE.toStack());
            hunter.ticks(1);
            player.gameMode.useItem(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND);
            hunter.ticks(level[1] - 1);
            helper.assertValueEqual(Weapons.edgeLost(weapon), 70, "one tick too early, level " + level[0]);
            hunter.ticks(1);
            helper.assertValueEqual(Weapons.edgeLost(weapon), 0, "sharp, level " + level[0]);
        }
        for (int[] level : new int[][] {{0, 0}, {1, 600}, {3, 1800}}) {
            skill(hunter, "lasting_polish", level[0]);
            var weapon = EdgeGameTests.worn(Greatswords.HUNTERS_GREATSWORD, 10);
            hunter.equip(weapon);
            hunter.ticks(1);
            player.gameMode.useItem(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND);
            hunter.ticks(60);
            helper.assertValueEqual(Skills.timers(player).left(Condition.POLISHED), Math.max(0, level[1] - 1), "ticks, one already gone, level " + level[0]);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            Combat.tryStart(player, CombatAction.DRAW);
            hunter.ticks(CombatRules.DRAW_TICKS);
            sweep(hunter);
            helper.assertValueEqual(Weapons.edgeLost(weapon), level[0] == 0 ? 1 : 0, "points lost, level " + level[0]);
            hunter.ticks(level[1]);
            int before = Weapons.edgeLost(weapon);
            sweep(hunter);
            helper.assertValueEqual(Weapons.edgeLost(weapon), before + 1, "points lost afterwards");
            Combat.tryStart(player, CombatAction.SHEATHE);
            hunter.ticks(CombatRules.SHEATHE_TICKS);
            player.setItemInHand(InteractionHand.MAIN_HAND, Supplies.WHETSTONE.toStack());
        }
        // The polish belongs to the weapon that was sharpened.
        player.gameMode.useItem(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND);
        hunter.ticks(60);
        helper.assertTrue(Skills.timers(player).left(Condition.POLISHED) > 0, "polished");
        hunter.equip(Greatswords.EMBER_GREATSWORD.toStack());
        hunter.ticks(1);
        helper.assertValueEqual(Skills.timers(player).left(Condition.POLISHED), 0, "another weapon");
        hunter.succeed();
    }

    /** The first points come above the best level that the weapon shows, then the next colour begins. */
    @GameTest(template = "room")
    public static void aLongerEdge(GameTestHelper helper) {
        var hunter = new TestHunter(helper, PLACE);
        var weapon = EdgeGameTests.worn(Greatswords.HUNTERS_GREATSWORD, 0);
        hunter.equip(weapon);
        int points = Weapons.edge(weapon).points().stream().mapToInt(Integer::intValue).sum();
        for (int level = 0; level <= 5; level++) {
            skill(hunter, "longer_edge", level);
            Edge edge = Weapons.edge(hunter.player);
            helper.assertValueEqual(edge.points().stream().mapToInt(Integer::intValue).sum(), points + 10 * level, "points at level " + level);
            helper.assertValueEqual(edge.level(0), level <= 2 ? Sharpness.GREEN : Sharpness.BLUE, "best colour at level " + level);
        }
        // Worn beyond those points: the skill neither repairs nor damages it.
        weapon.set(Weapons.EDGE_LOST, 50);
        helper.assertValueEqual(Weapons.edgeLost(hunter.player), 50, "worn with the skill");
        skill(hunter, "longer_edge", 0);
        helper.assertValueEqual(Weapons.edgeLost(weapon), 50, "worn without it");
        hunter.succeed();
    }

    // The moves

    @GameTest(template = "room")
    public static void fasterMoves(GameTestHelper helper) {
        for (int[] level : new int[][] {{0, 36}, {1, 35}, {3, 31}}) {
            var hunter = TestHunter.drawn(helper, PLACE);
            skill(hunter, "concentration", level[0]);
            hunter.asks(CombatAction.PRIMARY);
            hunter.ticks(level[1]);
            hunter.asks(CombatAction.RELEASE);
            helper.assertValueEqual(Combat.get(hunter.player).charge(), 3, "charge after " + level[1] + " ticks");
            hunter.leave();
        }
        for (int[] level : new int[][] {{0, 16}, {1, 15}, {3, 12}}) {
            var hunter = TestHunter.drawn(helper, PLACE);
            skill(hunter, "quick_sheathe", level[0]);
            Combat.tryStart(hunter.player, CombatAction.SHEATHE);
            hunter.ticks(level[1] - 1);
            helper.assertValueEqual(hunter.stance(), Stance.SHEATHING, "one tick too early");
            hunter.ticks(1);
            helper.assertValueEqual(hunter.stance(), Stance.SHEATHED, "after " + level[1]);
            hunter.leave();
        }
        for (int[] level : new int[][] {{0, 44}, {1, 38}, {3, 26}}) {
            var hunter = TestHunter.drawn(helper, PLACE);
            skill(hunter, "quick_rise", level[0]);
            hurt(hunter, hunter.player.damageSources().source(SparringDummy.CRUSHING), 10);
            hunter.ticks(level[1] - 1);
            helper.assertValueEqual(hunter.stance(), Stance.DOWNED, "one tick too early");
            hunter.ticks(1);
            helper.assertValueEqual(hunter.stance(), Stance.DRAWN, "after " + level[1]);
            hunter.leave();
        }
        helper.succeed();
    }

    @GameTest(template = "room")
    public static void rolls(GameTestHelper helper) {
        for (double[] level : new double[][] {{0, 1}, {1, 1.1}, {3, 1.4}}) {
            var hunter = new TestHunter(helper, PLACE);
            skill(hunter, "longer_roll", (int) level[0]);
            Rolls.answer(hunter.player, new RollRequest(0, 1));
            Rolls.push(hunter.player);
            near(helper, hunter.player.getDeltaMovement().z, 0.25 * level[1], "speed at level " + level[0]);
            hunter.leave();
        }
        for (int[] level : new int[][] {{0, 5}, {1, 6}, {5, 10}}) {
            var hunter = new TestHunter(helper, PLACE);
            skill(hunter, "evasion", level[0]);
            Rolls.answer(hunter.player, new RollRequest(0, 1));
            int safe = 0;
            for (int tick = 0; tick < CombatRules.ROLL_TICKS; tick++) {
                hunter.ticks(1);
                safe += hurt(hunter, hunter.player.damageSources().source(SparringDummy.BLOW), 1) == 0 ? 1 : 0;
            }
            helper.assertValueEqual(safe, level[1], "safe ticks at level " + level[0]);
            hunter.leave();
        }
        helper.succeed();
    }

    // The guard and the shoulder

    @GameTest(template = "room")
    public static void theGuard(GameTestHelper helper) {
        // Skill, level, impact, stamina paid, part that goes through.
        Object[][] cases = {{"guard", 0, 20f, 10, 0}, {"guard", 0, 45f, 25, 10}, {"guard", 0, 60f, 40, 20}, {"guard", 1, 20f, 8.5, 0},
                {"guard", 1, 55f, 21.25, 10}, {"guard", 3, 45f, 5, 0}, {"guard", 3, 60f, 12.5, 10}, {"guard", 3, 90f, 20, 20},
                {"heavy_guard", 1, 60f, 40, 18}, {"heavy_guard", 3, 60f, 40, 14}, {"heavy_guard", 3, 45f, 25, 7}, {"constitution", 5, 45f, 25, 10}};
        for (var one : cases) {
            var hunter = TestHunter.drawn(helper, PLACE);
            skill(hunter, (String) one[0], (int) one[1]);
            hunter.asks(CombatAction.GUARD);
            hunter.ticks(10);
            String what = one[0] + " " + one[1] + " against " + one[2];
            near(helper, hurt(hunter, new Hit(hunter, (float) one[2]), 100 / 1.25f), ((Number) one[4]).doubleValue() * 0.8, "health, " + what);
            near(helper, 100 - hunter.stamina(), ((Number) one[3]).doubleValue(), "stamina, " + what);
            hunter.leave();
        }
        helper.succeed();
    }

    @GameTest(template = "room")
    public static void aHeavyGuardStopsWhatNothingStops(GameTestHelper helper) {
        for (double[] level : new double[][] {{0, 1}, {1, 0.7}, {3, 0.2}}) {
            for (boolean guarding : new boolean[] {false, true}) {
                var hunter = TestHunter.drawn(helper, PLACE);
                skill(hunter, "heavy_guard", (int) level[0]);
                var holder = hunter.player.damageSources().source(DamageTypes.SONIC_BOOM).typeHolder();
                if (guarding) hunter.asks(CombatAction.GUARD);
                hunter.ticks(10);
                near(helper, hurt(hunter, new DamageSource(holder, hunter.player.position().add(0, 0, 2)), 10), guarding ? 50 * level[1] : 50,
                        "health lost at level " + level[0] + ", guarding: " + guarding);
                hunter.leave();
            }
        }
        helper.succeed();
    }

    @GameTest(template = "room")
    public static void theShoulderAndTheFeet(GameTestHelper helper) {
        for (double[] level : new double[][] {{0, 20}, {1, 16}, {3, 8}}) {
            var hunter = TestHunter.drawn(helper, PLACE);
            skill(hunter, "steel_shoulder", (int) level[0]);
            near(helper, hurt(hunter, new Hit(hunter, 20), 40), 40, "without the tackle");
            hunter.asks(CombatAction.PRIMARY);
            hunter.asks(CombatAction.SECONDARY);
            hunter.ticks(3);
            near(helper, hurt(hunter, new Hit(hunter, 20), 40), level[1], "during the tackle");
            hunter.leave();
        }
        for (double[] level : new double[][] {{0, 1}, {1, 0.5}, {3, 0}}) {
            var hunter = new TestHunter(helper, PLACE);
            skill(hunter, "firm_footing", (int) level[0]);
            hunter.player.setDeltaMovement(Vec3.ZERO);
            hunter.player.knockback(0.4, 0, 1);
            near(helper, -hunter.player.getDeltaMovement().z, 0.4 * level[1], "push at level " + level[0]);
            hunter.leave();
        }
        helper.succeed();
    }

    // The health

    @GameTest(template = "room")
    public static void armourAndLuck(GameTestHelper helper) {
        var hunter = new TestHunter(helper, PLACE);
        for (int[] level : new int[][] {{0, 0}, {1, 2}, {7, 14}}) {
            skill(hunter, "defence", level[0]);
            near(helper, hurt(hunter, new Hit(hunter, 20), 50), 50 * Protection.defence(level[1]), "defence " + level[0]);
        }
        for (double[] level : new double[][] {{1, 0.85}, {3, 0.5}}) {
            skill(hunter, "lucky_star", (int) level[0]);
            luck(hunter, 0.25, true);
            near(helper, hurt(hunter, new Hit(hunter, 20), 50), 50 * level[1], "lucky");
            luck(hunter, 0.25, false);
            near(helper, hurt(hunter, new Hit(hunter, 20), 50), 50, "not this time");
        }
        luck(hunter, 0.25, true);
        near(helper, hurt(hunter, hunter.player.damageSources().fall(), 5), 25, "a fall has no luck");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void care(GameTestHelper helper) {
        var hunter = new TestHunter(helper, PLACE);
        var player = hunter.player;
        for (double[] level : new double[][] {{0, 20}, {1, 22}, {3, 26}}) {
            skill(hunter, "recovery", (int) level[0]);
            player.setHealth(50);
            player.heal(20);
            near(helper, player.getHealth(), 50 + level[1], "healed at level " + level[0]);
        }
        for (int[] level : new int[][] {{0, 1}, {1, 2}, {3, 4}}) {
            skill(hunter, "red_recovery", level[0]);
            hurt(hunter, new Hit(hunter, 20), 40);
            float before = player.getHealth();
            hunter.ticks(60);
            near(helper, player.getHealth(), before, "the pause stays the same");
            hunter.ticks(1);
            near(helper, player.getHealth(), before + level[1], "one point at level " + level[0]);
            hunter.ticks(20);
            near(helper, player.getHealth(), before + 2 * level[1], "the next one a second later");
        }
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void poisonAndPotions(GameTestHelper helper) {
        var hunter = new TestHunter(helper, PLACE);
        var player = hunter.player;
        for (int[] level : new int[][] {{0, 200}, {1, 140}, {3, 0}}) {
            skill(hunter, "poison_resistance", level[0]);
            player.addEffect(new MobEffectInstance(MobEffects.POISON, 200));
            var felt = player.getEffect(MobEffects.POISON);
            helper.assertValueEqual(felt == null ? 0 : felt.getDuration(), level[1], "poison at level " + level[0]);
            player.addEffect(new MobEffectInstance(MobEffects.WITHER, 200));
            helper.assertValueEqual(player.getEffect(MobEffects.WITHER).getDuration(), 200, "something else");
            player.removeAllEffects();
        }
        for (int[] level : new int[][] {{0, 3600}, {1, 3960}, {3, 5400}}) {
            skill(hunter, "long_potion", level[0]);
            player.setItemInHand(InteractionHand.MAIN_HAND, PotionContents.createItemStack(Items.POTION, Potions.SWIFTNESS));
            player.gameMode.useItem(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND);
            hunter.ticks(32);
            helper.assertValueEqual(player.getEffect(MobEffects.MOVEMENT_SPEED).getDuration(), level[1], "drunk at level " + level[0]);
            player.removeAllEffects();
            player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 200));
            helper.assertValueEqual(player.getEffect(MobEffects.MOVEMENT_SPEED).getDuration(), 200, "from elsewhere");
            player.removeAllEffects();
        }
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void meals(GameTestHelper helper) {
        var hunter = new TestHunter(helper, PLACE);
        var player = hunter.player;
        for (int[] level : new int[][] {{0, 32}, {1, 27}, {3, 19}}) {
            skill(hunter, "hearty_appetite", level[0]);
            helper.assertValueEqual(new ItemStack(Items.BREAD).getUseDuration(player), level[1], "bread at level " + level[0]);
            helper.assertValueEqual(new ItemStack(Items.BOW).getUseDuration(player), 72000, "a bow");
            player.getFoodData().setFoodLevel(5);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BREAD, 2));
            player.gameMode.useItem(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND);
            hunter.ticks(level[1] - 1);
            helper.assertValueEqual(player.getMainHandItem().getCount(), 2, "one tick too early");
            hunter.ticks(1);
            helper.assertValueEqual(player.getMainHandItem().getCount(), 1, "eaten");
        }
        for (double[] level : new double[][] {{1, 0.1}, {3, 0.45}}) {
            skill(hunter, "leftovers", (int) level[0]);
            for (boolean lucky : new boolean[] {true, false}) {
                luck(hunter, level[1], lucky);
                var left = EventHooks.onItemUseFinish(player, new ItemStack(Items.BREAD, 5), 0, new ItemStack(Items.BREAD, 4));
                helper.assertValueEqual(left.getCount(), lucky ? 5 : 4, "breads left, lucky: " + lucky);
                luck(hunter, level[1], lucky);
                left = EventHooks.onItemUseFinish(player, new ItemStack(Items.ENDER_PEARL, 5), 0, new ItemStack(Items.ENDER_PEARL, 4));
                helper.assertValueEqual(left.getCount(), 4, "what is not eaten");
            }
        }
        // The bottle of a potion that is kept does not stay as well.
        luck(hunter, 0.45, true);
        var potion = PotionContents.createItemStack(Items.POTION, Potions.SWIFTNESS);
        helper.assertTrue(EventHooks.onItemUseFinish(player, potion, 0, new ItemStack(Items.GLASS_BOTTLE)).is(Items.POTION), "a potion instead of its bottle");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void hungerWaits(GameTestHelper helper) {
        for (int[] level : new int[][] {{1, 9000}, {3, 0}}) {
            var hunter = new TestHunter(helper, PLACE);
            skill(hunter, "hunger_resistance", level[0]);
            for (int tick = 0; tick < 8999; tick++) {
                Recovery.engage(hunter.player);
                hunter.ticks(1);
            }
            helper.assertValueEqual(Combat.get(hunter.player).stamina().cap(), 100f, "just before");
            Recovery.engage(hunter.player);
            hunter.ticks(1);
            helper.assertValueEqual(Combat.get(hunter.player).stamina().cap(), level[1] == 0 ? 100f : 75f, "at level " + level[0]);
            hunter.leave();
        }
        helper.succeed();
    }

    // The beasts

    @GameTest(template = "room")
    public static void partsBreakSooner(GameTestHelper helper) {
        for (int level : new int[] {0, 1, 3}) {
            var hunter = TestHunter.drawn(helper, PLACE);
            skill(hunter, "part_breaker", level);
            Corvalith beast = Beasts.CORVALITH.get().create(helper.getLevel());
            var at = helper.absoluteVec(new Vec3(4.5, 2, 6));
            beast.moveTo(at.x, at.y, at.z, 180, 0);
            helper.getLevel().addFreshEntity(beast);
            var tail = part(beast, BodyPart.TAIL);
            int blows = 0;
            float before = beast.getHealth();
            while (!beast.isTailBroken()) {
                beast.invulnerableTime = 0;
                var strike = strike(hunter, weapon(0), new Blow(PhysicalType.SEVERING, 0.1f, 1), tail);
                tail.hurt(strike, strike.damage.total());
                blows++;
            }
            near(helper, before - beast.getHealth(), 6 * blows, "the beast does not suffer more");
            helper.assertValueEqual(blows, (int) Math.ceil(CorvalithBreaks.strength(BeastPart.TAIL) / (6 * (1 + level * 0.1)) - 1e-4), "blows at level " + level);
            beast.discard();
            hunter.leave();
        }
        helper.succeed();
    }

    // Where they come from

    @GameTest(template = "room")
    public static void theForgeGivesEverySkill(GameTestHelper helper) {
        var missing = new HashSet<String>();
        for (var key : helper.getLevel().registryAccess().registryOrThrow(Armour.SKILLS).keySet()) {
            if (key.getNamespace().equals(Wyverncraft.ID)) missing.add(key.toString());
        }
        helper.assertValueEqual(missing.size(), 50, "skills");
        for (var recipe : helper.getLevel().getRecipeManager().getAllRecipesFor(Forge.RECIPES.get())) {
            var result = recipe.value().result();
            if (result.has(Armour.JEWEL)) missing.removeAll(result.get(Armour.JEWEL).skills().keySet());
            if (result.has(Armour.PIECE)) {
                missing.removeAll(result.get(Armour.PIECE).skills().keySet());
                result.get(Armour.PIECE).set().map(set -> helper.getLevel().registryAccess().registryOrThrow(Armour.SETS).get(ResourceLocation.parse(set)))
                        .ifPresent(set -> set.tiers().forEach(tier -> missing.removeAll(tier.skills().keySet())));
            }
        }
        helper.assertTrue(missing.isEmpty(), "never given: " + missing);
        for (var jewel : Jewels.JEWELS) {
            helper.assertTrue(helper.getLevel().getRecipeManager().getAllRecipesFor(Forge.RECIPES.get()).stream()
                    .anyMatch(recipe -> recipe.value().result().is(jewel)), "no recipe for " + jewel.getId());
        }
        helper.succeed();
    }

    /** What the client is told lets it anticipate the same thing. */
    @GameTest(template = "room")
    public static void theClientIsToldOnlyWhatChanges(GameTestHelper helper) {
        var hunter = new TestHunter(helper, PLACE);
        skill(hunter, "quiet_strength", 1);
        hunter.packets();
        hunter.ticks(SkillTimers.REST_TICKS + 100);
        var told = hunter.payloads(SkillTimersChanged.class);
        helper.assertValueEqual(told.size(), 1, "once when it begins");
        helper.assertTrue(told.getFirst().timers().active().contains(Condition.RESTED), "rested");
        Combat.changeStamina(hunter.player, stamina -> new Stamina(100).spend(90));
        hunter.ticks(SkillTimers.GRACE_TICKS);
        helper.assertValueEqual(hunter.payloads(SkillTimersChanged.class).size(), 1, "once when it ends");
        hunter.succeed();
    }
}
