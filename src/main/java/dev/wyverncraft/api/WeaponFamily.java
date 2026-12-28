package dev.wyverncraft.api;

import dev.wyverncraft.combat.rules.Attack;
import dev.wyverncraft.combat.rules.Moveset;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Weapons that are handled the same way: what they can do, how it sounds, and which items they are. Register yours in {@link WeaponFamilies#KEY}.
 * How it looks belongs to the client, see {@link dev.wyverncraft.api.client.RegisterWeaponLooksEvent}.
 */
public final class WeaponFamily {
    private static final List<Noise> SWING = List.of(Noise.of(SoundEvents.PLAYER_ATTACK_SWEEP, 0.7f, 0.7f)),
            BLADE_IMPACT = List.of(Noise.of(SoundEvents.PLAYER_ATTACK_CRIT, 0.7f, 0.9f).perCharge(0.1f, -0.12f)),
            BODY_IMPACT = List.of(Noise.of(SoundEvents.PLAYER_ATTACK_KNOCKBACK, 0.8f, 0.7f));

    private final Moveset moves;
    private final TagKey<Item> items;
    private final Map<String, List<Noise>> swings = new HashMap<>(), impacts = new HashMap<>();

    /** @param items every item of this tag belongs to the family: a weapon joins it by a line in {@code data/<your mod>/tags/item/<tag>.json} */
    public WeaponFamily(Moveset moves, TagKey<Item> items) {
        this.moves = moves;
        this.items = items;
    }

    /** What is heard when this attack starts to hurt, instead of the usual swing. */
    public WeaponFamily swing(String attack, Noise... noises) {
        swings.put(known(attack), List.of(noises));
        return this;
    }

    /** What is heard for each thing that this attack hurts, instead of the usual shock. */
    public WeaponFamily impact(String attack, Noise... noises) {
        impacts.put(known(attack), List.of(noises));
        return this;
    }

    private String known(String attack) {
        if (moves.attack(attack) == null) {
            throw new IllegalArgumentException("No attack is called \"" + attack + "\" in " + moves);
        }
        return attack;
    }

    public Moveset moves() {
        return moves;
    }

    public TagKey<Item> items() {
        return items;
    }

    public List<Noise> swing(String attack) {
        return swings.getOrDefault(attack, SWING);
    }

    public List<Noise> impact(String attack) {
        Attack made = moves.attack(attack);
        return impacts.getOrDefault(attack, made == null || made.usesBlade() ? BLADE_IMPACT : BODY_IMPACT);
    }
}
