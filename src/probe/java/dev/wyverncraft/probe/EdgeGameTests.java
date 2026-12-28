package dev.wyverncraft.probe;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.armour.Armour;
import dev.wyverncraft.combat.Combat;
import dev.wyverncraft.combat.rules.CombatAction;
import dev.wyverncraft.combat.rules.CombatRules;
import dev.wyverncraft.combat.rules.Stance;
import dev.wyverncraft.content.Greatswords;
import dev.wyverncraft.damage.Weapons;
import dev.wyverncraft.damage.rules.Edge;
import dev.wyverncraft.damage.rules.PhysicalType;
import dev.wyverncraft.damage.rules.Sharpness;
import dev.wyverncraft.damage.rules.WeaponStats;
import dev.wyverncraft.dummy.TrainingDummies;
import dev.wyverncraft.net.StanceChanged;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Real edges: what they change, and how they wear. */
@GameTestHolder(Wyverncraft.ID)
@PrefixGameTestTemplate(false)
public final class EdgeGameTests {
    private static final BlockPos PLACE = new BlockPos(4, 2, 2);

    /** With a real edge that already lost this many points. */
    private static TestHunter drawn(GameTestHelper helper, DeferredItem<Item> weapon, int lost) {
        var hunter = new TestHunter(helper, PLACE);
        hunter.equip(worn(weapon, lost));
        hunter.ticks(1);
        Combat.tryStart(hunter.player, CombatAction.DRAW);
        hunter.ticks(CombatRules.DRAW_TICKS);
        helper.assertValueEqual(hunter.stance(), Stance.DRAWN, "stance");
        hunter.packets();
        return hunter;
    }

    static ItemStack worn(DeferredItem<Item> weapon, int lost) {
        var stack = weapon.toStack();
        // Without what the skills change.
        stack.remove(Armour.PIECE);
        stack.set(Weapons.EDGE_LOST, lost);
        return stack;
    }

    private static int lost(TestHunter hunter) {
        return Weapons.edgeLost(hunter.weapon());
    }

    /** What one attack takes from this creature. */
    private static float loss(TestHunter hunter, LivingEntity target, CombatAction... actions) {
        target.setHealth(target.getMaxHealth());
        for (var action : actions) hunter.asks(action);
        hunter.ticks(30);
        return target.getMaxHealth() - target.getHealth();
    }

    private static void near(GameTestHelper helper, double real, double expected, String what) {
        helper.assertTrue(Math.abs(real - expected) < 0.01, what + ": " + real + ", not " + expected);
    }

    /** Sweeps on a golem: 7 physical with raw 100, 6.3 with raw 90, and 2.43 of fire. */
    @GameTest(template = "room")
    public static void eachLevelChangesTheBlade(GameTestHelper helper) {
        var hunter = drawn(helper, Greatswords.HUNTERS_GREATSWORD, 0);
        var golem = hunter.golem(4.5, 4.5);
        for (var level : Map.of(0, 7.4, 50, 7.0, 90, 5.3, 120, 3.5, 150, 3.5).entrySet()) {
            hunter.weapon().set(Weapons.EDGE_LOST, level.getKey());
            near(helper, loss(hunter, golem, CombatAction.SECONDARY), level.getValue(), level.getKey() + " points lost");
        }
        near(helper, loss(hunter, golem, CombatAction.PRIMARY, CombatAction.SECONDARY), 5, "the shoulder does not care");
        hunter.leave();
        hunter = drawn(helper, Greatswords.EMBER_GREATSWORD, 0);
        helper.assertValueEqual(sharpness(hunter), Sharpness.BLUE, "ember");
        near(helper, loss(hunter, golem, CombatAction.SECONDARY), 7.6 + 2.6, "ember, blue");
        hunter.leave();
        hunter = drawn(helper, Greatswords.KEEN_GREATSWORD, 0);
        helper.assertValueEqual(sharpness(hunter), Sharpness.WHITE, "keen");
        hunter.weapon().set(Weapons.STATS, new WeaponStats(90, PhysicalType.SEVERING, Optional.empty(), 0));
        near(helper, loss(hunter, golem, CombatAction.SECONDARY), 8.3, "keen, white");
        hunter.succeed();
    }

