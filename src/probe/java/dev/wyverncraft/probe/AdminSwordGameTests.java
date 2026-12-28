package dev.wyverncraft.probe;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.admin.AdminSword;
import dev.wyverncraft.beast.Beasts;
import dev.wyverncraft.beast.GreatBeast;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.players.ServerOpListEntry;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.function.Consumer;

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

    /** Whatever its state, whatever kills it: it falls, then its body can be carved. */
    @GameTest(template = "room", timeoutTicks = 200)
    public static void everyBeastDiesInEveryState(GameTestHelper helper) {
        BeastSpawningGameTests.at(helper, 20000, 16800, ground -> {
            var hunter = new TestHunter(helper, new BlockPos(4, 2, 1));
            // On its territory, or it would not feel a blow.
            hunter.player.teleportTo(helper.getLevel(), ground.getX() + 0.5, ground.getY(), ground.getZ() + 6.5, 180, 0);
            var sources = helper.getLevel().damageSources();
            List<Consumer<GreatBeast<?, ?>>> ends = List.of(Entity::kill, beast -> beast.hurt(sources.source(DamageTypes.GENERIC_KILL, hunter.player), Float.MAX_VALUE),
                    beast -> beast.hurt(sources.playerAttack(hunter.player), beast.getMaxHealth() * 2));
            for (var type : List.of(Beasts.CORVALITH.get(), Beasts.BLOODCLAW.get(), Beasts.GALEVOLT.get())) {
                int states = mob(helper, type, ground).conditions().size();
                for (int state = 0; state < states; state++) {
                    for (var end : ends) {
                        GreatBeast<?, ?> beast = mob(helper, type, ground);
                        var condition = beast.conditions().get(state);
                        condition.put().run();
                        end.accept(beast);
                        String what = type + " " + condition.name() + " by " + ends.indexOf(end);
                        helper.assertTrue(beast.isDeadOrDying(), what + " has " + beast.getHealth());
                        for (int i = 0; i <= beast.species().poses().deathTicks(); i++) {
                            beast.tick();
                        }
                        helper.assertTrue(beast.isCarvable(), what + " can be carved");
                        beast.discard();
                    }
                }
                // One saved without a number for its health, when an older version killed it.
                GreatBeast<?, ?> ghost = mob(helper, type, ground);
                var saved = ghost.saveWithoutId(new CompoundTag());
                saved.putFloat("Health", Float.NaN);
                ghost.load(saved);
                helper.assertTrue(ghost.isDeadOrDying(), type + " comes back dead, " + ghost.getHealth());
                ghost.discard();
            }
            hunter.leave();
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
