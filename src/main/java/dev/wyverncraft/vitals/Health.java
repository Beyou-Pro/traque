package dev.wyverncraft.vitals;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.harm.rules.HarmProfile;
import dev.wyverncraft.vitals.rules.Vitals;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.entity.EntityAttributeModificationEvent;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** How much health players can have. The only place that decides it: the attribute of the game holds the answer. */
public final class Health {
    static final ResourceLocation MEAL = Wyverncraft.id("meal");
    /** The effect counts in the health of the game. */
    private static final AttributeModifier ABSORPTION_SCALE = new AttributeModifier(Wyverncraft.id("health_scale"),
            HarmProfile.VANILLA_SCALE - 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);

    /** Written with every player since the health is counted out of 100. */
    private static final String SCALE_TAG = Wyverncraft.id("health_scale").toString();
    private static final int SCALE = 1;
    private static final double VANILLA_BASE = 20;

    /** Modifiers already reported. */
    private static final Set<ResourceLocation> REPORTED = new HashSet<>();

    private Health() {}

    public static void giveBase(EntityAttributeModificationEvent event) {
        event.add(EntityType.PLAYER, Attributes.MAX_HEALTH, Vitals.BASE_HEALTH);
    }

    /** What an effect of the game gives this creature, out of 20 for all but the players. */
    public static float scale(LivingEntity creature, float amount) {
        return creature instanceof Player ? amount * HarmProfile.VANILLA_SCALE : amount;
    }

    // Saves from before

    public static void write(CompoundTag tag) {
        tag.putInt(SCALE_TAG, SCALE);
    }

    /**
     * A player saved out of 20 gets the same share of 100, once: what is saved next has the mark. A base that somebody chose is
     * left as it is, with its health.
     */
    public static void read(Player player, CompoundTag tag) {
        var max = player.getAttribute(Attributes.MAX_HEALTH);
        if (tag.contains(SCALE_TAG) || max == null || !tag.contains("Health")) {
            return;
        }
        // The attribute is only saved when something has touched it.
        if (max.getBaseValue() != VANILLA_BASE && max.getBaseValue() != Vitals.BASE_HEALTH) {
            Wyverncraft.LOGGER.info("{} keeps a maximum health of its own: {}", player.getScoreboardName(), max.getBaseValue());
            return;
        }
        max.setBaseValue(VANILLA_BASE);
        float share = Math.min(1, tag.getFloat("Health") / player.getMaxHealth());
        max.setBaseValue(Vitals.BASE_HEALTH);
        player.setHealth(share * player.getMaxHealth());
    }

    // Modifiers

    /** Only the meal may change the maximum: with the others, neither the meals nor the blows would mean anything. */
    static void admit(ServerPlayer player) {
        var absorption = player.getAttribute(Attributes.MAX_ABSORPTION);
        if (!absorption.hasModifier(ABSORPTION_SCALE.id())) {
            absorption.addTransientModifier(ABSORPTION_SCALE);
        }
        var max = player.getAttribute(Attributes.MAX_HEALTH);
        if (max.getModifiers().size() > (max.hasModifier(MEAL) ? 1 : 0)) {
            for (AttributeModifier modifier : List.copyOf(max.getModifiers())) {
                if (!modifier.is(MEAL)) {
                    max.removeModifier(modifier);
                    if (REPORTED.add(modifier.id())) {
                        Wyverncraft.LOGGER.info("Maximum health is not changed by {}", modifier.id());
                    }
                }
            }
            player.setHealth(player.getHealth());
        }
    }

    /** Saved with the attributes. The first meal also gives the health that it adds. */
    static void addMeal(ServerPlayer player) {
        var max = player.getAttribute(Attributes.MAX_HEALTH);
        if (!max.hasModifier(MEAL)) {
            max.addPermanentModifier(new AttributeModifier(MEAL, Vitals.MEAL_HEALTH, AttributeModifier.Operation.ADD_VALUE));
            player.setHealth(player.getHealth() + Vitals.MEAL_HEALTH);
        }
    }

    /** What is above the maximum is lost, without any wound. */
    static void removeMeal(ServerPlayer player) {
        player.getAttribute(Attributes.MAX_HEALTH).removeModifier(MEAL);
        player.setHealth(player.getHealth());
    }
}
