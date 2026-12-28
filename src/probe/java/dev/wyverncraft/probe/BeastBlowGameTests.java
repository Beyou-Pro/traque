package dev.wyverncraft.probe;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.beast.Beasts;
import dev.wyverncraft.beast.GreatBeast;
import dev.wyverncraft.beast.rules.BeastAction;
import dev.wyverncraft.beast.rules.BloodClawMove;
import dev.wyverncraft.beast.rules.CorvalithMove;
import dev.wyverncraft.beast.rules.GalevoltMove;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/** The great beasts hurt all that lives around them, on the bare ground of the world. */
@GameTestHolder(Wyverncraft.ID)
@PrefixGameTestTemplate(false)
public final class BeastBlowGameTests {
    /** In front of a beast that looks south. */
    private static <T extends Mob> T mob(GameTestHelper helper, EntityType<T> type, BlockPos ground, double aside, double ahead) {
        T mob = type.create(helper.getLevel());
        mob.moveTo(ground.getX() + 0.5 + aside, ground.getY(), ground.getZ() + 0.5 + ahead, 0, 0);
        mob.setNoAi(true);
        helper.getLevel().addFreshEntity(mob);
        return mob;
    }

    private static <M extends BeastAction> void strikes(GameTestHelper helper, BlockPos ground, EntityType<? extends GreatBeast<M, ?>> type, M move) {
        GreatBeast<M, ?> beast = mob(helper, type, ground, 0, 0);
        beast.setNoAi(false);
        List<LivingEntity> others = List.of(mob(helper, EntityType.COW, ground, 0, 3.5), mob(helper, EntityType.VILLAGER, ground, -0.8, 3.5),
                mob(helper, EntityType.ZOMBIE, ground, 0.8, 3.5), mob(helper, Beasts.BLOODCLAW.get(), ground, 0, 4));
        LivingEntity far = mob(helper, EntityType.COW, ground, 0, 25);
        beast.direct(true, false, beast.species().moves().indexOf(move));
        for (int i = 0; i < move.move().ticks(); i++) {
            beast.tickCount++;
            beast.setOldPosAndRot();
            beast.tick();
        }
        for (LivingEntity one : others) {
            helper.assertTrue(one.getHealth() < one.getMaxHealth(), type + " must hurt " + one.getType());
            one.discard();
        }
        helper.assertTrue(far.getHealth() == far.getMaxHealth(), "too far");
        helper.assertTrue(beast.getHealth() == beast.getMaxHealth(), "it never hurts itself");
        far.discard();
        beast.discard();
    }

    @GameTest(template = "room", timeoutTicks = 200)
    public static void beastsHurtEverythingThatLives(GameTestHelper helper) {
        BeastSpawningGameTests.at(helper, 20000, 15600, ground -> {
            strikes(helper, ground, Beasts.CORVALITH.get(), CorvalithMove.KICK);
            strikes(helper, ground, Beasts.BLOODCLAW.get(), BloodClawMove.SLASH);
            strikes(helper, ground, Beasts.GALEVOLT.get(), GalevoltMove.DISCHARGE);
        });
    }
}
