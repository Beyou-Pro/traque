package dev.traque.combat;

import dev.traque.Traque;
import dev.traque.combat.rules.CombatAction;
import dev.traque.combat.rules.CombatRules;
import dev.traque.combat.rules.CombatState;
import dev.traque.combat.rules.Stance;
import dev.traque.damage.Weapons;
import dev.traque.net.StanceChanged;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** The combat state of each player. The server owns it, clients keep a copy. */
@EventBusSubscriber(modid = Traque.ID)
public final class Combat {
    public static final ResourceLocation SPEED_MODIFIER = Traque.id("weapon_out");

    private Combat() {}

    public static CombatState get(Player player) {
        return player.getData(Traque.COMBAT);
    }

    public static void store(Player player, CombatState state) {
        player.setData(Traque.COMBAT, state);
    }

    public static boolean canFight(Player player) {
        return player.isAlive() && !player.isSpectator() && Weapons.isGreatsword(player.getMainHandItem());
    }

    /** Nothing can change by itself in this state, so there is nothing to tick. */
    public static boolean isResting(CombatState state) {
        return state.stance() == Stance.SHEATHED && state.stamina() >= CombatRules.MAX_STAMINA;
    }

    /** The state one tick later. Whoever gets up without the weapon in hand no longer has it out. */
    public static CombatState next(Player player, CombatState state) {
        CombatState next = CombatRules.tick(state);
        return state.stance() == Stance.DOWNED && next.stance() == Stance.DRAWN && !canFight(player)
                ? new CombatState(Stance.SHEATHED, 0, next.stamina(), false) : next;
    }

    /** Server side. Draws or sheathes if the player is able to, and tells whether it did. */
    public static boolean tryStart(ServerPlayer player, CombatAction action) {
        CombatState state = get(player);
        CombatState next = canFight(player) ? CombatRules.tryStart(state, action) : state;
        if (next == state) {
            return false;
        }
        enter(player, next);
        broadcast(player);
        return true;
    }

    /** Server side. Stores a new stance and applies what it forbids, without telling the clients. */
    static void enter(ServerPlayer player, CombatState state) {
        store(player, state);
        var speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        float multiplier = CombatRules.speedMultiplier(state);
        if (multiplier == 1) {
            speed.removeModifier(SPEED_MODIFIER);
        } else {
            speed.addOrUpdateTransientModifier(new AttributeModifier(
                    SPEED_MODIFIER, multiplier - 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
        if (!CombatRules.canUseItems(state)) {
            player.stopUsingItem();
        }
    }

    static StanceChanged message(ServerPlayer player) {
        return new StanceChanged(player.getId(), player.getData(Traque.SWING).yaw(), get(player));
    }

    static void broadcast(ServerPlayer player) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, message(player));
    }

    private static void putAway(ServerPlayer player) {
        enter(player, new CombatState(Stance.SHEATHED, 0, get(player).stamina(), false));
        broadcast(player);
    }

    public static void tick(ServerPlayer player) {
        CombatState state = get(player);
        if (isResting(state)) {
            return;
        }
        if (state.stance() != Stance.SHEATHED && !canFight(player)
                // Lying on the ground takes no weapon.
                && (state.stance() != Stance.DOWNED || !player.isAlive() || player.isSpectator())) {
            putAway(player);
            return;
        }
        if (player.isSprinting() && !CombatRules.canSprint(state)) {
            player.setSprinting(false);
        }
        CombatState next = next(player, state);
        if (next.stance() == state.stance()) {
            store(player, next);
        } else {
            if (Swings.isSwinging(next)) {
                Swings.face(player, player.getYRot());
            }
            enter(player, next);
            broadcast(player);
        }
        Swings.tick(player, state, next);
    }

    @SubscribeEvent
    static void onTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            tick(player);
        }
    }

    /** The client starts over with a new player entity, so it needs the state even if the stance is the same. */
    @SubscribeEvent
    static void onDimensionChange(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && !isResting(get(player))) {
            putAway(player);
        }
    }

    /** Another greatsword has to be drawn first: no change of weapon in the middle of a charge or a combo. */
    @SubscribeEvent
    static void onChangeWeapon(LivingEquipmentChangeEvent event) {
        if (event.getSlot() == EquipmentSlot.MAINHAND && event.getEntity() instanceof ServerPlayer player
                && Weapons.isGreatsword(event.getFrom()) && Weapons.isGreatsword(event.getTo())
                && !ItemStack.isSameItem(event.getFrom(), event.getTo())) {
            Stance stance = get(player).stance();
            if (stance != Stance.SHEATHED && stance != Stance.DOWNED) {
                putAway(player);
            }
        }
    }

    @SubscribeEvent
    static void onStartTracking(PlayerEvent.StartTracking event) {
        if (event.getTarget() instanceof ServerPlayer target && event.getEntity() instanceof ServerPlayer watcher
                && get(target).stance() != Stance.SHEATHED) {
            PacketDistributor.sendToPlayer(watcher, message(target));
        }
    }
}
