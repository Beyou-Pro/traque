package dev.wyverncraft.probe;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.api.WeaponFamilies;
import dev.wyverncraft.beast.rules.SparringMove;
import dev.wyverncraft.beast.rules.SparringProgram;
import dev.wyverncraft.combat.Combat;
import dev.wyverncraft.combat.rules.Stance;
import dev.wyverncraft.content.Greatswords;
import dev.wyverncraft.content.Supplies;
import dev.wyverncraft.damage.Weapons;
import dev.wyverncraft.dummy.SparringDummy;
import dev.wyverncraft.dummy.TrainingDummies;
import dev.wyverncraft.equipment.Equipment;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FenceGateBlock;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Puts the armed hunter side-on, in front of the watcher, then gives it a golem to hit, a gate to open and a sparring dummy. */
@EventBusSubscriber(modid = Wyverncraft.ID)
final class ProbeServer {
    private static IronGolem golem;
    private static SparringDummy dummy;
    private static int golemTicks;
    private static boolean kicked, lowered, struck;

    @SubscribeEvent
    static void onJoin(PlayerEvent.PlayerLoggedInEvent event) {
        if ("server".equals(System.getProperty("wyverncraft.probe")) && event.getEntity() instanceof ServerPlayer player) {
            boolean hunter = player.getGameProfile().getName().equals("Hunter");
            player.teleportTo(player.serverLevel(), hunter ? 2 : 0.5, -60, hunter ? 0.5 : 5.5, hunter ? 90 : 180, hunter ? 0 : 10);
            if (hunter) {
                player.setGameMode(GameType.SURVIVAL);
                player.setItemInHand(InteractionHand.MAIN_HAND, TestHunter.yellow(Greatswords.HUNTERS_GREATSWORD));
                player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.TORCH));
                player.getInventory().setItem(1, Supplies.WHETSTONE.toStack());
                player.getInventory().setItem(2, new ItemStack(Items.SNOWBALL, 16));
            } else {
                player.getInventory().setItem(0, Greatswords.TIDE_GREATSWORD.toStack());
            }
        }
    }

    private static void check(boolean right, String what) {
        Wyverncraft.LOGGER.info("PROBE server {}: {}", right ? "ok" : "FAIL", what);
    }

    /** At eye level, two blocks away. The hunter always looks towards -x. */
    static BlockPos gateInFrontOf(Player hunter) {
        return hunter.blockPosition().offset(-2, 1, 0);
    }

    @SubscribeEvent
    static void onTick(PlayerTickEvent.Post event) {
        if (!"server".equals(System.getProperty("wyverncraft.probe")) || !(event.getEntity() instanceof ServerPlayer player)
                || !player.getGameProfile().getName().equals("Hunter")) {
            return;
        }
        var level = player.serverLevel();
        var state = Combat.get(player);
        if (golem == null && state.stance() == Stance.DRAWING) {
            golem = EntityType.IRON_GOLEM.create(level);
            golem.setNoAi(true);
            golem.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
            golem.setHealth(1000);
            golem.setPos(player.position().add(-2.3, 0, 0));
            level.addFreshEntity(golem);
            for (var other : level.players()) {
                if (other != player) {
                    long swords = other.inventoryMenu.slots.stream().filter(slot -> WeaponFamilies.isWeapon(slot.getItem())).count();
                    check(swords == 1 && Equipment.weapon(other).is(Greatswords.TIDE_GREATSWORD), "the creative player has one weapon, equipped: " + swords);
                }
            }
        } else if (golem != null && ++golemTicks == 735) {
            golem.discard();
            level.setBlockAndUpdate(gateInFrontOf(player),
                    Blocks.OAK_FENCE_GATE.defaultBlockState().setValue(FenceGateBlock.FACING, Direction.WEST));
        }
        if (dummy == null && golemTicks > 800 && state.stance() == Stance.SHEATHED) {
            // A worn weapon first. The dummy comes once it is sharpened.
            if (!Equipment.weapon(player).is(Greatswords.EMBER_GREATSWORD)) {
                Equipment.setWeapon(player, EdgeGameTests.worn(Greatswords.EMBER_GREATSWORD, 100));
            }
            if (Weapons.edgeLost(Equipment.weapon(player)) > 0) {
                return;
            }
            dummy = TrainingDummies.SPARRING.get().create(level);
            dummy.moveTo(player.getX() - 2.3, player.getY(), player.getZ(), -90, 0);
            level.addFreshEntity(dummy);
        }
        // The cycle once, then the heavy blow twice.
        if (dummy != null && dummy.program() == SparringProgram.CYCLE && dummy.move() == SparringMove.CRUSH) {
            dummy.setProgram(SparringProgram.HEAVY);
        }
        if (Equipment.isHotbarLocked(player) && player.getInventory().selected != 0) {
            check(false, "selected slot " + player.getInventory().selected);
        }
        kicked |= state.move().equals("kick");
        // The guard after the kick starts anew, so wait for the one after it.
        lowered |= kicked && state.stance() == Stance.DRAWN;
        if (lowered && !struck && state.stance() == Stance.GUARDING && state.ticks() >= 2) {
            struck = true;
            var type = level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(DamageTypes.MOB_ATTACK);
            player.hurt(new DamageSource(type, golem.position()), 5);
        }
    }
}
