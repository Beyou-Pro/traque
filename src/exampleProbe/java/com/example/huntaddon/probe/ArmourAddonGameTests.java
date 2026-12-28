package com.example.huntaddon.probe;

import com.example.huntaddon.ExampleArmour;
import com.example.huntaddon.HuntAddon;
import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.api.ModFiles;
import dev.wyverncraft.armour.Armour;
import dev.wyverncraft.armour.Skills;
import dev.wyverncraft.damage.rules.Element;
import dev.wyverncraft.equipment.Rarity;
import dev.wyverncraft.probe.ArmourGameTests;
import dev.wyverncraft.probe.TestHunter;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** The armour of the example, as a hunter feels it. */
@GameTestHolder(HuntAddon.ID)
@PrefixGameTestTemplate(false)
public final class ArmourAddonGameTests {
    private static final BlockPos PLACE = new BlockPos(4, 2, 2);
    private static final String BRAMBLE = "huntaddon:bramble";

    private static List<ItemStack> set() {
        return ExampleArmour.SET.all().stream().map(DeferredItem::toStack).toList();
    }

    private static void near(GameTestHelper helper, double found, double expected, String what) {
        helper.assertTrue(Math.abs(found - expected) < 1e-3, what + ": " + found + " instead of " + expected);
    }

    @GameTest(templateNamespace = Wyverncraft.ID, template = "room")
    public static void theSetIsWorthWhatItSays(GameTestHelper helper) {
        var hunter = new TestHunter(helper, PLACE);
        ArmourGameTests.wear(hunter.player, set());
        var worn = Armour.worn(hunter.player);
        helper.assertValueEqual(worn.defence(), 8 + 12 + 7 + 9 + 7, "defence");
        near(helper, worn.resistance(Element.FIRE), -20, "fire");
        near(helper, worn.resistance(Element.WATER), 10, "water");
        helper.assertValueEqual(worn.pieces(BRAMBLE), 5, "pieces, with the belt");
        helper.assertValueEqual(worn.level(BRAMBLE), 2, "one of the chestplate and one of the set");
        var chestplate = ExampleArmour.SET.chestplate().toStack();
        helper.assertValueEqual(Rarity.of(chestplate), 3, "rarity");
        helper.assertValueEqual(chestplate.get(Armour.REINFORCEMENT).highest(), 2, "reinforcement");
        hunter.succeed();
    }

    /** The effect that the addon adds, with and without the condition that it adds. */
    @GameTest(templateNamespace = Wyverncraft.ID, template = "room")
    public static void whoeverHitsTheHunterIsHurt(GameTestHelper helper) {
        var hunter = new TestHunter(helper, PLACE);
        var player = hunter.player;
        near(helper, thorns(hunter), 0, "without the skill");
        var chestplate = ExampleArmour.SET.chestplate().toStack();
        ArmourGameTests.wear(player, List.of(chestplate));
        near(helper, thorns(hunter), 3, "level 1");
        ExampleArmour.TEA.toStack().finishUsingItem(player.level(), player);
        near(helper, thorns(hunter), 3 + 2, "level 1 after the tea");
        chestplate.set(Armour.JEWELS, ItemContainerContents.fromItems(List.of(ExampleArmour.JEWEL.toStack())));
        near(helper, thorns(hunter), 6 + 4, "level 2 after the tea");
        hunter.ticks(20 * 20);
        near(helper, Skills.value(player, ExampleArmour.THORNS), 6, "once the tea is over");
        ArmourGameTests.undress(player);
        ArmourGameTests.wear(player, List.of(ExampleArmour.TALISMAN.toStack()));
        near(helper, thorns(hunter), 3, "with the talisman");
        hunter.succeed();
    }

    /** What a golem that hits this hunter loses. */
    private static float thorns(TestHunter hunter) {
        var golem = hunter.golem(4, 4);
        hunter.player.setHealth(hunter.player.getMaxHealth());
        hunter.player.invulnerableTime = 0;
        hunter.player.hurt(golem.damageSources().mobAttack(golem), 1);
        float lost = golem.getMaxHealth() - golem.getHealth();
        golem.discard();
        return lost;
    }

    /** Read from the jar of the addon, with every bone that the pieces look for. */
    @GameTest(templateNamespace = Wyverncraft.ID, template = "room")
    public static void theShapeOfTheSetIsFound(GameTestHelper helper) {
        var bones = new HashSet<String>();
        ModFiles.geometry(HuntAddon.id("armour/bramble")).getAsJsonArray("bones").forEach(bone -> bones.add(bone.getAsJsonObject().get("name").getAsString()));
        helper.assertTrue(bones.containsAll(Set.of("helmet_head", "chest_body", "chest_right_arm", "chest_left_arm", "belt_body", "leggings_right_leg",
                "leggings_left_leg", "boots_right_leg", "boots_left_leg")), "bones: " + bones);
        helper.succeed();
    }
}
