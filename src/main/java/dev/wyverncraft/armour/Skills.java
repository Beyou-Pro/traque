package dev.wyverncraft.armour;

import dev.wyverncraft.HunterData;
import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.api.AddonApi;
import dev.wyverncraft.armour.rules.Condition;
import dev.wyverncraft.armour.rules.SkillParameter;
import dev.wyverncraft.armour.rules.SkillTimers;
import dev.wyverncraft.armour.rules.Worn;
import dev.wyverncraft.combat.Combat;
import dev.wyverncraft.combat.SwingEffects;
import dev.wyverncraft.combat.rules.CombatRules;
import dev.wyverncraft.combat.rules.Handling;
import dev.wyverncraft.combat.rules.Stamina;
import dev.wyverncraft.net.SkillTimersChanged;
import dev.wyverncraft.vitals.Recovery;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.Set;

/**
 * What the skills of a player do at this moment. The server decides what is earned, the client of the player keeps a copy to show.
 * Another mod reads {@link #value} and {@link #now}, and says {@link #begin}, {@link #dodged} and {@link #landed}. The rest keeps both sides together.
 */
@AddonApi
@EventBusSubscriber(modid = Wyverncraft.ID)
public final class Skills {
    private Skills() {}

    public static SkillTimers timers(Player player) {
        return player.getData(HunterData.SKILL_TIMERS);
    }

    /** All that is true of this player. What depends on a blow comes with it, see {@link dev.wyverncraft.damage.Strike}. */
    public static Set<Condition> now(Player player) {
        Set<Condition> now = timers(player).active();
        if (player.getHealth() >= player.getMaxHealth()) {
            now.add(Condition.FULL_HEALTH);
        }
        if (player.getHealth() <= player.getMaxHealth() * Condition.LOW) {
            now.add(Condition.LOW_HEALTH);
        }
        if (Recovery.get(player).red().amount() > 0) {
            now.add(Condition.RED_HEALTH);
        }
        return now;
    }

    /** What the skills change now, or the neutral value. */
    public static float value(Player player, SkillParameter parameter) {
        return Armour.worn(player).value(parameter, now(player));
    }

    /** For the move that begins now. Same answer on both sides. */
    public static Handling handling(Player player) {
        Worn worn = Armour.worn(player);
        return new Handling(worn.cost(CombatRules.ROLL_COST), CombatRules.ROLL_SAFE_TICKS + (int) worn.value(SkillParameter.ROLL_SAFE),
                worn.value(SkillParameter.ROLL_DISTANCE), worn.value(SkillParameter.CHARGE_TIME),
                Mth.ceil(CombatRules.SHEATHE_TICKS / worn.value(SkillParameter.SHEATHE_SPEED)),
                CombatRules.DOWNED_TICKS - (int) worn.value(SkillParameter.RISE_SAVED));
    }

    // Server side

    /** Something just happened that some skills wait for. */
    public static void begin(ServerPlayer player, Condition condition) {
        change(player, timers(player).begin(condition, Armour.worn(player)));
    }

    /** The player just rolled through the blow of a creature. To call once for each attack. */
    public static void dodged(ServerPlayer player) {
        Worn worn = Armour.worn(player);
        SkillTimers after = timers(player).dodge(worn);
        if (after != timers(player)) {
            change(player, after);
            float back = worn.value(SkillParameter.STAMINA_BACK, Set.of(Condition.DODGE));
            if (back > 0) {
                Combat.changeStamina(player, stamina -> stamina.restore(back));
            }
            SwingEffects.dodged(player);
        }
    }

    /** A swing of the blade just hit something. */
    public static void landed(ServerPlayer player) {
        change(player, timers(player).hit(Armour.worn(player)));
    }

    /** Another weapon was not the one that was sharpened. */
    public static void weaponChanged(ServerPlayer player) {
        change(player, timers(player).without(Condition.POLISHED));
    }

    private static void change(ServerPlayer player, SkillTimers timers) {
        if (timers != timers(player)) {
            player.setData(HunterData.SKILL_TIMERS, timers);
            tell(player);
        }
    }

    /** Once per tick, after the stamina. */
    public static void tick(ServerPlayer player) {
        SkillTimers before = timers(player), after = next(player, before);
        if (after != before) {
            player.setData(HunterData.SKILL_TIMERS, after);
            if (!after.active().equals(before.active())) {
                tell(player);
            }
        }
    }

    private static SkillTimers next(Player player, SkillTimers timers) {
        Stamina stamina = Combat.get(player).stamina();
        return timers.tick(Armour.worn(player), stamina.current() >= stamina.cap());
    }

    private static void tell(ServerPlayer player) {
        PacketDistributor.sendToPlayer(player, new SkillTimersChanged(timers(player)));
    }

    /** The client starts over with a new player entity. Elsewhere it does so with nothing earned, like the server. */
    @SubscribeEvent
    static void onDimensionChange(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            tell(player);
        }
    }

    // Client side

    public static void follow(Player player, SkillTimersChanged message) {
        player.setData(HunterData.SKILL_TIMERS, message.timers());
    }

    /** So that the time left goes by without any packet. */
    public static void followTick(Player player) {
        player.setData(HunterData.SKILL_TIMERS, next(player, timers(player)));
    }
}