    /** The blade reaches both golems on different ticks: both are cut by the edge as it was, and it is worn once. */
    @GameTest(template = "room")
    public static void aBlowWearsOnceForAll(GameTestHelper helper) {
        var hunter = drawn(helper, Greatswords.HUNTERS_GREATSWORD, 49);
        var left = hunter.golem(5.6, 4.2);
        var right = hunter.golem(3.4, 4.2);
        hunter.asks(CombatAction.SECONDARY);
        boolean apart = false;
        for (int i = 0; i < 30; i++) {
            hunter.ticks(1);
            apart |= left.getHealth() < 100 != right.getHealth() < 100;
        }
        helper.assertTrue(apart, "must be reached one after the other");
        near(helper, 100 - left.getHealth(), 7.4, "left");
        near(helper, 100 - right.getHealth(), 7.4, "right");
        helper.assertValueEqual(lost(hunter), 50, "points lost");
        helper.assertValueEqual(hunter.sounds(SoundEvents.CHAIN_BREAK), 1, "a level was lost");
        near(helper, loss(hunter, left, CombatAction.SECONDARY), 7, "the next blow");
        helper.assertValueEqual(hunter.sounds(SoundEvents.CHAIN_BREAK), 0, "no level was lost");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void onlyTheBladeThatHurtsWears(GameTestHelper helper) {
        var hunter = drawn(helper, Greatswords.HUNTERS_GREATSWORD, 0);
        hunter.asks(CombatAction.SECONDARY);
        hunter.ticks(30);
        helper.assertValueEqual(lost(hunter), 0, "after a miss");
        var golem = hunter.golem(4.5, 4.2);
        near(helper, loss(hunter, golem, CombatAction.PRIMARY, CombatAction.SECONDARY), 5, "tackle");
        near(helper, loss(hunter, golem, CombatAction.GUARD, CombatAction.PRIMARY), 2, "kick");
        helper.assertValueEqual(lost(hunter), 0, "after a tackle and a kick");
        hunter.asks(CombatAction.LOWER);
        hunter.ticks(5);
        golem.setInvulnerable(true);
        near(helper, loss(hunter, golem, CombatAction.SECONDARY), 0, "invulnerable");
        helper.assertValueEqual(lost(hunter), 0, "after a blow that did nothing");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void hardPartsWearTwice(GameTestHelper helper) {
        var hunter = drawn(helper, Greatswords.HUNTERS_GREATSWORD, 0);
        var at = helper.absoluteVec(new Vec3(4.5, 2, 2.8));
        hunter.player.setPos(at.x, at.y, at.z);
        var dummy = TrainingDummies.SPARRING.get().create(helper.getLevel());
        var there = helper.absoluteVec(new Vec3(4.5, 2, 5));
        dummy.moveTo(there.x, there.y, there.z, 180, 0);
        helper.getLevel().addFreshEntity(dummy);
        hunter.asks(CombatAction.SECONDARY);
        hunter.ticks(30);
        near(helper, dummy.series().total(), 4.4, "a sweep on a weight");
        helper.assertValueEqual(lost(hunter), 2, "points lost");
        dummy.discard();
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void neverWorseThanRed(GameTestHelper helper) {
        var hunter = drawn(helper, Greatswords.HUNTERS_GREATSWORD, 149);
        var golem = hunter.golem(4.5, 4.5);
        for (int i = 0; i < 2; i++) {
            near(helper, loss(hunter, golem, CombatAction.SECONDARY), 3.5, "red");
            helper.assertValueEqual(lost(hunter), 150, "points lost");
        }
        helper.assertValueEqual(hunter.sounds(SoundEvents.CHAIN_BREAK), 0, "nothing more to lose");
        hunter.succeed();
    }

    /** Wear changes the weapon, and nothing else. */
    @GameTest(template = "room")
    public static void wearDoesNotInterrupt(GameTestHelper helper) {
        var hunter = drawn(helper, Greatswords.HUNTERS_GREATSWORD, 0);
        var golem = hunter.golem(4.5, 4.5);
        var before = hunter.weapon().copy();
        hunter.asks(CombatAction.SECONDARY);
        while (golem.getHealth() == 100 && hunter.stance() == Stance.SWEEPING) hunter.ticks(1);
        hunter.ticks(2);
        helper.assertValueEqual(lost(hunter), 1, "points lost");
        helper.assertValueEqual(hunter.stance(), Stance.SWEEPING, "stance");
        helper.assertValueEqual(hunter.payloads(StanceChanged.class).size(), 0, "changes of stance");
        var now = hunter.weapon();
        helper.assertFalse(now.getItem().shouldCauseReequipAnimation(before, now, false), "the hand must not move");
        helper.assertTrue(now.getItem().shouldCauseReequipAnimation(before, now, true), "another slot");
        helper.assertTrue(now.getItem().shouldCauseReequipAnimation(Greatswords.EMBER_GREATSWORD.toStack(), now, false), "another weapon");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void onlyTheWeaponThatHitWears(GameTestHelper helper) {
        var hunter = drawn(helper, Greatswords.HUNTERS_GREATSWORD, 0);
        var golem = hunter.golem(4.5, 4.5);
        var first = hunter.weapon();
        hunter.asks(CombatAction.SECONDARY);
        while (golem.getHealth() == 100 && hunter.stance() == Stance.SWEEPING) hunter.ticks(1);
        var second = Greatswords.HUNTERS_GREATSWORD.toStack();
        hunter.equip(second);
        hunter.ticks(30);
        helper.assertValueEqual(Weapons.edgeLost(first), 1, "the one that hit");
        helper.assertValueEqual(Weapons.edgeLost(second), 0, "the one that came after");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void edgesAreSavedAndChecked(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        var saved = worn(Greatswords.EMBER_GREATSWORD, 33);
        saved.set(Weapons.EDGE, new Edge(List.of(1, 2, 3)));
        helper.assertTrue(ItemStack.matches(saved, ItemStack.parse(registries, saved.save(registries)).orElseThrow()), "must be saved");
        var hunter = drawn(helper, Greatswords.HUNTERS_GREATSWORD, 0);
        String replace = "item replace entity @s weapon.mainhand with wyverncraft:hunters_greatsword";
        hunter.command(replace + "[wyverncraft:edge=[10,0,20],wyverncraft:edge_lost=-7]");
        var edge = new Edge(List.of(10, 0, 20));
        helper.assertValueEqual(Weapons.edge(hunter.weapon()), edge, "edge");
        helper.assertValueEqual(lost(hunter), 0, "negative loss");
        for (String wrong : List.of("[]", "[0,0]", "[-1,5]", "[1,1,1,1,1,1,1]", "[2147483647,2147483647]", "5", "[\"a\"]")) {
            hunter.command(replace + "[wyverncraft:edge=" + wrong + "]");
            helper.assertValueEqual(Weapons.edge(hunter.weapon()), edge, "after " + wrong);
        }
        Combat.tryStart(hunter.player, CombatAction.DRAW);
        hunter.command(replace + "[wyverncraft:edge=[10,0,20],wyverncraft:edge_lost=999]");
        helper.assertValueEqual(lost(hunter), 30, "too much loss");
        helper.assertValueEqual(sharpness(hunter), Sharpness.RED, "sharpness");
        hunter.succeed();
    }

    private static Sharpness sharpness(TestHunter hunter) {
        return Weapons.edge(hunter.player).level(Weapons.edgeLost(hunter.player));
    }
}
