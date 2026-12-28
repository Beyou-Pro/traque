package dev.wyverncraft.api;

import dev.wyverncraft.armour.Armour;
import dev.wyverncraft.armour.rules.ArmourPiece;
import dev.wyverncraft.armour.rules.SkillFamily;
import dev.wyverncraft.armour.rules.Socket;
import dev.wyverncraft.combat.rules.GuardStrength;
import dev.wyverncraft.damage.WeaponItem;
import dev.wyverncraft.damage.Weapons;
import dev.wyverncraft.damage.rules.Edge;
import dev.wyverncraft.damage.rules.Element;
import dev.wyverncraft.damage.rules.PhysicalType;
import dev.wyverncraft.damage.rules.WeaponStats;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * One weapon, of any family: the tag of a {@link WeaponFamily} decides which. It needs an ordinary item model and a name, like any item.
 * The edge is only seen on what is built here or carries the same component.
 */
public final class WeaponBuilder {
    private final float raw;
    private PhysicalType type = PhysicalType.SEVERING;
    private Optional<WeaponStats.Charge> element = Optional.empty();
    private float affinity;
    private Edge edge = Edge.ORDINARY;
    private List<Integer> hiddenEdge = List.of();
    private GuardStrength guard = GuardStrength.ORDINARY;
    private final Map<String, Integer> skills = new HashMap<>();
    private List<Socket> sockets = List.of();
    private int rarity = 1;

    /** @param raw physical strength: 100 for a first weapon, 90 for one with an element */
    public WeaponBuilder(float raw) {
        this.raw = raw;
    }

    /** How the blade hurts: SEVERING unless you say something else. */
    public WeaponBuilder type(PhysicalType type) {
        this.type = type;
        return this;
    }

    /** @param value as players read it: 300 for our own */
    public WeaponBuilder element(Element element, float value) {
        this.element = Optional.of(new WeaponStats.Charge(element, value));
        return this;
    }

    /** Chance of a critical hit in percent, or of a feeble one when negative. */
    public WeaponBuilder affinity(float percent) {
        affinity = percent;
        return this;
    }

    /** Points of each level of the edge, from red to white. Stop where the weapon gets no sharper. Red 30, orange 30, yellow 40, green 50 by default. */
    public WeaponBuilder edge(int... points) {
        edge = new Edge(list(points));
        return this;
    }

    /** What a skill can reveal on top of {@link #edge}, from red on as well. Without it, the best level goes on. */
    public WeaponBuilder hiddenEdge(int... points) {
        hiddenEdge = list(points);
        return this;
    }

    /**
     * How well it guards, 25 and 50 by default.
     *
     * @param weak   the strongest impact that it hardly feels
     * @param medium the strongest one that does not shake it
     */
    public WeaponBuilder guard(float weak, float medium) {
        guard = new GuardStrength(weak, medium);
        return this;
    }

    /** @param id of a skill of weapons, like {@code "wyverncraft:attack"} */
    public WeaponBuilder skill(String id, int level) {
        skills.put(id, level);
        return this;
    }

    /** The size of each socket for the jewels of weapons, from 1 to 3. */
    public WeaponBuilder sockets(int... tiers) {
        sockets = Arrays.stream(tiers).mapToObj(tier -> new Socket(SkillFamily.WEAPON, tier)).toList();
        return this;
    }

    public WeaponBuilder rarity(int rarity) {
        this.rarity = rarity;
        return this;
    }

    public DeferredItem<Item> register(DeferredRegister.Items items, String name) {
        var stats = new WeaponStats(raw, type, element, affinity);
        var gives = new ArmourPiece(0, Map.of(), skills, Optional.empty(), List.of(), sockets);
        // Read now: the item is made later, when the components exist, and this builder may have changed.
        var edge = this.edge;
        var hiddenEdge = this.hiddenEdge;
        var guard = this.guard;
        int rarity = this.rarity;
        return items.registerItem(name, properties -> {
            properties.stacksTo(1).component(Weapons.STATS, stats).component(Weapons.EDGE, edge).component(Weapons.HIDDEN_EDGE, hiddenEdge)
                    .component(Armour.PIECE, gives).component(Armour.RARITY, rarity);
            return new WeaponItem(guard.equals(GuardStrength.ORDINARY) ? properties : properties.component(Weapons.GUARD, guard));
        });
    }

    private static List<Integer> list(int... points) {
        return Arrays.stream(points).boxed().toList();
    }
}
