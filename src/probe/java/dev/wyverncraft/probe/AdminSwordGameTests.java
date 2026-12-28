package dev.wyverncraft.probe;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.admin.AdminSword;
import dev.wyverncraft.beast.Beasts;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.players.ServerOpListEntry;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/** The sword of the operators, on the bare ground of the world. */
@GameTestHolder(Wyverncraft.ID)
@PrefixGameTestTemplate(false)
public final class AdminSwordGameTests {
    private static <T extends Mob> T mob(GameTestHelper helper, EntityType<T> type, BlockPos ground) {
        T mob = type.create(helper.getLevel());
        mob.moveTo(ground.getX() + 0.5, ground.getY(), ground.getZ() + 0.5, 0, 0);
        mob.setNoAi(true);
        helper.getLevel().addFreshEntity(mob);
        return mob;
    }

    @GameTest(template = "room", timeoutTicks = 200)
    public static void oneBlowKillsAnyCreature(GameTestHelper helper) {
        BeastSpawningGameTests.at(helper, 20000, 13600, ground -> {
            var hunter = new TestHunter(helper, new BlockPos(4, 2, 1));
            var player = hunter.player;
            var players = player.server.getPlayerList();
            // The operators that this server makes have no permission at all.
            players.getOps().add(new ServerOpListEntry(player.getGameProfile(), Commands.LEVEL_GAMEMASTERS, false));
            try {
                player.setItemInHand(InteractionHand.MAIN_HAND, AdminSword.ITEM.toStack());
                for (var type : List.of(EntityType.ZOMBIE, EntityType.COW, EntityType.WITHER, EntityType.ENDER_DRAGON,
                        Beasts.CORVALITH.get(), Beasts.BLOODCLAW.get(), Beasts.GALEVOLT.get())) {
                    Mob mob = mob(helper, type, ground);
                    mob.setInvulnerable(true);
                    Entity[] parts = mob.getParts();
                    // The last box of a beast is the tail, where blades bite least.
                    player.attack(parts == null || parts.length == 0 ? mob : parts[parts.length - 1]);
                    helper.assertTrue(mob.isDeadOrDying() || type == EntityType.ENDER_DRAGON && mob.getHealth() == 1, type + " has " + mob.getHealth());
                    helper.assertTrue(mob.getLastHurtByMob() == player || type == EntityType.ENDER_DRAGON, type + " is the kill of the player");
                    mob.discard();
                }
            } finally {
                players.deop(player.getGameProfile());
                hunter.leave();
            }
        });
    }

    @GameTest(template = "room", timeoutTicks = 200)
    public static void theSwordIsForOperators(GameTestHelper helper) {
        BeastSpawningGameTests.at(helper, 20000, 14000, ground -> {
            var hunter = new TestHunter(helper, new BlockPos(4, 2, 1));
            hunter.player.setItemInHand(InteractionHand.MAIN_HAND, AdminSword.ITEM.toStack());
            var cow = mob(helper, EntityType.COW, ground);
            hunter.player.attack(cow);
            helper.assertTrue(cow.getHealth() == cow.getMaxHealth(), "not for them");
            cow.discard();
            hunter.leave();
        });
    }
}
