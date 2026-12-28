package dev.wyverncraft.probe;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.armour.Armour;
import dev.wyverncraft.armour.rules.ArmourPiece;
import dev.wyverncraft.armour.rules.Jewel;
import dev.wyverncraft.armour.rules.Reinforcement;
import dev.wyverncraft.armour.rules.SkillFamily;
import dev.wyverncraft.armour.rules.SkillParameter;
import dev.wyverncraft.armour.rules.Socket;
import dev.wyverncraft.combat.Combat;
import dev.wyverncraft.combat.Rolls;
import dev.wyverncraft.combat.rules.CombatAction;
import dev.wyverncraft.combat.rules.Stamina;
import dev.wyverncraft.content.Greatswords;
import dev.wyverncraft.content.HunterArmour;
import dev.wyverncraft.damage.Weapons;
import dev.wyverncraft.damage.rules.PhysicalType;
import dev.wyverncraft.damage.rules.WeaponStats;
import dev.wyverncraft.equipment.Equipment;
import dev.wyverncraft.net.RollRefused;
import dev.wyverncraft.net.RollRequest;
import dev.wyverncraft.net.RollStarted;
import dev.wyverncraft.net.StaminaChanged;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.ItemContainerContents;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Where the skills come from, and what they do. Some skills, sets and groups are made up: see the data of the probe. */
@GameTestHolder(Wyverncraft.ID)
@PrefixGameTestTemplate(false)
public final class SkillGameTests {
    private static final BlockPos PLACE = new BlockPos(4, 2, 2);
    static final String CALM = "probe:calm", ATTACK = "wyverncraft:attack", KEEN_EYE = "wyverncraft:keen_eye",
            CONSTITUTION = "wyverncraft:constitution", REGENERATION = "wyverncraft:stamina_regeneration";

    private static ItemStack with(ItemStack stack, Map<String, Integer> skills, Socket... sockets) {
        stack.set(Armour.PIECE, new ArmourPiece(0, Map.of(), skills, Optional.empty(), List.of(), List.of(sockets)));
        return stack;
    }

    /** Any item can be made a jewel. */
    static ItemStack jewel(SkillFamily kind, int tier, String skill, int level) {
        var stack = new ItemStack(Items.EMERALD);
        stack.set(Armour.JEWEL, new Jewel(kind, tier, Map.of(skill, level)));
        return stack;
    }

    private static ItemStack fill(ItemStack stack, ItemStack... jewels) {
        stack.set(Armour.JEWELS, ItemContainerContents.fromItems(Arrays.asList(jewels)));
        return stack;
    }

    private static ItemStack member(int index, String set) {
        var stack = HunterArmour.ARMOUR.get(index).toStack();
        stack.set(Armour.PIECE, new ArmourPiece(0, Map.of(), Map.of(), Optional.of(set), List.of("probe:crest"), List.of()));
        return stack;
    }

    private static void near(GameTestHelper helper, double real, double expected, String what) {
        helper.assertTrue(Math.abs(real - expected) < 1e-3, what + ": " + real + ", not " + expected);
    }

