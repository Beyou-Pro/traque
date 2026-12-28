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
import dev.wyverncraft.vitals.Recovery;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** The armour and the great sword made from a BloodClaw. */
@GameTestHolder(Wyverncraft.ID)
@PrefixGameTestTemplate(false)
public final class BloodClawArmourGameTests {
    private static final BlockPos PLACE = new BlockPos(4, 2, 2);
    private static final String SET = "wyverncraft:bloodclaw";

    /** What is written on the real items: five pieces that fit together. */
    @GameTest(template = "room")
    public static void theBloodClawSetIsWhole(GameTestHelper helper) {
        var hunter = new TestHunter(helper, PLACE);
        hunter.equip(ItemStack.EMPTY);
        ArmourGameTests.undress(hunter.player);
        for (int i = 0; i < 5; i++) {
            var piece = HunterArmour.BLOODCLAW_ARMOUR.get(i).toStack();
            helper.assertValueEqual(Rarity.of(piece), 3, "rarity");
            ArmourGameTests.wear(hunter.player, List.of(piece));
            helper.assertValueEqual(Armour.worn(hunter.player).pieces(SET), i + 1, "pieces");
        }
        var worn = Armour.worn(hunter.player);
        helper.assertValueEqual(worn.defence(), 53, "defence");
        for (var expected : Map.of(Element.FIRE, 15f, Element.WATER, -5f, Element.THUNDER, 0f, Element.ICE, -15f, Element.VOID, 5f).entrySet()) {
            helper.assertValueEqual(worn.resistance(expected.getKey()), expected.getValue(), "against " + expected.getKey());
        }
        helper.assertValueEqual(worn.level("wyverncraft:scarlet_fury"), 2, "bonus");
        helper.assertValueEqual(worn.skills().size(), 6, "one skill on each piece, and the bonus");
        hunter.succeed();
    }

    private static void bonus(GameTestHelper helper, TestHunter hunter, float affinity, float raw, String when) {
        helper.assertValueEqual(Skills.value(hunter.player, SkillParameter.AFFINITY), affinity, "affinity " + when);
        helper.assertValueEqual(Skills.value(hunter.player, SkillParameter.RAW), raw, "raw " + when);
    }

    /** Pieces that only count for their set: the fury lasts as long as there is red health to come back. */
    @GameTest(template = "room")
    public static void theFuryNeedsAWound(GameTestHelper helper) {
        var hunter = new TestHunter(helper, PLACE);
        var player = hunter.player;
        hunter.equip(ItemStack.EMPTY);
        ArmourGameTests.undress(player);
        List<ItemStack> pieces = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            pieces.add(ArmourGameTests.piece(i, 0, Map.of(), Map.of(), SET));
        }
        ArmourGameTests.wear(player, pieces.subList(0, 2));
        bonus(helper, hunter, 0, 0, "unhurt");
        player.invulnerableTime = 0;
        player.hurt(player.damageSources().mobAttack(hunter.golem(1.5, 1.5)), 4);
        helper.assertTrue(Recovery.get(player).red().amount() > 0, "a blow leaves red health");
        bonus(helper, hunter, 10, 0, "wounded, two pieces");
        ArmourGameTests.wear(player, pieces.subList(2, 4));
        bonus(helper, hunter, 20, 8, "wounded, four pieces");
        // Any healing takes the red health with it.
        player.heal(player.getMaxHealth());
        hunter.ticks(1);
        helper.assertValueEqual(Recovery.get(player).red().amount(), 0f, "red health once healed");
        bonus(helper, hunter, 0, 0, "healed");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void theBloodClawGreatswordIsWhatItSays(GameTestHelper helper) {
        var sword = Greatswords.BLOODCLAW_GREATSWORD.toStack();
        var stats = Weapons.stats(sword);
        helper.assertTrue(sword.is(Greatswords.FAMILY.get().items()), "one of the great swords");
        helper.assertValueEqual(Rarity.of(sword), 3, "rarity");
        helper.assertValueEqual(stats.raw(), 100f, "raw");
        helper.assertValueEqual(stats.affinity(), 15f, "affinity");
        helper.assertValueEqual(stats.type(), PhysicalType.SEVERING, "type");
        helper.assertTrue(stats.element().isEmpty(), "no element");
        helper.assertValueEqual(Armour.piece(sword).skills(), Map.of("wyverncraft:attack", 1, "wyverncraft:masters_blow", 1), "skills");
        helper.succeed();
    }
}
