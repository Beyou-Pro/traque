package dev.wyverncraft.probe;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.content.Greatswords;
import dev.wyverncraft.content.HunterArmour;
import dev.wyverncraft.armour.Armour;
import dev.wyverncraft.armour.Skills;
import dev.wyverncraft.armour.rules.SkillParameter;
import dev.wyverncraft.damage.Weapons;
import dev.wyverncraft.damage.rules.Element;
import dev.wyverncraft.damage.rules.PhysicalType;
import dev.wyverncraft.equipment.Rarity;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** The armour and the great sword made from a Galevolt. */
@GameTestHolder(Wyverncraft.ID)
@PrefixGameTestTemplate(false)
public final class GalevoltArmourGameTests {
    private static final BlockPos PLACE = new BlockPos(4, 2, 2);
    private static final String SET = "wyverncraft:galevolt";

    /** What is written on the real items: five pieces that fit together. */
    @GameTest(template = "room")
    public static void theGalevoltSetIsWhole(GameTestHelper helper) {
        var hunter = new TestHunter(helper, PLACE);
        hunter.equip(ItemStack.EMPTY);
        ArmourGameTests.undress(hunter.player);
        for (int i = 0; i < 5; i++) {
            var piece = HunterArmour.GALEVOLT_ARMOUR.get(i).toStack();
            helper.assertValueEqual(Rarity.of(piece), 4, "rarity");
            ArmourGameTests.wear(hunter.player, List.of(piece));
            helper.assertValueEqual(Armour.worn(hunter.player).pieces(SET), i + 1, "pieces");
        }
        var worn = Armour.worn(hunter.player);
        helper.assertValueEqual(worn.defence(), 58, "defence");
        for (var expected : Map.of(Element.FIRE, 5f, Element.WATER, -10f, Element.THUNDER, 20f, Element.ICE, -15f, Element.VOID, 0f).entrySet()) {
            helper.assertValueEqual(worn.resistance(expected.getKey()), expected.getValue(), "against " + expected.getKey());
        }
        helper.assertValueEqual(worn.level("wyverncraft:overvoltage"), 2, "bonus");
        helper.assertValueEqual(worn.skills().size(), 6, "one skill on each piece, and the bonus");
        hunter.succeed();
    }

    /** Without any other skill of a chain: the first blows count, the fifth one brings the rest, and it ends by itself. */
    @GameTest(template = "room")
    public static void theVoltageBuildsUp(GameTestHelper helper) {
        var hunter = new TestHunter(helper, PLACE);
        var player = hunter.player;
        hunter.equip(ItemStack.EMPTY);
        ArmourGameTests.undress(player);
        List<ItemStack> pieces = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            pieces.add(ArmourGameTests.piece(i, 0, Map.of(), Map.of(), SET));
        }
        ArmourGameTests.wear(player, pieces);
        bonus(helper, hunter, 0, 0, "before any blow");
        for (int i = 1; i <= 5; i++) {
            Skills.landed(player);
            bonus(helper, hunter, i < 5 ? 0 : 15, i < 5 ? 40 : 80, "after " + i);
        }
        hunter.ticks(101);
        bonus(helper, hunter, 0, 0, "five seconds later");
        hunter.succeed();
    }

    private static void bonus(GameTestHelper helper, TestHunter hunter, float affinity, float element, String when) {
        helper.assertValueEqual(Skills.value(hunter.player, SkillParameter.AFFINITY), affinity, "affinity " + when);
        helper.assertValueEqual(Skills.value(hunter.player, SkillParameter.ELEMENT), element, "element " + when);
    }

    @GameTest(template = "room")
    public static void theGalevoltGreatswordIsWhatItSays(GameTestHelper helper) {
        var sword = Greatswords.GALEVOLT_GREATSWORD.toStack();
        var stats = Weapons.stats(sword);
        helper.assertTrue(sword.is(Greatswords.FAMILY.get().items()), "one of the great swords");
        helper.assertValueEqual(Rarity.of(sword), 4, "rarity");
        helper.assertValueEqual(stats.raw(), 100f, "raw");
        helper.assertValueEqual(stats.affinity(), 0f, "affinity");
        helper.assertValueEqual(stats.type(), PhysicalType.SEVERING, "type");
        helper.assertTrue(stats.element().isPresent(), "full of lightning");
        helper.assertValueEqual(Armour.piece(sword).skills(), Map.of("wyverncraft:attack", 1, "wyverncraft:elemental_critical", 1), "skills");
        helper.succeed();
    }
}
