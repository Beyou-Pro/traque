package dev.wyverncraft.hunt.rules;

import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

/** Hunters who hunt together, the leader first. Somebody without a party hunts as a party of one, see {@link #alone}. */
public record Party(UUID id, List<UUID> members) {
    public static final int MOST = 8;

    public Party {
        members = List.copyOf(members);
        if (members.isEmpty() || members.size() > MOST || members.stream().distinct().count() != members.size()) {
            throw new IllegalArgumentException("A party of " + members);
        }
    }

    public static Party alone(UUID hunter) {
        return new Party(hunter, List.of(hunter));
    }

    public UUID leader() {
        return members.getFirst();
    }

    public boolean has(UUID hunter) {
        return members.contains(hunter);
    }

    public boolean isFull() {
        return members.size() >= MOST;
    }

    public Party with(UUID hunter) {
        return new Party(id, Stream.concat(members.stream(), Stream.of(hunter)).toList());
    }

    /** The next one leads when the leader goes. Not for the last member. */
    public Party without(UUID hunter) {
        return new Party(id, members.stream().filter(member -> !member.equals(hunter)).toList());
    }

    public Party ledBy(UUID hunter) {
        return new Party(id, Stream.concat(Stream.of(hunter), members.stream().filter(member -> !member.equals(hunter))).toList());
    }
}
