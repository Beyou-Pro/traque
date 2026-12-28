package dev.wyverncraft.vitals;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.wyverncraft.HunterData;
import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.armour.Armour;
import dev.wyverncraft.armour.rules.SkillParameter;
import dev.wyverncraft.armour.rules.Worn;
import dev.wyverncraft.combat.Combat;
import dev.wyverncraft.combat.rules.Stamina;
import dev.wyverncraft.harm.HarmProfiles;
import dev.wyverncraft.net.VitalsChanged;
import dev.wyverncraft.vitals.rules.RedHealth;
import dev.wyverncraft.vitals.rules.Vitals;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Red health, meals and the wear of a long hunt. The server decides, the client of the player keeps a copy to show. */
@EventBusSubscriber(modid = Wyverncraft.ID)
public final class Recovery {
    private static final Codec<RedHealth> RED = RecordCodecBuilder.create(fields -> fields.group(
            Codec.FLOAT.fieldOf("amount").forGetter(RedHealth::amount),
            Codec.INT.fieldOf("pause").forGetter(RedHealth::pause)).apply(fields, RedHealth::new));
    public static final Codec<Vitals> CODEC = RecordCodecBuilder.create(fields -> fields.group(
            RED.optionalFieldOf("red", RedHealth.NONE).forGetter(Vitals::red),
            Codec.INT.optionalFieldOf("meal", 0).forGetter(Vitals::mealTicks),
            Codec.INT.optionalFieldOf("hunted", 0).forGetter(Vitals::huntedTicks),
            Codec.INT.optionalFieldOf("engaged", 0).forGetter(Vitals::engagedTicks)).apply(fields, Vitals::new));

    private Recovery() {}

    public static Vitals get(Player player) {
        return player.getData(HunterData.VITALS);
    }

    private static float missing(ServerPlayer player) {
        return player.getMaxHealth() - player.getHealth();
    }

    @SubscribeEvent
    static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !player.isAlive()) {
            return;
        }
        Health.admit(player);
        Vitals before = get(player);
        if (before.equals(Vitals.RESTED)) {
            return;
        }
        Vitals clipped = before.withRed(before.red().clip(missing(player)));
        Worn worn = Armour.worn(player);
        float speed = worn.value(SkillParameter.RED_HEALING), wear = worn.value(SkillParameter.HUNT_WEAR);
        if (clipped.red().healed(speed) > 0) {
            player.setHealth(player.getHealth() + clipped.red().healed(speed));
        }
        if (clipped.isWearing(wear)) {
            Combat.changeStamina(player, Stamina::tire);
        }
        Vitals after = clipped.tick(speed, wear);
        store(player, after);
        if (before.mealTicks() > 0 && after.mealTicks() == 0) {
            Health.removeMeal(player);
            Combat.changeStamina(player, Stamina::mealOver);
        }
        if (after.red().amount() != before.red().amount()) {
            tell(player);
        }
    }

    /** Once the absorption has taken its part. */
    @SubscribeEvent
    static void onDamaged(LivingDamageEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.isAlive() && HarmProfiles.of(event.getSource()).recoverable()) {
            Vitals before = get(player);
            store(player, before.withRed(before.red().hit(event.getNewDamage(), missing(player))));
            tell(player);
        }
    }

    /** To call at each tick of a beast that hunts this player. */
    public static void engage(ServerPlayer player) {
        store(player, get(player).engage());
    }

    public static void eatMeal(ServerPlayer player, int ticks) {
        Health.addMeal(player);
        Combat.changeStamina(player, Stamina::meal);
        store(player, get(player).withMeal(ticks));
        tell(player);
    }

    private static void store(Player player, Vitals vitals) {
        player.setData(HunterData.VITALS, vitals);
    }

    // The client

    private static void tell(ServerPlayer player) {
        Vitals vitals = get(player);
        PacketDistributor.sendToPlayer(player, new VitalsChanged(vitals.red().amount(), vitals.mealTicks()));
    }

    /** Client side. */
    public static void follow(Player player, VitalsChanged message) {
        store(player, new Vitals(new RedHealth(message.red(), 0), message.mealTicks(), 0, 0));
    }

    /** Client side, so that the time left goes by without any packet. */
    public static void followTick(Player player) {
        Vitals vitals = get(player);
        if (vitals.mealTicks() > 0) {
            store(player, new Vitals(vitals.red(), vitals.mealTicks() - 1, 0, 0));
        }
    }

    /** The client starts over with a new player entity each time. */
    private static void tellEverything(Player player) {
        if (player instanceof ServerPlayer hunter) {
            tell(hunter);
            Combat.changeStamina(hunter, stamina -> stamina);
        }
    }

    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        tellEverything(event.getEntity());
    }

    @SubscribeEvent
    static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        tellEverything(event.getEntity());
    }

    @SubscribeEvent
    static void onDimensionChange(PlayerEvent.PlayerChangedDimensionEvent event) {
        tellEverything(event.getEntity());
    }

    /**
     * Leaving the End gives a new entity with the same attachments, but without the modifiers. After a death there is nothing to
     * keep: no meal, no red health, and all the stamina.
     */
    @SubscribeEvent(priority = EventPriority.LOW)
    static void onClone(PlayerEvent.Clone event) {
        if (!event.isWasDeath() && event.getEntity() instanceof ServerPlayer player && get(player).mealTicks() > 0) {
            Health.addMeal(player);
            player.setHealth(event.getOriginal().getHealth());
        }
    }
}
