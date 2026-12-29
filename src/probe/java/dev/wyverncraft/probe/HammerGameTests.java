package dev.wyverncraft.probe;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.ailment.Ailments;
import dev.wyverncraft.armour.Armour;
import dev.wyverncraft.beast.Beasts;
import dev.wyverncraft.beast.Corvalith;
import dev.wyverncraft.beast.CreaturePart;
import dev.wyverncraft.beast.GreatBeast;
import dev.wyverncraft.beast.rules.CorvalithMove;
import dev.wyverncraft.combat.Combat;
import dev.wyverncraft.combat.Swings;
import dev.wyverncraft.combat.rules.Attack;
import dev.wyverncraft.combat.rules.CombatAction;
import dev.wyverncraft.combat.rules.HammerMoves;
import dev.wyverncraft.combat.rules.Stance;
import dev.wyverncraft.content.Greatswords;
import dev.wyverncraft.content.Hammers;
import dev.wyverncraft.damage.Strike;
import dev.wyverncraft.damage.Weapons;
import dev.wyverncraft.damage.rules.PhysicalType;
import dev.wyverncraft.damage.rules.Sharpness;
import dev.wyverncraft.damage.rules.WeaponStats;
import dev.wyverncraft.equipment.Rarity;
import dev.wyverncraft.net.AttackRequest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

import static dev.wyverncraft.combat.rules.CombatAction.*;

/** The hunter stands in the middle with a hammer and looks towards +z. */
@GameTestHolder(Wyverncraft.ID)
@PrefixGameTestTemplate(false)
public final class HammerGameTests {
    private static final BlockPos CENTER = new BlockPos(4, 2, 4);
    private static final int LEVEL = 12;

    private static TestHunter armed(GameTestHelper helper, BlockPos where, String name) {
        var hunter = new TestHunter(helper, where, name);
        hunter.equip(TestHunter.yellow(Hammers.HUNTERS_HAMMER));
        Combat.tryStart(hunter.player, DRAW);
        // Long enough for the weapon not to be freshly drawn any more.
        hunter.ticks(30);
        helper.assertValueEqual(hunter.stance(), Stance.DRAWN, "stance");
        return hunter;
    }

    private static TestHunter armed(GameTestHelper helper) {
        return armed(helper, CENTER, "test-hunter");
    }

    private static Attack attack(String name) {
        return HammerMoves.MOVES.attack(name);
    }

    /** Goes to the moment when something can follow the present attack. */
    private static void finish(TestHunter hunter) {
        hunter.ticks(Combat.get(hunter.player).attack().move().cancelFrom());
    }

    private static void start(GameTestHelper helper, TestHunter hunter, CombatAction action, String attack) {
        helper.assertTrue(hunter.asks(action), action + " must start " + attack);
        helper.assertValueEqual(hunter.move(), attack, "move");
    }

    private static float lost(LivingEntity target) {
        return target.getMaxHealth() - target.getHealth();
    }

    private static void moving(GameTestHelper helper, TestHunter hunter, CombatAction action, String attack) {
        Swings.answer(hunter.player, new AttackRequest(action, hunter.player.getYRot(), true));
        helper.assertValueEqual(hunter.move(), attack, "move while walking");
    }

    private static LivingEntity tough(TestHunter hunter, double x, double z) {
        var golem = hunter.golem(x, z);
        golem.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        golem.setHealth(1000);
        return golem;
    }

