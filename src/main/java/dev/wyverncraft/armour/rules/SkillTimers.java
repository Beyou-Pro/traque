package dev.wyverncraft.armour.rules;

import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * What a hunter earned by fighting, as long as it lasts. Both sides count it down with the same rules.
 *
 * @param left ticks left to each {@link Condition#isTimed timed} condition that is true now
 * @param hits swings that landed in a row, up to {@link #LONG_CHAIN}
 * @param rest full stamina: up to {@link #REST_TICKS} it is being earned, above it is
 * @param recharge ticks before {@link Condition#DODGE} can be earned again
 */
public record SkillTimers(Map<Condition, Integer> left, int hits, int rest, int recharge) {
    public static final SkillTimers NONE = new SkillTimers(Map.of(), 0, 0, 0);
    /** Swings in a row for the strong part of the chain. */
    public static final int LONG_CHAIN = 5;
    /** How long the stamina has to stay full, then how long it may be spent before that is lost. */
    public static final int REST_TICKS = 60, GRACE_TICKS = 40;

    public SkillTimers {
        left = left.isEmpty() ? Map.of() : Collections.unmodifiableMap(new EnumMap<>(left));
    }

    /** The condition begins again from the start, if some skill waits for it. */
    public SkillTimers begin(Condition condition, Worn worn) {
        int ticks = worn.ticks(condition);
        if (ticks == 0) {
            return this;
        }
        Map<Condition, Integer> now = copy();
        now.put(condition, ticks);
        return new SkillTimers(now, hits, rest, recharge);
    }

    /** The hunter rolled through a blow. The same timers when no skill waits for it, or when it is too early for another one. */
    public SkillTimers dodge(Worn worn) {
        SkillTimers after = recharge > 0 ? this : begin(Condition.DODGE, worn);
        return after == this ? this : new SkillTimers(after.left, hits, rest, worn.recharge(Condition.DODGE));
    }

    /** A swing of the blade landed. It counts for the next ones. */
    public SkillTimers hit(Worn worn) {
        int more = Math.min(LONG_CHAIN, hits + 1);
        SkillTimers after = begin(more == LONG_CHAIN ? Condition.LONG_CHAIN : Condition.CHAIN, worn);
        if (after == this) {
            return this;
        }
        return new SkillTimers(more == LONG_CHAIN ? after.without(Condition.CHAIN).left : after.left, more, rest, recharge);
    }

    public SkillTimers without(Condition condition) {
        if (!left.containsKey(condition)) {
            return this;
        }
        Map<Condition, Integer> now = copy();
        now.remove(condition);
        return new SkillTimers(now, hits, rest, recharge);
    }

    /**
     * One tick later. What no skill waits for any more is lost.
     *
     * @param full whether no stamina is missing
     */
    public SkillTimers tick(Worn worn, boolean full) {
        Map<Condition, Integer> now = copy();
        now.replaceAll((condition, ticks) -> worn.awaits(condition) ? ticks - 1 : 0);
        now.values().removeIf(ticks -> ticks <= 0);
        boolean chained = now.containsKey(Condition.CHAIN) || now.containsKey(Condition.LONG_CHAIN);
        SkillTimers after = new SkillTimers(now, chained ? hits : 0, worn.awaits(Condition.RESTED) ? rest(full) : 0,
                Math.max(0, recharge - 1));
        return after.equals(this) ? this : after;
    }

    private int rest(boolean full) {
        if (rest > REST_TICKS) {
            return full ? REST_TICKS + GRACE_TICKS : rest - 1 == REST_TICKS ? 0 : rest - 1;
        }
        return !full ? 0 : rest + 1 == REST_TICKS ? REST_TICKS + GRACE_TICKS : rest + 1;
    }

    /** What is true now. */
    public Set<Condition> active() {
        Set<Condition> active = EnumSet.noneOf(Condition.class);
        active.addAll(left.keySet());
        if (rest > REST_TICKS) {
            active.add(Condition.RESTED);
        }
        return active;
    }

    /** Ticks before this ends, or 0 when it is not true. */
    public int left(Condition condition) {
        return condition == Condition.RESTED ? Math.max(0, rest - REST_TICKS) : left.getOrDefault(condition, 0);
    }

    private Map<Condition, Integer> copy() {
        Map<Condition, Integer> copy = new EnumMap<>(Condition.class);
        copy.putAll(left);
        return copy;
    }
}
