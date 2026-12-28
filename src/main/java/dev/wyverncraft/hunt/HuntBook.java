package dev.wyverncraft.hunt;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.hunt.rules.Hunt;
import dev.wyverncraft.hunt.rules.HunterRank;
import dev.wyverncraft.hunt.rules.Order;
import dev.wyverncraft.hunt.rules.Party;
import dev.wyverncraft.hunt.rules.Tally;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** The hunters, their parties and their hunts, saved once for the whole server. Also those who are not connected. */
public final class HuntBook extends SavedData {
    private static final String NAME = "wyverncraft_hunts", TAG = "book";

    /**
     * @param hunted  species already hunted once
     * @param tallies by species. Those hunted before anything was counted are missing: see {@link #tally}
     */
    public record Hunter(String name, long points, Set<String> hunted, Map<String, Tally> tallies) {
        static final Hunter UNKNOWN = new Hunter("?", 0, Set.of(), Map.of());

        Hunter named(String name) {
            return new Hunter(name, points, hunted, tallies);
        }

        Hunter rewarded(String species, int more, float height) {
            Map<String, Tally> counted = new HashMap<>(tallies);
            counted.put(species, tally(species).with(height));
            return new Hunter(name, points + more, Stream.concat(hunted.stream(), Stream.of(species)).collect(Collectors.toUnmodifiableSet()), Map.copyOf(counted));
        }

        public Tally tally(String species) {
            return tallies.getOrDefault(species, hunted.contains(species) ? Tally.UNCOUNTED : Tally.NONE);
        }

        public int rank() {
            return HunterRank.of(points);
        }
    }

    private record Entry(UUID id, Hunt.Share share) {
        static final Codec<Entry> CODEC = RecordCodecBuilder.create(fields -> fields.group(
                UUIDUtil.CODEC.fieldOf("id").forGetter(Entry::id),
                Codec.BOOL.fieldOf("struck").forGetter(entry -> entry.share.struck()),
                Codec.INT.fieldOf("present").forGetter(entry -> entry.share.presentTicks()))
                .apply(fields, (id, struck, present) -> new Entry(id, new Hunt.Share(struck, present))));
    }

