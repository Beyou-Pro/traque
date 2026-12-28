package dev.wyverncraft.probe;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.armour.Armour;
import dev.wyverncraft.armour.Skills;
import dev.wyverncraft.armour.rules.Condition;
import dev.wyverncraft.armour.rules.SkillParameter;
import dev.wyverncraft.beast.rules.CorvalithMove;
import dev.wyverncraft.combat.Rolls;
import dev.wyverncraft.combat.rules.CombatRules;
import dev.wyverncraft.combat.rules.Stance;
import dev.wyverncraft.content.HunterArmour;
import dev.wyverncraft.damage.rules.Element;
import dev.wyverncraft.equipment.Rarity;
import dev.wyverncraft.net.RollRequest;
import dev.wyverncraft.probe.CorvalithGameTests.Hunt;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** The armour made from a Corvalith, and what its bonus does in a fight. */
@GameTestHolder(Wyverncraft.ID)
@PrefixGameTestTemplate(false)
public final class CorvalithArmourGameTests {
    private static final BlockPos PLACE = new BlockPos(4, 2, 2);
    private static final String SET = "wyverncraft:corvalith";

    /** Pieces that only count for their set. */
    private static List<ItemStack> pieces(int count) {
        List<ItemStack> pieces = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            pieces.add(ArmourGameTests.piece(i, 0, Map.of(), Map.of(), SET));
        }
        return pieces;
    }

    private static void near(GameTestHelper helper, double real, double expected, String what) {
        helper.assertTrue(Math.abs(real - expected) < 1e-3, what + ": " + real + ", not " + expected);
    }

    /** What is written on the real items: five pieces that fit together. */
    @GameTest(template = "room")
    public static void theSetIsWhole(GameTestHelper helper) {
        var hunter = new TestHunter(helper, PLACE);
        hunter.equip(ItemStack.EMPTY);
        ArmourGameTests.undress(hunter.player);
        for (int i = 0; i < 5; i++) {
            var piece = HunterArmour.CORVALITH_ARMOUR.get(i).toStack();
            helper.assertValueEqual(Rarity.of(piece), 2, "rarity");
            ArmourGameTests.wear(hunter.player, List.of(piece));
            helper.assertValueEqual(Armour.worn(hunter.player).pieces(SET), i + 1, "pieces");
        }
        var worn = Armour.worn(hunter.player);
        helper.assertValueEqual(worn.defence(), 48, "defence");
        helper.assertValueEqual(worn.resistance(Element.VOID), 15f, "against the void");
        helper.assertValueEqual(worn.resistance(Element.THUNDER), -15f, "against thunder");
        helper.assertValueEqual(worn.level("wyverncraft:slipstream"), 2, "bonus");
        helper.assertValueEqual(worn.skills().size(), 6, "one skill on each piece, and the bonus");
        hunter.succeed();
    }

    // Rolling through a blow

    private static void roll(TestHunter hunter) {
        Rolls.answer(hunter.player, new RollRequest(1, 0));
    }

    /** The beast kicks, the hunter rolls on the spot just before. Returns the stamina that came back. */
    private static float dodge(Hunt hunt) {
        var hunter = hunt.hunter;
        int hits = CorvalithMove.KICK.move().hitsFrom();
        hunt.beast.begin(CorvalithMove.KICK);
        for (int i = 0; i < hits - CombatRules.ROLL_SAFE_FROM - 2; i++) hunt.beast.tick();
        hunter.stamina(100);
        roll(hunter);
        hunt.helper.assertValueEqual(hunter.stance(), Stance.ROLLING, "stance");
        float left = hunter.stamina();
        // Where it stands, or the longer pieces would change the test.
        for (int i = 0; i < CombatRules.ROLL_SAFE_FROM + 4; i++) {
            hunter.ticks(1);
            hunt.beast.tick();
        }
        hunt.helper.assertValueEqual(hunt.loss(), 0f, "health lost");
        return hunter.stamina() - left;
    }

    @GameTest(template = "room")
    public static void rollingThroughABlowGivesStaminaBack(GameTestHelper helper) {
        for (int count = 0; count <= 5; count++) {
            var hunt = new Hunt(helper, 2.5);
            var player = hunt.hunter.player;
            String with = count + " pieces";
            ArmourGameTests.wear(player, pieces(count));
            hunt.hunter.packets();
            float back = dodge(hunt);
            helper.assertValueEqual(back, count >= 2 ? 10f : 0f, "stamina with " + with);
            helper.assertValueEqual(Skills.now(player).contains(Condition.DODGE), count >= 2, "mark with " + with);
            near(helper, Skills.value(player, SkillParameter.AFFINITY), count >= 4 ? 15 : 0, "affinity with " + with);
            hunt.beast.discard();
            hunt.hunter.leave();
        }
        helper.succeed();
    }

    /** The kick reaches the hunter for several ticks, but it is one attack. The next one comes too early. */
    @GameTest(template = "room")
    public static void oneDodgeForEachAttackAndEachFiveSeconds(GameTestHelper helper) {
        var hunt = new Hunt(helper, 2.5);
        var hunter = hunt.hunter;
        ArmourGameTests.wear(hunter.player, pieces(4));
        hunter.packets();
        helper.assertValueEqual(dodge(hunt), 10f, "stamina");
        helper.assertValueEqual(Skills.timers(hunter.player).recharge(), 100 - (CombatRules.ROLL_SAFE_FROM + 4) + dodgedAfter(hunter), "ticks to wait");
        hunter.ticks(40);
        helper.assertValueEqual(dodge(hunt), 0f, "too early");
        hunter.ticks(100);
        helper.assertValueEqual(Skills.timers(hunter.player).recharge(), 0, "ready again");
        helper.assertTrue(Skills.now(hunter.player).contains(Condition.DODGE) == Skills.timers(hunter.player).left(Condition.DODGE) > 0, "mark");
        helper.assertValueEqual(dodge(hunt), 10f, "five seconds later");
        hunt.end();
    }

    /** Ticks played before the blow came, from what is left of its eight seconds. */
    private static int dodgedAfter(TestHunter hunter) {
        return CombatRules.ROLL_SAFE_FROM + 4 - (160 - Skills.timers(hunter.player).left(Condition.DODGE));
    }

    /** An arrow or a zombie counts, a fall or a blow while lying down does not, and neither does the first blow that hurts. */
    @GameTest(template = "room")
    public static void whatCountsAsAnAttack(GameTestHelper helper) {
        var hunter = TestHunter.drawn(helper, PLACE);
        var player = hunter.player;
        ArmourGameTests.wear(player, pieces(2));
        var zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new Vec3(4.5, 2, 6));
        DamageSource bite = player.damageSources().mobAttack(zombie), fall = player.damageSources().fall(),
                fire = new DamageSource(player.damageSources().source(DamageTypes.ON_FIRE).typeHolder());
        player.hurt(bite, 1);
        helper.assertFalse(Skills.now(player).contains(Condition.DODGE), "hurt");
        player.setHealth(player.getMaxHealth());
        roll(hunter);
        hunter.ticks(CombatRules.ROLL_SAFE_FROM);
        player.hurt(fall, 5);
        player.hurt(fire, 5);
        helper.assertFalse(Skills.now(player).contains(Condition.DODGE), "nobody attacked");
        player.hurt(bite, 1);
        helper.assertTrue(Skills.now(player).contains(Condition.DODGE), "a bite avoided");
        helper.assertValueEqual(player.getHealth(), player.getMaxHealth(), "health");
        helper.assertValueEqual(hunter.sounds(SoundEvents.BREEZE_SLIDE), 1, "a discreet sound");
        zombie.discard();
        hunter.succeed();
    }
}
