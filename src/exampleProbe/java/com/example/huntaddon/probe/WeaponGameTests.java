package com.example.huntaddon.probe;

import com.example.huntaddon.ExampleWeapons;
import com.example.huntaddon.HuntAddon;
import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.api.WeaponFamilies;
import dev.wyverncraft.combat.Combat;
import dev.wyverncraft.combat.rules.CombatAction;
import dev.wyverncraft.combat.rules.CombatRules;
import dev.wyverncraft.combat.rules.CombatState;
import dev.wyverncraft.combat.rules.Stance;
import dev.wyverncraft.content.Greatswords;
import dev.wyverncraft.damage.Weapons;
import dev.wyverncraft.net.AttackAnswer;
import dev.wyverncraft.net.StanceChanged;
import dev.wyverncraft.probe.TestHunter;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The maul of the addon, whose numbers are written out here, and its greatsword. The hunter looks towards +z. */
@GameTestHolder(HuntAddon.ID)
@PrefixGameTestTemplate(false)
public final class WeaponGameTests {
    private static final BlockPos CENTER = new BlockPos(4, 2, 4);

    private static TestHunter withMaul(GameTestHelper helper) {
        var hunter = new TestHunter(helper, CENTER);
        hunter.equip(TestHunter.yellow(ExampleWeapons.QUARRY_MAUL));
        hunter.ticks(1);
        helper.assertTrue(Combat.tryStart(hunter.player, CombatAction.DRAW), "the maul must be drawn");
        hunter.ticks(CombatRules.DRAW_TICKS);
        helper.assertValueEqual(hunter.stance(), Stance.DRAWN, "stance");
        hunter.packets();
        return hunter;
    }

    private static void assertLost(GameTestHelper helper, LivingEntity target, float expected, String what) {
        float lost = target.getMaxHealth() - target.getHealth();
        helper.assertTrue(Math.abs(lost - expected) < 1e-3, what + ": lost " + lost + ", not " + expected);
    }

    @GameTest(templateNamespace = Wyverncraft.ID, template = "room")
    public static void eachItemHasItsFamily(GameTestHelper helper) {
        helper.assertTrue(WeaponFamilies.of(ExampleWeapons.QUARRY_MAUL.toStack()) == ExampleWeapons.MAUL.get(), "The maul is not a maul");
        helper.assertTrue(WeaponFamilies.of(ExampleWeapons.QUARRY_GREATSWORD.toStack()) == Greatswords.FAMILY.get(), "Not a greatsword");
        helper.assertTrue(WeaponFamilies.of(Greatswords.HUNTERS_GREATSWORD.toStack()) == Greatswords.FAMILY.get(), "Ours is no longer a greatsword");
        helper.assertTrue(ExampleWeapons.QUARRY_MAUL.toStack().has(Weapons.EDGE), "The maul has no edge");
        helper.succeed();
    }

    /** 18, then 30 percent of a strength of 120, half of which is lost on a golem. */
    @GameTest(templateNamespace = Wyverncraft.ID, template = "room")
    public static void theMaulHitsWithItsOwnNumbers(GameTestHelper helper) {
        var hunter = withMaul(helper);
        var golem = hunter.golem(4.5, 6.7);
        helper.assertTrue(hunter.asks(CombatAction.PRIMARY), "must swing");
        helper.assertValueEqual(hunter.move(), "swing", "first move");
        hunter.ticks(11);
        assertLost(helper, golem, 10.8f, "after the swing");
        helper.assertFalse(hunter.asks(CombatAction.PRIMARY), "too early to follow");
        hunter.ticks(1);
        helper.assertTrue(hunter.asks(CombatAction.PRIMARY), "must follow");
        helper.assertValueEqual(hunter.move(), "slam", "second move");
        hunter.ticks(30);
        assertLost(helper, golem, 28.8f, "after the slam");
        helper.assertValueEqual(hunter.stance(), Stance.DRAWN, "in the end");
        hunter.succeed();
    }