    @GameTest(template = "room")
    public static void eachSkillNeedsTheRightItem(GameTestHelper helper) {
        var hunter = new TestHunter(helper, PLACE);
        var player = hunter.player;
        var both = Map.of(ATTACK, 1, CONSTITUTION, 1);
        ArmourGameTests.wear(player, List.of(with(HunterArmour.WAYFARER_HELMET.toStack(), both)));
        helper.assertValueEqual(Armour.worn(player).skills(), Map.of(CONSTITUTION, 1), "from a helmet");
        helper.assertValueEqual(player.getInventory().armor.get(3).get(Armour.PIECE).skills(), both, "the item keeps what is written on it");
        ArmourGameTests.undress(player);
        hunter.equip(with(TestHunter.yellow(Greatswords.HUNTERS_GREATSWORD), both));
        helper.assertValueEqual(Armour.worn(player).skills(), Map.of(ATTACK, 1), "from a weapon");
        player.getInventory().setItem(3, with(Greatswords.EMBER_GREATSWORD.toStack(), Map.of(ATTACK, 4)));
        helper.assertValueEqual(Armour.worn(player).level(ATTACK), 1, "a weapon in the inventory gives nothing");
        hunter.equip(with(TestHunter.yellow(Greatswords.TIDE_GREATSWORD), Map.of(KEEN_EYE, 2)));
        helper.assertValueEqual(Armour.worn(player).skills(), Map.of(KEEN_EYE, 2), "from another weapon, instead of the first");
        ArmourGameTests.undress(player);
        ArmourGameTests.wear(player, List.of(ArmourGameTests.talisman(Map.of(ATTACK, 1, CONSTITUTION, 1, "probe:unknown", 3))));
        helper.assertValueEqual(Armour.worn(player).skills(), both, "from a talisman");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void jewelsCountInTheirSockets(GameTestHelper helper) {
        var hunter = new TestHunter(helper, PLACE);
        var player = hunter.player;
        var armour = new Socket(SkillFamily.ARMOUR, 1);
        var breath = jewel(SkillFamily.ARMOUR, 1, CONSTITUTION, 2);
        ArmourGameTests.wear(player, List.of(fill(with(HunterArmour.WAYFARER_BELT.toStack(), Map.of(CONSTITUTION, 2), armour), breath),
                ArmourGameTests.talisman(Map.of(CONSTITUTION, 2))));
        helper.assertValueEqual(Armour.worn(player).level(CONSTITUTION), 5, "2 + 2 + 2, up to 5");
        ArmourGameTests.undress(player);
        // Written by a command: none of these fits.
        var wrong = List.of(jewel(SkillFamily.WEAPON, 1, ATTACK, 1), jewel(SkillFamily.ARMOUR, 2, CONSTITUTION, 1),
                jewel(SkillFamily.ARMOUR, 1, ATTACK, 1), new ItemStack(Items.DIRT));
        for (var jewel : wrong) {
            ArmourGameTests.wear(player, List.of(fill(with(HunterArmour.WAYFARER_BELT.toStack(), Map.of(), armour), jewel)));
            helper.assertValueEqual(Armour.worn(player).skills(), Map.of(), "from " + jewel);
        }
        ArmourGameTests.wear(player, List.of(fill(with(HunterArmour.WAYFARER_BELT.toStack(), Map.of(), armour), ItemStack.EMPTY, breath)));
        helper.assertValueEqual(Armour.worn(player).skills(), Map.of(), "from a socket that does not exist");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void setsAndGroups(GameTestHelper helper) {
        var hunter = new TestHunter(helper, PLACE);
        var player = hunter.player;
        hunter.equip(ItemStack.EMPTY);
        var first = List.of(Map.of(), Map.of(CALM, 1), Map.of(CALM, 1), Map.of(CALM, 2), Map.of(CALM, 2));
        for (int i = 0; i < 5; i++) {
            ArmourGameTests.wear(player, List.of(ArmourGameTests.piece(i, 0, Map.of(), Map.of(), "probe:tester")));
            helper.assertValueEqual(Armour.worn(player).skills(), first.get(i), "bonuses that add up, with " + (i + 1) + " pieces");
        }
        ArmourGameTests.undress(player);
        ArmourGameTests.wear(player, List.of(member(0, "probe:climber"), member(1, "probe:climber")));
        helper.assertValueEqual(Armour.worn(player).skills(), Map.of(CALM, 1), "two pieces");
        ArmourGameTests.wear(player, List.of(member(2, "probe:other")));
        helper.assertValueEqual(Armour.worn(player).skills(), Map.of(CALM, 1, CONSTITUTION, 1), "a third one of the group, from another set");
        ArmourGameTests.wear(player, List.of(member(3, "probe:climber"), member(4, "probe:climber")));
        helper.assertValueEqual(Armour.worn(player).skills(), Map.of(CALM, 2, CONSTITUTION, 1), "four pieces of the set");
        player.getInventory().armor.set(2, new ItemStack(Items.ELYTRA));
        helper.assertValueEqual(Armour.worn(player).skills(), Map.of(CALM, 1, CONSTITUTION, 1), "a piece replaced no longer counts");
        ArmourGameTests.undress(player);
        ArmourGameTests.wear(player, ArmourGameTests.all().subList(0, 5));
        helper.assertValueEqual(Armour.worn(player).skills(), Map.of(CONSTITUTION, 1, REGENERATION, 1), "our first set");
        hunter.succeed();
    }

    // What they do

    private static float loss(TestHunter hunter, GameTestHelper helper, CombatAction... actions) {
        var golem = hunter.golem(4.5, 4.5);
        for (var action : actions) hunter.asks(action);
        hunter.ticks(30);
        float loss = golem.getMaxHealth() - golem.getHealth();
        golem.discard();
        helper.assertTrue(loss > 0, "the blow must land");
        return loss;
    }

    /** A sweep on a golem takes 7 % of the raw strength. */
    @GameTest(template = "room")
    public static void attackAddsToTheBlow(GameTestHelper helper) {
        var hunter = TestHunter.drawn(helper, PLACE);
        var expected = new float[] {7, 7.2f, 7.4f, 7.5f, 7.7f, 7.9f};
        for (int level = 0; level <= 5; level++) {
            hunter.weapon().set(Armour.PIECE, new ArmourPiece(0, Map.of(), level == 0 ? Map.of() : Map.of(ATTACK, level), Optional.empty()));
            near(helper, loss(hunter, helper, CombatAction.SECONDARY), expected[level], "attack " + level);
        }
        hunter.weapon().set(Armour.PIECE, new ArmourPiece(0, Map.of(), Map.of(ATTACK, 7), Optional.empty()));
        near(helper, loss(hunter, helper, CombatAction.SECONDARY), 7.9, "an old weapon with 7 levels is worth 5");
        hunter.weapon().remove(Armour.PIECE);
        ArmourGameTests.wear(hunter.player, List.of(ArmourGameTests.piece(1, 0, Map.of(), Map.of(ATTACK, 5), null)));
        near(helper, loss(hunter, helper, CombatAction.SECONDARY), 7, "attack on a chestplate of 0.8.0");
        hunter.succeed();
    }

    /** One draw on the total: 80 of the weapon and 20 of the skill are always a critical hit, and 5 make up for -5. */
    @GameTest(template = "room")
    public static void affinityAddsUp(GameTestHelper helper) {
        var hunter = TestHunter.drawn(helper, PLACE);
        for (var affinity : List.of(80f, 100f)) {
            hunter.weapon().set(Weapons.STATS, new WeaponStats(100, PhysicalType.SEVERING, Optional.empty(), affinity));
            hunter.weapon().set(Armour.PIECE, new ArmourPiece(0, Map.of(), Map.of(KEEN_EYE, 5), Optional.empty()));
            for (int i = 0; i < 10; i++) {
                near(helper, loss(hunter, helper, CombatAction.SECONDARY), 8.8, "critical with " + affinity);
            }
        }
        hunter.weapon().set(Weapons.STATS, new WeaponStats(100, PhysicalType.SEVERING, Optional.empty(), -20));
        for (int i = 0; i < 10; i++) {
            near(helper, loss(hunter, helper, CombatAction.SECONDARY), 7, "neither critical nor feeble");
        }
        hunter.succeed();
    }

    /** One draw for the whole swing, and the edge keeps its level for all that it touches. */
    @GameTest(template = "room")
    public static void theEdgeIsSpared(GameTestHelper helper) {
        var hunter = TestHunter.drawn(helper, PLACE);
        hunter.weapon().set(Armour.PIECE, new ArmourPiece(0, Map.of(), Map.of("probe:ever_sharp", 1), Optional.empty()));
        hunter.golem(5.6, 4.2);
        for (int i = 0; i < 5; i++) {
            loss(hunter, helper, CombatAction.SECONDARY);
        }
        helper.assertValueEqual(Weapons.edgeLost(hunter.weapon()), 0, "points lost with the skill");
        hunter.weapon().remove(Armour.PIECE);
        loss(hunter, helper, CombatAction.SECONDARY);
        helper.assertValueEqual(Weapons.edgeLost(hunter.weapon()), 1, "points lost without it");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void constitutionMakesTheRollCheaper(GameTestHelper helper) {
        var hunter = new TestHunter(helper, PLACE);
        var player = hunter.player;
        for (int level = 1; level <= 5; level++) {
            ArmourGameTests.wear(player, List.of(ArmourGameTests.talisman(Map.of(CONSTITUTION, level))));
            hunter.stamina(100);
            Rolls.answer(player, new RollRequest(1, 0));
            near(helper, hunter.stamina(), 100 - 25 * (1 - 0.1 * level), "left with level " + level);
            near(helper, hunter.payloads(RollStarted.class).getFirst().state().stamina().current(), hunter.stamina(), "told to the client");
            hunter.ticks(12);
        }
        hunter.stamina(12.4f);
        Rolls.answer(player, new RollRequest(-1, 0));
        helper.assertValueEqual(hunter.payloads(RollRefused.class).size(), 1, "refused under 12.5");
        hunter.stamina(12.5f);
        Rolls.answer(player, new RollRequest(-1, 0));
        near(helper, hunter.stamina(), 0, "left");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void staminaComesBackFaster(GameTestHelper helper) {
        var hunter = new TestHunter(helper, PLACE);
        var player = hunter.player;
        var paces = new double[] {1.25, 1.375, 1.625, 1.875};
        hunter.packets();
        for (int level = 0; level <= 3; level++) {
            ArmourGameTests.undress(player);
            if (level > 0) {
                ArmourGameTests.wear(player, List.of(ArmourGameTests.talisman(Map.of(REGENERATION, level))));
            }
            hunter.stamina(100);
            hunter.ticks(1);
            // Otherwise the bar of the player would drift away from what the server counts.
            helper.assertValueEqual(hunter.payloads(StaminaChanged.class).size(), level == 0 ? 0 : 1, "told that the pace changed");
            Combat.changeStamina(player, stamina -> new Stamina(100).spend(50));
            hunter.ticks(Stamina.PAUSE_TICKS);
            near(helper, hunter.stamina(), 50, "still waiting");
            hunter.ticks(8);
            near(helper, hunter.stamina(), 50 + 8 * paces[level], "after 8 ticks with level " + level);
            hunter.packets();
        }
        hunter.succeed();
    }

    /** The total is made again whenever one of its parts changes, and only then. */
    @GameTest(template = "room")
    public static void theTotalIsKeptUntilSomethingChanges(GameTestHelper helper) {
        var hunter = new TestHunter(helper, PLACE);
        var player = hunter.player;
        ArmourGameTests.wear(player, ArmourGameTests.all());
        var totals = new ArrayList<>(List.of(Armour.worn(player)));
        helper.assertTrue(Armour.worn(player) == totals.getFirst(), "the same total");
        List<Runnable> changes = List.of(() -> Equipment.of(player).getItem(1).set(Armour.JEWELS,
                        ItemContainerContents.fromItems(List.of(jewel(SkillFamily.ARMOUR, 1, REGENERATION, 1)))),
                () -> hunter.equip(Greatswords.HUNTERS_GREATSWORD.toStack()), () -> player.getInventory().armor.set(0, ItemStack.EMPTY),
                () -> player.getInventory().armor.get(3).set(Armour.REINFORCED, new Reinforcement.State(2, 0)));
        for (var change : changes) {
            change.run();
            var now = Armour.worn(player);
            helper.assertTrue(!now.equals(totals.getLast()), "changed: " + now);
            totals.add(now);
        }
        helper.assertValueEqual(totals.getLast().defence(), 37 - 6 + 2, "defence");
        near(helper, totals.getLast().value(SkillParameter.RAW), 5, "attack of the talisman and of the weapon");
        hunter.succeed();
    }

    /** Whatever is done to an item where it is, also one that is not ours, and also when it is undone. */
    @GameTest(template = "room")
    public static void aChangeInPlaceIsNeverMissed(GameTestHelper helper) {
        var hunter = new TestHunter(helper, PLACE);
        var player = hunter.player;
        hunter.equip(ItemStack.EMPTY);
        helper.assertValueEqual(Armour.worn(player).defence(), 0, "nothing");
        var helmet = new ItemStack(Items.IRON_HELMET);
        player.getInventory().armor.set(3, helmet);
        helper.assertValueEqual(Armour.worn(player).defence(), 4, "iron helmet");
        helmet.set(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
        helper.assertValueEqual(Armour.worn(player).defence(), 0, "without its attributes");
        helmet.remove(DataComponents.ATTRIBUTE_MODIFIERS);
        helmet.set(DataComponents.ATTRIBUTE_MODIFIERS, new ItemStack(Items.IRON_HELMET).get(DataComponents.ATTRIBUTE_MODIFIERS));
        for (int defence : new int[] {9, 11, 9}) {
            helmet.set(Armour.PIECE, new ArmourPiece(defence, Map.of(), Map.of(), Optional.empty()));
            helper.assertValueEqual(Armour.worn(player).defence(), defence, "in place");
        }
        helmet.shrink(1);
        helper.assertValueEqual(Armour.worn(player).defence(), 0, "used up");
        hunter.succeed();
    }
}
