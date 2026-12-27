package dev.wyverncraft.hunt.rules;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** One beast reserved to the hunters of one party. Who they are does not change any more, except when one gives up. */
public final class Hunt {
    /** The longest one, then how long nobody may be there. */
    public static final int TICKS = 25 * 60 * 20, ABSENT_TICKS = 120 * 20;
    /** Being there this long is enough to be rewarded, without any blow. */
    public static final int PRESENT_TICKS = 20 * 20;

    /** The part that one hunter takes in it. */
    public record Share(boolean struck, int presentTicks) {
        public static final Share NONE = new Share(false, 0);

        public boolean isRewarded() {
            return struck || presentTicks >= PRESENT_TICKS;
        }
    }

    public enum Outcome {GOES_ON, OUT_OF_TIME, LEFT_ALONE}

    /** Where the beast lives: hunters further than its territory are not there. */
    public record Place(String dimension, double x, double z) {}

    private final UUID beast;
    /** Its entity type. */
    private final String species;
    private final Place place;
    private final Map<UUID, Share> hunters;
    private int ticksLeft, absentTicks;

    public Hunt(UUID beast, String species, Place place, Collection<UUID> hunters) {
        this(beast, species, place, noShare(hunters), TICKS, 0);
    }

    /** One that was saved. */
    public Hunt(UUID beast, String species, Place place, Map<UUID, Share> hunters, int ticksLeft, int absentTicks) {
        this.beast = beast;
        this.species = species;
        this.place = place;
        this.hunters = new LinkedHashMap<>(hunters);
        this.ticksLeft = ticksLeft;
        this.absentTicks = absentTicks;
    }

    private static Map<UUID, Share> noShare(Collection<UUID> hunters) {
        Map<UUID, Share> shares = new LinkedHashMap<>();
        hunters.forEach(hunter -> shares.put(hunter, Share.NONE));
        return shares;
    }

    public UUID beast() {
        return beast;
    }

    public String species() {
        return species;
    }

    public Place place() {
        return place;
    }

    public Map<UUID, Share> hunters() {
        return hunters;
    }

    public int ticksLeft() {
        return ticksLeft;
    }

    public int absentTicks() {
        return absentTicks;
    }

    public boolean has(UUID hunter) {
        return hunters.containsKey(hunter);
    }

    public void struck(UUID hunter) {
        hunters.computeIfPresent(hunter, (id, share) -> new Share(true, share.presentTicks()));
    }

    /** @return whether nobody is left */
    public boolean giveUp(UUID hunter) {
        hunters.remove(hunter);
        return hunters.isEmpty();
    }

    /** @param present those who are on the territory right now */
    public Outcome tick(Set<UUID> present) {
        ticksLeft--;
        absentTicks = present.isEmpty() ? absentTicks + 1 : 0;
        present.forEach(hunter -> hunters.computeIfPresent(hunter, (id, share) -> new Share(share.struck(), share.presentTicks() + 1)));
        return ticksLeft <= 0 ? Outcome.OUT_OF_TIME : absentTicks >= ABSENT_TICKS ? Outcome.LEFT_ALONE : Outcome.GOES_ON;
    }

    /** Those who get something when the beast falls now. */
    public List<UUID> rewarded() {
        List<UUID> rewarded = new ArrayList<>();
        hunters.forEach((hunter, share) -> {
            if (share.isRewarded()) rewarded.add(hunter);
        });
        return rewarded;
    }
}
