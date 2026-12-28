package dev.wyverncraft.combat.rules;

import dev.wyverncraft.api.AddonApi;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * All that is particular to a family of weapons: its attacks and its charges, by name, and which one each button starts, from where. Drawing,
 * rolling, guarding, falling are the same for all of them, see {@link CombatRules}. {@link GreatswordMoves} is a whole one.
 */
@AddonApi
public final class Moveset {
    /** For bare hands. */
    public static final Moveset NONE = builder().build();

    /**
     * A charge, held with this button or with {@link CombatAction#BOTH}.
     *
     * @param releases name of the attack that ends it
     */
    public record Charge(CombatAction button, Hold hold, String releases) {}

    private final Map<String, Attack> attacks;
    private final Map<String, Charge> charges;
    private final Map<CombatAction, String> starts, guarding, openings;
    private final Map<String, Map<CombatAction, String>> after;
    private final boolean guards;
    /** What a single button started: pressing the other one at once turns it into what both do. */
    private final Set<String> singles = new HashSet<>();

    private Moveset(Builder from) {
        attacks = Map.copyOf(from.attacks);
        charges = Map.copyOf(from.charges);
        starts = Map.copyOf(from.starts);
        guarding = Map.copyOf(from.guarding);
        openings = Map.copyOf(from.openings);
        after = Map.copyOf(from.after);
        guards = from.guards;
        addSingles(starts);
        after.values().forEach(this::addSingles);
    }

    private void addSingles(Map<CombatAction, String> buttons) {
        buttons.forEach((button, move) -> {
            if (button != CombatAction.BOTH) {
                singles.add(move);
                if (charges.containsKey(move)) {
                    singles.add(charges.get(move).releases());
                }
            }
        });
    }

    public static Builder builder() {
        return new Builder();
    }

    @Nullable
    public Attack attack(String name) {
        return attacks.get(name);
    }

    @Nullable
    public Charge charge(String name) {
        return charges.get(name);
    }

    /** Whether the guard key does anything. */
    public boolean guards() {
        return guards;
    }

    /** Whether pressing both buttons is more than pressing one, then the other. */
    public boolean usesBoth() {
        return starts.containsKey(CombatAction.BOTH);
    }

    @Nullable
    String start(CombatAction button) {
        return starts.get(button);
    }

    @Nullable
    String after(String move, CombatAction button) {
        return after.getOrDefault(move, Map.of()).get(button);
    }

    @Nullable
    String whileGuarding(CombatAction button) {
        return guarding.get(button);
    }

    @Nullable
    String afterPerfectGuard(CombatAction button) {
        return openings.get(button);
    }

    boolean isSingle(String move) {
        return singles.contains(move);
    }

    @Override
    public String toString() {
        return "Moveset" + attacks.keySet();
    }

    /** Names are your own; the buttons are {@link CombatAction#PRIMARY}, {@link CombatAction#SECONDARY} and {@link CombatAction#BOTH}. */
    public static final class Builder {
        private final Map<String, Attack> attacks = new LinkedHashMap<>();
        private final Map<String, Charge> charges = new LinkedHashMap<>();
        private final Map<CombatAction, String> starts = new EnumMap<>(CombatAction.class), guarding = new EnumMap<>(CombatAction.class),
                openings = new EnumMap<>(CombatAction.class);
        private final Map<String, Map<CombatAction, String>> after = new HashMap<>();
        private boolean guards;

        private Builder() {}

        public Builder attack(String name, Attack attack) {
            isNew(name);
            attacks.put(name, attack);
            return this;
        }

        /** A move that lasts as long as this button is held. It can be left at any time, by the roll or by what is {@link #after} it. */
        public Builder charge(String name, CombatAction button, Hold hold, String releases) {
            isNew(name);
            charges.put(name, new Charge(isButton(button), hold, releases));
            return this;
        }

        /** What this button does once the weapon is out, and after any move that says nothing else. */
        public Builder start(CombatAction button, String move) {
            starts.put(isButton(button), move);
            return this;
        }

        /** What this button does after that move: an attack that can already be followed, or a charge still held. */
        public Builder after(String move, CombatAction button, String next) {
            after.computeIfAbsent(move, name -> new EnumMap<>(CombatAction.class)).put(isButton(button), next);
            return this;
        }

        /** The guard key raises the weapon. */
        public Builder guard() {
            guards = true;
            return this;
        }

        /** What this button does while the guard is up. */
        public Builder whileGuarding(CombatAction button, String move) {
            guarding.put(isButton(button), move);
            return this;
        }

        /** What this button does during the opening of a perfect guard, instead of anything else. */
        public Builder afterPerfectGuard(CombatAction button, String move) {
            openings.put(isButton(button), move);
            return this;
        }

        public Moveset build() {
            charges.forEach((name, charge) -> {
                if (!attacks.containsKey(charge.releases())) {
                    throw new IllegalStateException("The charge \"" + name + "\" releases \"" + charge.releases() + "\", which is not an attack");
                }
            });
            starts.values().forEach(this::isKnown);
            guarding.values().forEach(this::isKnown);
            openings.values().forEach(this::isKnown);
            after.forEach((move, buttons) -> {
                isKnown(move);
                buttons.values().forEach(this::isKnown);
            });
            if (!guards && !(guarding.isEmpty() && openings.isEmpty())) {
                throw new IllegalStateException("Something follows a guard that nothing raises: guard() is missing");
            }
            return new Moveset(this);
        }

        private void isNew(String name) {
            if (name.isEmpty() || attacks.containsKey(name) || charges.containsKey(name)) {
                throw new IllegalArgumentException("Two moves cannot share a name, and each needs one: \"" + name + "\"");
            }
        }

        private void isKnown(String name) {
            if (!attacks.containsKey(name) && !charges.containsKey(name)) {
                throw new IllegalStateException("No move is called \"" + name + "\", only " + attacks.keySet() + " and " + charges.keySet());
            }
        }

        private static CombatAction isButton(CombatAction action) {
            return switch (action) {
                case PRIMARY, SECONDARY, BOTH -> action;
                default -> throw new IllegalArgumentException("Not a button: " + action);
            };
        }
    }
}