    @GameTest(template = "room")
    public static void theBigBangGoesOnAsLongAsItLands(GameTestHelper helper) {
        var hunter = armed(helper);
        var golem = tough(hunter, 4.5, 6.7);
        float before = 0;
        for (String attack : List.of("big_bang_1", "big_bang_2", "big_bang_3", "big_bang_4", "big_bang_finisher")) {
            golem.moveTo(helper.absoluteVec(new Vec3(4.5, 2, 6.7)));
            float lost = lost(golem);
            start(helper, hunter, SPECIAL, attack);
            finish(hunter);
            helper.assertTrue(lost(golem) - lost > before, attack + " must hurt more than the one before");
            before = lost(golem) - lost;
        }
        start(helper, hunter, PRIMARY, "charge");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void aMissedBigBangIsTheLast(GameTestHelper helper) {
        var hunter = armed(helper);
        start(helper, hunter, SPECIAL, "big_bang_1");
        finish(hunter);
        helper.assertFalse(hunter.asks(SPECIAL), "nothing was hit");
        start(helper, hunter, PRIMARY, "charge");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void theChargeReleasesWhatItsLevelSays(GameTestHelper helper) {
        var hunter = armed(helper);
        for (var expected : List.of(List.of(0, "quick_side_blow"), List.of(1, "charged_side_blow"), List.of(2, "charged_upswing"), List.of(3, "charged_big_bang"))) {
            hunter.stamina(100);
            start(helper, hunter, PRIMARY, "charge");
            hunter.ticks((int) expected.get(0) * LEVEL + 1);
            start(helper, hunter, RELEASE, (String) expected.get(1));
            hunter.ticks(Combat.get(hunter.player).attack().move().ticks());
            helper.assertValueEqual(hunter.stance(), Stance.DRAWN, "stance after it");
        }
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void withoutStaminaTheChargeLeavesByItself(GameTestHelper helper) {
        var hunter = armed(helper);
        start(helper, hunter, PRIMARY, "charge");
        hunter.ticks(LEVEL + 2);
        hunter.stamina(1);
        hunter.packets();
        hunter.ticks(3);
        helper.assertValueEqual(hunter.move(), "charged_side_blow", "move");
        helper.assertTrue(hunter.packets() > 0, "the client must know");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void thePowerIsLostWithAWound(GameTestHelper helper) {
        var hunter = armed(helper);
        var golem = tough(hunter, 4.5, 6.7);
        start(helper, hunter, SECONDARY, "overhead_smash_1");
        hunter.ticks(attack("overhead_smash_1").move().ticks());
        float plain = lost(golem);
        start(helper, hunter, PRIMARY, "charge");
        helper.assertTrue(hunter.asks(SPECIAL), "gathers the power");
        helper.assertValueEqual(hunter.move(), "charge", "the charge goes on");
        hunter.asks(RELEASE);
        hunter.ticks(40);
        golem.setHealth(1000);
        golem.moveTo(helper.absoluteVec(new Vec3(4.5, 2, 6.7)));
        start(helper, hunter, SECONDARY, "overhead_smash_1");
        hunter.ticks(attack("overhead_smash_1").move().ticks());
        helper.assertTrue(Math.abs(lost(golem) - 1.1f * plain) < 0.01, "a powerful blow: " + lost(golem) + " for " + plain);
        hunter.player.invulnerableTime = 0;
        hunter.player.hurt(hunter.player.damageSources().generic(), 1);
        helper.assertFalse(Combat.get(hunter.player).power(), "a wound takes the power away");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void anotherWeaponStopsEverything(GameTestHelper helper) {
        var hunter = armed(helper);
        start(helper, hunter, PRIMARY, "charge");
        hunter.asks(SPECIAL);
        hunter.asks(RELEASE);
        hunter.ticks(5);
        hunter.equip(TestHunter.yellow(Greatswords.HUNTERS_GREATSWORD));
        hunter.ticks(1);
        helper.assertValueEqual(hunter.stance(), Stance.SHEATHED, "stance");
        helper.assertFalse(Combat.get(hunter.player).power(), "power");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void theSpinHurtsAtEachTurnThenEnds(GameTestHelper helper) {
        var hunter = armed(helper);
        var golem = tough(hunter, 4.5, 6);
        start(helper, hunter, PRIMARY, "charge");
        hunter.ticks(3 * LEVEL + 1);
        moving(helper, hunter, RELEASE, "spinning_bludgeon");
        hunter.ticks(attack("spinning_bludgeon").move().ticks() - 1);
        float all = lost(golem);
        hunter.ticks(1);
        helper.assertValueEqual(hunter.move(), "spinning_swing", "the weak end");
        golem.setHealth(1000);
        golem.moveTo(helper.absoluteVec(new Vec3(4.5, 2, 6)));
        hunter.ticks(10);
        // Five turns, each worth as much as the last swing.
        helper.assertTrue(Math.abs(all - 5 * lost(golem)) < 0.1, "five turns: " + all + " for " + lost(golem));
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void walkingAndTheAirChangeTheFirstBlow(GameTestHelper helper) {
        var hunter = armed(helper);
        moving(helper, hunter, SECONDARY, "side_smash");
        hunter.ticks(30);
        var high = hunter.player.position().add(0, 2, 0);
        hunter.player.moveTo(high);
        hunter.player.setOnGround(false);
        start(helper, hunter, SECONDARY, "jumping_smash");
        hunter.succeed();
    }

    /** The ground goes down by one block at each block, from the hunter on. */
    @GameTest(template = "room")
    public static void slidesOnlyDownASlope(GameTestHelper helper) {
        var hunter = armed(helper, new BlockPos(4, 2, 1), "test-hunter");
        start(helper, hunter, PRIMARY, "charge");
        helper.assertFalse(hunter.asks(SLIDE), "the floor is flat");
        for (int x = 3; x <= 5; x++) {
            for (int z = 0; z < 4; z++) {
                for (int y = 2; y < 5 - Math.max(0, z - 1); y++) {
                    helper.setBlock(new BlockPos(x, y, z), Blocks.STONE);
                }
            }
        }
        var top = helper.absoluteVec(new Vec3(4.5, 5, 1.5));
        hunter.player.moveTo(top.x, top.y, top.z, 0, 0);
        hunter.player.setOnGround(true);
        start(helper, hunter, SLIDE, "sliding_charge");
        hunter.fight(30);
        helper.assertValueEqual(hunter.move(), "charge", "the charge goes on at the foot of the slope");
        helper.assertTrue(hunter.player.getY() < top.y - 2, "must be down");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void blowsOnTheHeadStun(GameTestHelper helper) {
        var hunter = armed(helper);
        var golem = (IronGolem) tough(hunter, 4.5, 6.4);
        golem.setNoAi(false);
        int blows = 0;
        while (!Ailments.isStunned(golem) && blows < 8) {
            golem.moveTo(helper.absoluteVec(new Vec3(4.5, 2, 6.4)));
            hunter.asks(SECONDARY);
            hunter.ticks(30);
            blows++;
        }
        helper.assertValueEqual(blows, 4, "blows of 10 for a threshold of 40");
        helper.assertTrue(Ailments.isStill(golem), "does nothing");
        for (int i = 0; i < 101; i++) {
            helper.getLevel().tickNonPassenger(golem);
        }
        helper.assertFalse(Ailments.isStunned(golem), "five seconds are over");
        hunter.succeed();
    }

    /** Both add to the same gauge, and nobody waits for the other. */
    @GameTest(template = "room")
    public static void twoHuntersOnTheSameCreature(GameTestHelper helper) {
        var one = armed(helper, new BlockPos(4, 2, 1), "one");
        var two = armed(helper, new BlockPos(4, 2, 7), "two");
        two.player.setYRot(180);
        var golem = tough(one, 4.5, 4.5);
        for (int i = 0; i < 2; i++) {
            float before = lost(golem);
            start(helper, one, SECONDARY, "overhead_smash_1");
            start(helper, two, SECONDARY, "overhead_smash_1");
            for (int tick = 0; tick < 30; tick++) {
                one.ticks(1);
                two.ticks(1);
                golem.moveTo(helper.absoluteVec(new Vec3(4.5, 2, 4.5)));
            }
            helper.assertTrue(lost(golem) > before + 10, "both must hurt it: " + (lost(golem) - before));
        }
        helper.assertTrue(Ailments.isStunned(golem), "four blows on the head between them");
        two.leave();
        one.succeed();
    }

    @GameTest(template = "room")
    public static void aGreatBeastFallsAndKeepsItsTail(GameTestHelper helper) {
        var hunter = armed(helper, new BlockPos(4, 2, 1), "test-hunter");
        Corvalith beast = Beasts.CORVALITH.get().create(helper.getLevel());
        var at = helper.absoluteVec(new Vec3(4.5, 2, 6));
        beast.moveTo(at.x, at.y, at.z, 180, 0);
        helper.getLevel().addFreshEntity(beast);
        Ailments.stun(beast, 119);
        helper.assertTrue(beast.move() == null, "not yet");
        Ailments.stun(beast, 5);
        helper.assertValueEqual(beast.move(), CorvalithMove.TOPPLE, "move");
        ticks(beast, 99);
        helper.assertValueEqual(beast.move(), CorvalithMove.TOPPLE, "still on the ground");
        helper.assertTrue(beast.moveTicks(0) < 67, "goes round on the ground");
        ticks(beast, 70);
        helper.assertTrue(beast.move() != CorvalithMove.TOPPLE, "up again");
        beast.discard();
        hunter.succeed();
    }

    private static void ticks(GreatBeast<?, ?> beast, int count) {
        for (int i = 0; i < count; i++) {
            beast.tick();
        }
    }

    /** What cuts off with a blade does not with a hammer. */
    @GameTest(template = "room")
    public static void aHammerCutsNoTail(GameTestHelper helper) {
        for (boolean hammer : new boolean[] {true, false}) {
            var hunter = armed(helper, new BlockPos(4, 2, 1), hammer ? "hammer" : "sword");
            Corvalith beast = Beasts.CORVALITH.get().create(helper.getLevel());
            var at = helper.absoluteVec(new Vec3(4.5, 2, 6));
            beast.moveTo(at.x, at.y, at.z, 0, 0);
            beast.setNoAi(true);
            helper.getLevel().addFreshEntity(beast);
            beast.tick();
            var tail = beast.species().parts().stream().filter(part -> part.severed() != null).findFirst().orElseThrow();
            var stats = Weapons.stats(TestHunter.yellow(hammer ? Hammers.HUNTERS_HAMMER : Greatswords.HUNTERS_GREATSWORD));
            var blow = attack("upswing").blow(stats.type(), 0);
            for (var part : beast.getParts()) {
                if (part instanceof CreaturePart<?> ours && ours.name().equals(tail.name())) {
                    beast.invulnerableTime = 0;
                    ours.hurt(Strike.of(hunter.player, stats, Sharpness.YELLOW, blow, ours, ours.position()),
                            tail.strength() + 1);
                }
            }
            helper.assertValueEqual(beast.isBroken(tail), !hammer, "tail cut, hammer " + hammer);
            beast.discard();
            hunter.leave();
        }
        helper.succeed();
    }

    /** Each one fights, and is worth the greatsword of the same name. */
    @GameTest(template = "room")
    public static void everyHammerFightsAndIsWorthItsGreatsword(GameTestHelper helper) {
        for (var hammer : Hammers.HAMMERS) {
            String who = hammer.getId().getPath();
            var hunter = new TestHunter(helper, CENTER, "test-hunter");
            hunter.equip(hammer.toStack());
            helper.assertTrue(Combat.tryStart(hunter.player, DRAW), "draw, " + who);
            hunter.ticks(30);
            start(helper, hunter, SECONDARY, "overhead_smash_1");
            hunter.leave();

            var sword = Greatswords.GREATSWORDS.stream().filter(item -> item.getId().getPath().equals(who.replace("hammer", "greatsword"))).findFirst().orElseThrow().toStack();
            var stats = Weapons.stats(hammer.toStack());
            helper.assertValueEqual(stats.type(), PhysicalType.CRUSHING, who);
            helper.assertValueEqual(new WeaponStats(stats.raw(), PhysicalType.SEVERING, stats.element(), stats.affinity()), Weapons.stats(sword), "stats, " + who);
            helper.assertValueEqual(Weapons.edge(hammer.toStack()), Weapons.edge(sword), "edge, " + who);
            helper.assertValueEqual(hammer.toStack().get(Armour.PIECE), sword.get(Armour.PIECE), "skills and sockets, " + who);
            helper.assertValueEqual(Rarity.of(hammer.toStack()), Rarity.of(sword), "rarity, " + who);
        }
        helper.succeed();
    }
}
