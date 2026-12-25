package dev.traque.probe;

import dev.traque.Traque;
import dev.traque.combat.Combat;
import dev.traque.combat.rules.CombatAction;
import dev.traque.combat.rules.CombatRules;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The braced shoulder. The hunter looks towards +z. */
@GameTestHolder(Traque.ID)
@PrefixGameTestTemplate(false)
public final class GuardGameTests {
    private static final BlockPos CENTER = new BlockPos(4, 2, 4);

    /** A blow from two blocks ahead. Returns the health lost. */
    private static float blow(TestHunter hunter, float damage) {
        var player = hunter.player;
        player.setHealth(player.getMaxHealth());
        player.invulnerableTime = 0;
        player.setDeltaMovement(Vec3.ZERO);
        var type = player.level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(DamageTypes.MOB_ATTACK);
        player.hurt(new DamageSource(type, player.position().add(0, 0, 2)), damage);
        return player.getMaxHealth() - player.getHealth();
    }

    @GameTest(template = "room")
    public static void tackleHalvesABlowAndKeepsGoing(GameTestHelper helper) {
        var hunter = TestHunter.drawn(helper, CENTER);
        double from = hunter.player.getZ();
        hunter.asks(CombatAction.PRIMARY);
        hunter.asks(CombatAction.SECONDARY);
        hunter.fight(3);
        helper.assertValueEqual(blow(hunter, 8), 4f, "health lost behind the shoulder");
        helper.assertValueEqual(hunter.player.getDeltaMovement().horizontalDistance(), 0.0, "push");
        hunter.fight(8);
        double distance = hunter.player.getZ() - from;
        helper.assertTrue(Math.abs(distance - 1.5) < 0.1, "went " + distance + " blocks");
        helper.assertFalse(CombatRules.isBraced(Combat.get(hunter.player)), "the shoulder is back");
        helper.assertValueEqual(blow(hunter, 8), 8f, "health lost afterwards");
        hunter.succeed();
    }
}