    @GameTest(templateNamespace = Wyverncraft.ID, template = "room")
    public static void theMaulChargesUnderTheRightButton(GameTestHelper helper) {
        float[] lost = {24, 45, 72};
        for (int level = 0; level <= 2; level++) {
            var hunter = withMaul(helper);
            var golem = hunter.golem(4.5, 6.7);
            helper.assertTrue(hunter.asks(CombatAction.SECONDARY), "must wind up");
            hunter.ticks(15 * level);
            helper.assertValueEqual(Combat.get(hunter.player).chargeLevel(), level, "level of the charge");
            helper.assertTrue(hunter.asks(CombatAction.RELEASE), "must let go");
            helper.assertValueEqual(hunter.move(), "crush", "the blow");
            hunter.ticks(48);
            assertLost(helper, golem, lost[level], "charge " + level);
            golem.discard();
            hunter.leave();
        }
        helper.succeed();
    }

    /** Each request has one answer, right or wrong, and the client reads the same state as the server has. */
    @GameTest(templateNamespace = Wyverncraft.ID, template = "room")
    public static void theMaulRefusesWhatItCannotDo(GameTestHelper helper) {
        var hunter = withMaul(helper);
        for (CombatAction action : new CombatAction[] {CombatAction.GUARD, CombatAction.BOTH, CombatAction.RELEASE, CombatAction.LOWER}) {
            helper.assertFalse(hunter.asks(action), action + " with a maul");
            assertAnswered(helper, hunter, false);
        }
        helper.assertTrue(hunter.asks(CombatAction.SECONDARY), "must wind up");
        assertAnswered(helper, hunter, true);
        helper.assertFalse(hunter.asks(CombatAction.PRIMARY), "nothing leaves the charge but the crush");
        assertAnswered(helper, hunter, false);
        hunter.succeed();
    }

    private static void assertAnswered(GameTestHelper helper, TestHunter hunter, boolean accepted) {
        var answers = hunter.payloads(AttackAnswer.class);
        helper.assertValueEqual(answers.size(), 1, "answers");
        helper.assertValueEqual(answers.getFirst().accepted(), accepted, "accepted");
        CombatState state = Combat.get(hunter.player);
        var buffer = Unpooled.buffer();
        AttackAnswer.CODEC.encode(buffer, answers.getFirst());
        helper.assertValueEqual(AttackAnswer.CODEC.decode(buffer).state(), state, "state read by the client");
    }

    /** Whoever watches is told by name what the others do, even when nobody asked for it. */
    @GameTest(templateNamespace = Wyverncraft.ID, template = "room")
    public static void theMaulLeavesByItself(GameTestHelper helper) {
        var hunter = withMaul(helper);
        hunter.asks(CombatAction.SECONDARY);
        hunter.ticks(60);
        var told = hunter.payloads(StanceChanged.class);
        helper.assertValueEqual(told.size(), 1, "messages");
        helper.assertValueEqual(told.getFirst().state().move(), "crush", "the blow");
        hunter.succeed();
    }

    /** The one that lies on the ground can be replaced: nobody gets up with the moves of the other. */
    @GameTest(templateNamespace = Wyverncraft.ID, template = "room")
    public static void aWeaponOfAnotherFamilyHasToBeDrawn(GameTestHelper helper) {
        var hunter = withMaul(helper);
        Combat.store(hunter.player, CombatRules.knockDown(Combat.get(hunter.player)));
        hunter.equip(ExampleWeapons.QUARRY_GREATSWORD.toStack());
        hunter.ticks(CombatRules.DOWNED_TICKS);
        helper.assertValueEqual(hunter.stance(), Stance.SHEATHED, "stance");
        helper.assertTrue(Combat.tryStart(hunter.player, CombatAction.DRAW), "must draw");
        hunter.ticks(CombatRules.DRAW_TICKS);
        helper.assertTrue(hunter.asks(CombatAction.SECONDARY), "must sweep");
        helper.assertValueEqual(hunter.move(), "sweep", "a move of the greatsword");
        hunter.succeed();
    }
}
