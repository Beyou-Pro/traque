package dev.wyverncraft.combat.rules;

import dev.wyverncraft.api.AddonApi;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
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
     * @param others   attacks that end it instead of that one, the first that suits
     * @param speed    factor of the pace of the hunter, 0 for one who cannot move
     * @param stamina  what it takes at each tick. The charge leaves by itself when nothing is left.
     * @param slide    blocks per tick down a slope, 0 for a charge that does not slide
     * @param landing  name of the charge that goes on at the end of the slope, or empty
     */
    public record Charge(CombatAction button, Hold hold, String releases, List<Option> others, float speed, float stamina, double slide, String landing) {
        public Charge {
            others = List.copyOf(others);
        }

        public Charge(CombatAction button, Hold hold, String releases) {
            this(button, hold, releases, List.of(), 0, 0, 0, "");
        }
    }

    /** A move, and when it is the one. */
    public record Option(String move, When when) {}

    /**
     * What a hunter can gather once during a charge, and keeps until something hurts them or the weapon goes back in its place.
     *
     * @param damage factor of every blow of the weapon
     * @param stun   factor of {@link Attack.Heft#stun}
     */
    public record Power(CombatAction button, float damage, float stun) {}

    private final Map<String, Attack> attacks;
    private final Map<String, Charge> charges;
    private final Map<CombatAction, List<Option>> starts;
    private final Map<CombatAction, String> guarding, openings;
    private final Map<String, Map<CombatAction, List<Option>>> after;
    /** The attacks that nothing follows but what is said. */
    private final Set<String> closed;
    @Nullable
    private final Power power;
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
        closed = Set.copyOf(from.closed);
        power = from.power;
        guards = from.guards;
        addSingles(starts);
        after.values().forEach(this::addSingles);
    }

    private void addSingles(Map<CombatAction, List<Option>> buttons) {
        buttons.forEach((button, options) -> {
            if (button != CombatAction.BOTH && button != CombatAction.FOCUS) {
                for (Option option : options) {
                    singles.add(option.move());
                    if (charges.containsKey(option.move())) {
                        singles.add(charges.get(option.move()).releases());
                    }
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

    /** The names of all the attacks. */
    public Set<String> attacks() {
        return attacks.keySet();
    }

    /** The names of all the charges. */
    public Set<String> charges() {
        return charges.keySet();
    }

    /** Whether the guard key is one more button. */
    public boolean usesSpecial() {
        return starts.containsKey(CombatAction.SPECIAL);
    }

    /** Whether it has an attack for the open wounds. */
    public boolean usesFocus() {
        return starts.containsKey(CombatAction.FOCUS);
    }

    /** Null for a weapon without it. */
    @Nullable
    public Power power() {
        return power;
    }

    @Nullable
    String start(CombatAction button, CombatState state, Footing footing) {
        return first(starts.get(button), state, footing);
    }

    @Nullable
    String after(CombatAction button, CombatState state, Footing footing) {
        return first(after.getOrDefault(state.move(), Map.of()).get(button), state, footing);
    }

    @Nullable
    private static String first(@Nullable List<Option> options, CombatState state, Footing footing) {
        return first(options, state, state.charge(), footing);
    }

    @Nullable
    private static String first(@Nullable List<Option> options, CombatState state, int level, Footing footing) {
        for (Option option : options == null ? List.<Option>of() : options) {
            if (option.when().suits(state, level, footing)) {
                return option.move();
            }
        }
        return null;
    }

    /** The attack that ends the charge of this state, held up to this level. */
    static String release(CombatState state, int level, Footing footing) {
        String own = first(state.held().others(), state, level, footing);
        return own != null ? own : state.held().releases();
    }

    /** Whether a button that says nothing after this attack does nothing. */
    boolean isClosed(String move) {
        return closed.contains(move);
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

    /**
     * Names are your own; the buttons are {@link CombatAction#PRIMARY}, {@link CombatAction#SECONDARY}, {@link CombatAction#BOTH},
     * {@link CombatAction#SPECIAL} and {@link CombatAction#FOCUS}.
     */
    public static final class Builder {
        private final Map<String, Attack> attacks = new LinkedHashMap<>();
        private final Map<String, Charge> charges = new LinkedHashMap<>();
        private final Map<CombatAction, List<Option>> starts = new EnumMap<>(CombatAction.class);
        private final Map<CombatAction, String> guarding = new EnumMap<>(CombatAction.class), openings = new EnumMap<>(CombatAction.class);
        private final Map<String, Map<CombatAction, List<Option>>> after = new HashMap<>();
        private final Set<String> closed = new HashSet<>();
        @Nullable
        private Power power;
        private boolean guards;

        private Builder() {}

        public Builder attack(String name, Attack attack) {
            isNew(name);
            attacks.put(name, attack);
            return this;
        }

        /** A move that lasts as long as this button is held. It can be left at any time, by the roll or by what is {@link #after} it. */
        public Builder charge(String name, CombatAction button, Hold hold, String releases) {
            return charge(name, new Charge(button, hold, releases));
        }

        public Builder charge(String name, Charge charge) {
            isNew(name);
            isButton(charge.button());
            charges.put(name, charge);
            return this;
        }

        /** What this button does once the weapon is out, and after any move that says nothing else. */
        public Builder start(CombatAction button, String move) {
            return start(button, List.of(new Option(move, When.ALWAYS)));
        }

        /** The same with a choice: the first move that suits. */
        public Builder start(CombatAction button, List<Option> moves) {
            starts.put(isButton(button), List.copyOf(moves));
            return this;
        }

        /** What this button does after that move: an attack that can already be followed, or a charge still held. */
        public Builder after(String move, CombatAction button, String next) {
            return after(move, button, List.of(new Option(next, When.ALWAYS)));
        }

        /** The same with a choice. {@link CombatAction#SLIDE} counts as a button here. */
        public Builder after(String move, CombatAction button, List<Option> next) {
            after.computeIfAbsent(move, name -> new EnumMap<>(CombatAction.class))
                    .put(button == CombatAction.SLIDE ? button : isButton(button), List.copyOf(next));
            return this;
        }

        /** Nothing follows this attack but what {@link #after} says, until it ends. The roll still does. */
        public Builder closed(String attack) {
            closed.add(attack);
            return this;
        }

        public Builder power(Power power) {
            isButton(power.button());
            this.power = power;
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
                releases(name, charge.releases());
                charge.others().forEach(option -> releases(name, option.move()));
                if (!charge.landing().isEmpty() && !charges.containsKey(charge.landing())) {
                    throw new IllegalStateException("The charge \"" + name + "\" goes on with \"" + charge.landing() + "\", which is not a charge");
                }
            });
            attacks.values().stream().map(attack -> attack.flow().then()).filter(then -> !then.isEmpty()).forEach(this::isKnown);
            closed.forEach(this::isKnown);
            starts.values().forEach(this::areKnown);
            guarding.values().forEach(this::isKnown);
            openings.values().forEach(this::isKnown);
            after.forEach((move, buttons) -> {
                isKnown(move);
                buttons.values().forEach(this::areKnown);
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

        private void releases(String charge, String attack) {
            if (!attacks.containsKey(attack)) {
                throw new IllegalStateException("The charge \"" + charge + "\" releases \"" + attack + "\", which is not an attack");
            }
        }

        private void areKnown(List<Option> options) {
            options.forEach(option -> isKnown(option.move()));
        }

        private void isKnown(String name) {
            if (!attacks.containsKey(name) && !charges.containsKey(name)) {
                throw new IllegalStateException("No move is called \"" + name + "\", only " + attacks.keySet() + " and " + charges.keySet());
            }
        }

        private static CombatAction isButton(CombatAction action) {
            return switch (action) {
                case PRIMARY, SECONDARY, BOTH, SPECIAL, FOCUS -> action;
                default -> throw new IllegalArgumentException("Not a button: " + action);
            };
        }
    }
}
