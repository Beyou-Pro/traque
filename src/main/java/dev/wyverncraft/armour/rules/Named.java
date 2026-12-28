package dev.wyverncraft.armour.rules;

import java.util.Map;
import java.util.regex.Pattern;

/**
 * What the files of the skills call by its name: ours under a short one, those of the other mods with their namespace. Sorted, ours first in
 * their own order, so that both sides add up and show in the same one.
 */
public abstract sealed class Named<T extends Named<T>> implements Comparable<T> permits SkillParameter, Condition {
    private static final Pattern FOREIGN = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");

    public final String id;
    private final int order;

    /** @param known all of this kind, by their name */
    Named(String id, Map<String, T> known) {
        this.id = id;
        order = isForeign() ? Integer.MAX_VALUE : known.size();
    }

    private boolean isForeign() {
        return id.contains(":");
    }

    /** For another mod. */
    static <T extends Named<T>> T add(Map<String, T> known, T value) {
        String id = value.id;
        if (!FOREIGN.matcher(id).matches()) {
            throw new IllegalArgumentException("\"" + id + "\" needs the namespace of its mod, like \"mymod:name\"");
        }
        if (known.putIfAbsent(id, value) != null) {
            throw new IllegalArgumentException("\"" + id + "\" already exists");
        }
        return value;
    }

    /** What the players read of it: {@code <kind>.<namespace>.<name>}. */
    public final String textKey(String kind) {
        return kind + "." + (isForeign() ? id : "wyverncraft:" + id).replace(':', '.').replace('/', '.');
    }

    @Override
    public final int compareTo(T other) {
        Named<T> one = other;
        return order == one.order ? id.compareTo(one.id) : Integer.compare(order, one.order);
    }

    @Override
    public final String toString() {
        return id;
    }
}
