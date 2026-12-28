package dev.wyverncraft.api;

import dev.wyverncraft.armour.Armour;
import dev.wyverncraft.armour.ArmourItem;
import dev.wyverncraft.armour.BeltItem;
import dev.wyverncraft.armour.Look;
import dev.wyverncraft.armour.rules.ArmourPiece;
import dev.wyverncraft.armour.rules.Reinforcement;
import dev.wyverncraft.armour.rules.SkillFamily;
import dev.wyverncraft.armour.rules.Socket;
import dev.wyverncraft.damage.rules.Element;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/**
 * A whole set of armour: {@code <set>_helmet}, {@code _chestplate}, {@code _belt}, {@code _leggings} and {@code _boots}. What differs from one piece to
 * the next is given in that order.
 *
 * <p>The rest is in files. In {@code data/wyverncraft/tags/item/belts.json} the belt, or no slot takes it. In
 * {@code data/<namespace>/wyverncraft/armour_set/<set>.json} the bonus of the set, called {@code armour_set.<namespace>.<set>}. See {@link Look} for
 * the shape and the texture.
 */
public final class ArmourSetBuilder {
    public enum Piece {
        HELMET(ArmorItem.Type.HELMET, "helmet"), CHESTPLATE(ArmorItem.Type.CHESTPLATE, "chest"),
        /** The game has no slot for it. */
        BELT(null, "belt"),
        LEGGINGS(ArmorItem.Type.LEGGINGS, "leggings"), BOOTS(ArmorItem.Type.BOOTS, "boots");

        private final ArmorItem.Type type;
        /** What its bones begin with. */
        private final String shape;

        Piece(ArmorItem.Type type, String shape) {
            this.type = type;
            this.shape = shape;
        }
    }

    private static final int PIECES = Piece.values().length;

    private final DeferredRegister.Items items;
    private final String name;
    private final ResourceLocation set;
    private final Map<Piece, Map<String, Integer>> skills = new EnumMap<>(Piece.class);
    private int[] defence = new int[PIECES], sockets = new int[PIECES];
    private Map<Element, Integer> resistances = Map.of();
    private int rarity = 1;
    private Reinforcement reinforcement;
    private Look look;

    /** @param set what the pieces are called after, in the namespace of the items */
    public ArmourSetBuilder(DeferredRegister.Items items, String set) {
        this.items = items;
        name = set;
        this.set = ResourceLocation.fromNamespaceAndPath(items.getNamespace(), set);
        look = Look.of(this.set);
    }

    public ArmourSetBuilder defence(int... pieces) {
        defence = five(pieces);
        return this;
    }

    /** Of each piece, in percent, negative for a weakness. */
    public ArmourSetBuilder resistances(Map<Element, Integer> resistances) {
        this.resistances = resistances;
        return this;
    }

    /** Levels of a skill that this piece gives, on top of the others. It has to be a skill of armour. */
    public ArmourSetBuilder skill(Piece piece, ResourceLocation skill, int levels) {
        skills.computeIfAbsent(piece, any -> new TreeMap<>()).put(skill.toString(), levels);
        return this;
    }

    /** The tier, from 1 to 3, of the only socket of each piece. 0 for none. */
    public ArmourSetBuilder sockets(int... pieces) {
        sockets = five(pieces);
        return this;
    }

    /** From 1 to 12. */
    public ArmourSetBuilder rarity(int rarity) {
        this.rarity = rarity;
        return this;
    }

    /**
     * What the Forge can do to each piece. Never, without this.
     *
     * @param defence that each level adds
     * @param points  of material to reach each level, counted from the new piece
     */
    public ArmourSetBuilder reinforcement(int defence, Integer... points) {
        reinforcement = new Reinforcement(defence, List.of(points));
        return this;
    }

    /** Only for a set that shares the shape or the texture of another one. */
    public ArmourSetBuilder look(Look look) {
        this.look = look;
        return this;
    }

    private static int[] five(int[] pieces) {
        if (pieces.length != PIECES) {
            throw new IllegalArgumentException("One number for each of " + Arrays.toString(Piece.values()) + ", not " + Arrays.toString(pieces));
        }
        return pieces;
    }

    public ArmourPieces register() {
        return new ArmourPieces(register(Piece.HELMET), register(Piece.CHESTPLATE), register(Piece.BELT), register(Piece.LEGGINGS), register(Piece.BOOTS));
    }

    private DeferredItem<Item> register(Piece piece) {
        int at = piece.ordinal();
        var worth = new ArmourPiece(defence[at], resistances, skills.getOrDefault(piece, Map.of()), Optional.of(set.toString()), List.of(),
                sockets[at] == 0 ? List.of() : List.of(new Socket(SkillFamily.ARMOUR, sockets[at])));
        return items.registerItem(name + "_" + piece.name().toLowerCase(Locale.ROOT), properties -> {
            properties.stacksTo(1).component(Armour.PIECE, worth).component(Armour.RARITY, rarity);
            if (reinforcement != null) {
                properties.component(Armour.REINFORCEMENT, reinforcement);
            }
            return piece == Piece.BELT ? new BeltItem(look, properties) : new ArmourItem(piece.type, piece.shape, look, properties);
        });
    }
}
