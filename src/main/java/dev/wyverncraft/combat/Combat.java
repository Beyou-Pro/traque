package dev.wyverncraft.combat;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.wyverncraft.HunterData;
import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.api.HunterBusyEvent;
import dev.wyverncraft.api.WeaponFamilies;
import dev.wyverncraft.armour.Armour;
import dev.wyverncraft.armour.Skills;
import dev.wyverncraft.armour.rules.SkillParameter;
import dev.wyverncraft.combat.rules.CombatAction;
import dev.wyverncraft.combat.rules.CombatRules;
import dev.wyverncraft.combat.rules.CombatState;
import dev.wyverncraft.combat.rules.Stamina;
import dev.wyverncraft.combat.rules.Stance;
import dev.wyverncraft.equipment.Equipment;
import dev.wyverncraft.net.StaminaChanged;
import dev.wyverncraft.net.StanceChanged;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.function.UnaryOperator;

/** The combat state of each player. The server owns it, clients keep a copy. */
@EventBusSubscriber(modid = Wyverncraft.ID)
public final class Combat {
    public static final ResourceLocation SPEED_MODIFIER = Wyverncraft.id("weapon_out");

    private static final Codec<Stamina> STAMINA = RecordCodecBuilder.create(fields -> fields.group(
            Codec.FLOAT.fieldOf("current").forGetter(Stamina::current),
            Codec.FLOAT.fieldOf("cap").forGetter(Stamina::cap),
            Codec.FLOAT.fieldOf("nominal").forGetter(Stamina::nominal),
            Codec.INT.fieldOf("pause").forGetter(Stamina::pause)).apply(fields, Stamina::new));
    /** Only the stamina is saved, so leaving the game always puts the weapon away. */
    public static final Codec<CombatState> SAVED = STAMINA.xmap(CombatState.INITIAL::withStamina, CombatState::stamina);

    private Combat() {}

    public static CombatState get(Player player) {
        return player.getData(HunterData.COMBAT);
    }

    public static void store(Player player, CombatState state) {
        player.setData(HunterData.COMBAT, state);
    }

    public static boolean canFight(Player player) {
        return player.isAlive() && !player.isSpectator() && !HunterBusyEvent.isBusy(player) && WeaponFamilies.isWeapon(Equipment.weapon(player));
    }

    /** Nothing can change by itself in this state, so there is nothing to tick. */
    public static boolean isResting(CombatState state) {
        return state.stance() == Stance.SHEATHED && state.stamina().isFull();
    }

    /** The state one tick later. Whoever gets up without the weapon, or with one of another family, no longer has it out. */
    public static CombatState next(Player player, CombatState state) {
        CombatState next = CombatRules.tick(state, Armour.worn(player).value(SkillParameter.STAMINA_REFILL), Swings.footing(player));
        if (next.isSliding() && !Slopes.goesOn(player)) {
            return CombatRules.stopSliding(next);
        }
        return state.stance() == Stance.DOWNED && next.stance() == Stance.DRAWN
                && !(canFight(player) && WeaponFamilies.moves(Equipment.weapon(player)) == next.moves())
                ? CombatState.INITIAL.withStamina(next.stamina()) : next;
    }

    /** Server side. Draws or sheathes if the player is able to, and tells whether it did. */
    public static boolean tryStart(ServerPlayer player, CombatAction action) {
        CombatState state = get(player);
        CombatState next = canFight(player) ? CombatRules.tryStart(state, action, Skills.handling(player), WeaponFamilies.moves(Equipment.weapon(player))) : state;
        if (next == state) {
            return false;
        }
        enter(player, next);
        broadcast(player);
        return true;
    }

    /** Server side. Stores a new stance and applies what it forbids, without telling the clients. */
    static void enter(ServerPlayer player, CombatState state) {
        if (CombatRules.isWeaponOut(state) && !CombatRules.isWeaponOut(get(player))) {
            Equipment.lockHotbar(player);
        }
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

    /** Server side. For whatever is not an action of the player. */
    public static void changeStamina(ServerPlayer player, UnaryOperator<Stamina> change) {
        CombatState state = get(player);
        store(player, state.withStamina(change.apply(state.stamina())));
        PacketDistributor.sendToPlayer(player, new StaminaChanged(get(player).stamina()));
    }

    static StanceChanged message(ServerPlayer player) {
        return new StanceChanged(player.getId(), player.getData(HunterData.SWING).yaw(), get(player));
    }

    static void broadcast(ServerPlayer player) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, message(player));
    }

    private static void putAway(ServerPlayer player) {
        enter(player, CombatState.INITIAL.withStamina(get(player).stamina()));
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
        Equipment.keepHotbarLocked(player);
        if (player.isSprinting() && !CombatRules.canSprint(state)) {
            player.setSprinting(false);
        }
        CombatState next = next(player, state);
        if (next.isSameMove(state)) {
            store(player, next);
        } else {
            if (next.attack() != null) {
                Swings.aim(player, next, player.getYRot());
            }
            enter(player, next);
            broadcast(player);
        }
        Swings.tick(player, state, next);
    }

    @SubscribeEvent
    static void onTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            Equipment.tick(player);
            tick(player);
            Skills.tick(player);
        }
    }

    /** Whatever hurts a hunter takes away the power gathered in the weapon. */
    @SubscribeEvent
    static void onHurt(LivingDamageEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getNewDamage() > 0 && get(player).power()) {
            store(player, get(player).withPower(false));
            broadcast(player);
        }
    }

    /** The client starts over with a new player entity, so it needs the state even if the stance is the same. */
    @SubscribeEvent
    static void onDimensionChange(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && !isResting(get(player))) {
            putAway(player);
        }
    }

    /** Server side. Taken out of its slot, broken or replaced: another one has to be drawn first. Lying on the ground takes no weapon. */
    public static void onWeaponTaken(ServerPlayer player) {
        Skills.weaponChanged(player);
        CombatState state = get(player);
        if (CombatRules.isWeaponOut(state) && state.stance() != Stance.DOWNED) {
            putAway(player);
        }
    }

    @SubscribeEvent
    static void onStartTracking(PlayerEvent.StartTracking event) {
        if (event.getTarget() instanceof ServerPlayer target && event.getEntity() instanceof ServerPlayer watcher) {
            Equipment.showTo(watcher, target);
            if (get(target).stance() != Stance.SHEATHED) {
                PacketDistributor.sendToPlayer(watcher, message(target));
            }
        }
    }
}