    private static final Codec<Tally> TALLY = RecordCodecBuilder.create(fields -> fields.group(
            Codec.INT.fieldOf("hunts").forGetter(Tally::hunts),
            Codec.FLOAT.fieldOf("tallest").forGetter(Tally::tallest)).apply(fields, Tally::new));
    private static final Codec<Hunter> HUNTER = RecordCodecBuilder.create(fields -> fields.group(
            Codec.STRING.fieldOf("name").forGetter(Hunter::name),
            Codec.LONG.fieldOf("points").forGetter(Hunter::points),
            Codec.STRING.listOf().<Set<String>>xmap(Set::copyOf, List::copyOf).fieldOf("hunted").forGetter(Hunter::hunted),
            Codec.unboundedMap(Codec.STRING, TALLY).optionalFieldOf("tallies", Map.of()).forGetter(Hunter::tallies)).apply(fields, Hunter::new));
    private static final Codec<Party> PARTY = RecordCodecBuilder.create(fields -> fields.group(
            UUIDUtil.CODEC.fieldOf("id").forGetter(Party::id),
            UUIDUtil.CODEC.listOf(1, Party.MOST).fieldOf("members").forGetter(Party::members)).apply(fields, Party::new));
    private static final Codec<Hunt.Place> PLACE = RecordCodecBuilder.create(fields -> fields.group(
            Codec.STRING.fieldOf("dimension").forGetter(Hunt.Place::dimension),
            Codec.DOUBLE.fieldOf("x").forGetter(Hunt.Place::x),
            Codec.DOUBLE.fieldOf("z").forGetter(Hunt.Place::z)).apply(fields, Hunt.Place::new));
    private static final Codec<Hunt.Terms> TERMS = RecordCodecBuilder.create(fields -> fields.group(
            Codec.STRING.fieldOf("contract").forGetter(Hunt.Terms::contract),
            Codec.INT.fieldOf("ticks").forGetter(Hunt.Terms::ticks),
            Codec.INT.fieldOf("absent").forGetter(Hunt.Terms::absentTicks),
            Codec.INT.fieldOf("faints").forGetter(Hunt.Terms::faints)).apply(fields, Hunt.Terms::new));
    private static final Codec<Hunt> HUNT = RecordCodecBuilder.create(fields -> fields.group(
            UUIDUtil.CODEC.fieldOf("beast").forGetter(Hunt::beast),
            Codec.STRING.fieldOf("species").forGetter(Hunt::species),
            PLACE.fieldOf("place").forGetter(Hunt::place),
            Entry.CODEC.listOf().fieldOf("hunters").forGetter(hunt -> hunt.hunters().entrySet().stream()
                    .map(hunter -> new Entry(hunter.getKey(), hunter.getValue())).toList()),
            Codec.INT.fieldOf("left").forGetter(Hunt::ticksLeft),
            Codec.INT.fieldOf("absent").forGetter(Hunt::absentTicks),
            TERMS.optionalFieldOf("terms", Hunt.Terms.FREE).forGetter(Hunt::terms),
            Codec.INT.optionalFieldOf("faints", 0).forGetter(Hunt::faints))
            .apply(fields, (beast, species, place, hunters, left, absent, terms, faints) ->
                    new Hunt(beast, species, place, terms, shares(hunters), left, absent, faints)));
    private static final Codec<Order> ORDER = RecordCodecBuilder.create(fields -> fields.group(
            UUIDUtil.CODEC.fieldOf("id").forGetter(Order::id),
            Codec.STRING.fieldOf("contract").forGetter(Order::contract),
            PLACE.fieldOf("site").forGetter(Order::site),
            UUIDUtil.CODEC.listOf().fieldOf("hunters").forGetter(Order::hunters),
            Codec.INT.fieldOf("left").forGetter(Order::ticksLeft)).apply(fields, Order::new));
    private static final Codec<HuntBook> CODEC = RecordCodecBuilder.create(fields -> fields.group(
            Codec.unboundedMap(UUIDUtil.STRING_CODEC, HUNTER).fieldOf("hunters").forGetter(book -> book.hunters),
            PARTY.listOf().fieldOf("parties").forGetter(book -> List.copyOf(book.parties.values())),
            HUNT.listOf().fieldOf("hunts").forGetter(book -> List.copyOf(book.hunts.values())),
            ORDER.listOf().optionalFieldOf("orders", List.of()).forGetter(HuntBook::orders),
            Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.STRING.listOf()).optionalFieldOf("rewards", Map.of()).forGetter(book -> book.rewards)).apply(fields, HuntBook::new));

    private final Map<UUID, Hunter> hunters;
    private final Map<UUID, Party> parties = new HashMap<>();
    /** By beast. */
    private final Map<UUID, Hunt> hunts = new HashMap<>();
    private final Map<UUID, Order> orders = new HashMap<>();
    /** The contracts that were won and whose reward each hunter has not taken yet. */
    private final Map<UUID, List<String>> rewards;

    private static HuntBook empty() {
        return new HuntBook(Map.of(), List.of(), List.of(), List.of(), Map.of());
    }

    private HuntBook(Map<UUID, Hunter> hunters, List<Party> parties, List<Hunt> hunts, List<Order> orders, Map<UUID, List<String>> rewards) {
        this.hunters = new HashMap<>(hunters);
        parties.forEach(party -> this.parties.put(party.id(), party));
        hunts.forEach(hunt -> this.hunts.put(hunt.beast(), hunt));
        orders.forEach(order -> this.orders.put(order.id(), order));
        this.rewards = new HashMap<>(rewards);
    }

    private static Map<UUID, Hunt.Share> shares(List<Entry> hunters) {
        Map<UUID, Hunt.Share> shares = new LinkedHashMap<>();
        hunters.forEach(entry -> shares.put(entry.id, entry.share));
        return shares;
    }

    public static HuntBook of(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new Factory<>(HuntBook::empty, HuntBook::load), NAME);
    }

    /** What cannot be read is told in the log and left out. */
    public static HuntBook load(CompoundTag tag, HolderLookup.Provider registries) {
        return CODEC.parse(NbtOps.INSTANCE, tag.get(TAG)).resultOrPartial(problem -> Wyverncraft.LOGGER.error("Hunts not read entirely: {}", problem))
                .orElseGet(HuntBook::empty);
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.put(TAG, CODEC.encodeStart(NbtOps.INSTANCE, this).getOrThrow());
        return tag;
    }

    public Hunter hunter(UUID id) {
        return hunters.getOrDefault(id, Hunter.UNKNOWN);
    }

    void name(UUID id, String name) {
        hunters.put(id, hunter(id).named(name));
        setDirty();
    }

    /** @param height of the beast, in blocks */
    void reward(UUID id, String species, int points, float height) {
        hunters.put(id, hunter(id).rewarded(species, points, height));
        setDirty();
    }

    /** Null for somebody who has none. */
    @Nullable
    public Party party(UUID hunter) {
        return parties.values().stream().filter(party -> party.has(hunter)).findFirst().orElse(null);
    }

    public Party partyOrAlone(UUID hunter) {
        Party party = party(hunter);
        return party == null ? Party.alone(hunter) : party;
    }

    void put(Party party) {
        parties.put(party.id(), party);
        setDirty();
    }

    void remove(Party party) {
        parties.remove(party.id());
        setDirty();
    }

    @Nullable
    public Hunt huntOf(UUID beast) {
        return hunts.get(beast);
    }

    /** The one this hunter takes part in, or null. */
    @Nullable
    public Hunt huntBy(UUID hunter) {
        return hunts.values().stream().filter(hunt -> hunt.has(hunter)).findFirst().orElse(null);
    }

    /** The contract this hunter has taken and whose beast is not there yet, or null. */
    @Nullable
    public Order orderBy(UUID hunter) {
        return orders.values().stream().filter(order -> order.hunters().contains(hunter)).findFirst().orElse(null);
    }

    public List<Order> orders() {
        return List.copyOf(orders.values());
    }

    void put(Order order) {
        orders.put(order.id(), order);
        setDirty();
    }

    void remove(Order order) {
        orders.remove(order.id());
        setDirty();
    }

    /** Whether one of them already has a hunt or a contract. */
    public boolean isBusy(Party party) {
        return party.members().stream().anyMatch(member -> huntBy(member) != null || orderBy(member) != null);
    }

    public List<String> rewards(UUID hunter) {
        return rewards.getOrDefault(hunter, List.of());
    }

    void owe(UUID hunter, String contract) {
        rewards.put(hunter, Stream.concat(rewards(hunter).stream(), Stream.of(contract)).toList());
        setDirty();
    }

    /** Takes the oldest one out of the book, or gives null. */
    @Nullable
    String takeReward(UUID hunter) {
        List<String> owed = rewards(hunter);
        if (owed.isEmpty()) {
            return null;
        }
        if (owed.size() == 1) {
            rewards.remove(hunter);
        } else {
            rewards.put(hunter, owed.subList(1, owed.size()));
        }
        setDirty();
        return owed.getFirst();
    }

    public List<Hunt> hunts() {
        return List.copyOf(hunts.values());
    }

    void open(Hunt hunt) {
        hunts.put(hunt.beast(), hunt);
        setDirty();
    }

    @Nullable
    Hunt close(UUID beast) {
        setDirty();
        return hunts.remove(beast);
    }
}
