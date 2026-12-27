package dev.wyverncraft.hunt;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.hunt.rules.Hunt;
import dev.wyverncraft.hunt.rules.HunterRank;
import dev.wyverncraft.hunt.rules.Party;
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

    /** @param hunted species already hunted once */
    public record Hunter(String name, long points, Set<String> hunted) {
        static final Hunter UNKNOWN = new Hunter("?", 0, Set.of());

        Hunter named(String name) {
            return new Hunter(name, points, hunted);
        }

        Hunter rewarded(String species, int more) {
            return new Hunter(name, points + more, Stream.concat(hunted.stream(), Stream.of(species)).collect(Collectors.toUnmodifiableSet()));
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

    private static final Codec<Hunter> HUNTER = RecordCodecBuilder.create(fields -> fields.group(
            Codec.STRING.fieldOf("name").forGetter(Hunter::name),
            Codec.LONG.fieldOf("points").forGetter(Hunter::points),
            Codec.STRING.listOf().<Set<String>>xmap(Set::copyOf, List::copyOf).fieldOf("hunted").forGetter(Hunter::hunted)).apply(fields, Hunter::new));
    private static final Codec<Party> PARTY = RecordCodecBuilder.create(fields -> fields.group(
            UUIDUtil.CODEC.fieldOf("id").forGetter(Party::id),
            UUIDUtil.CODEC.listOf(1, Party.MOST).fieldOf("members").forGetter(Party::members)).apply(fields, Party::new));
    private static final Codec<Hunt.Place> PLACE = RecordCodecBuilder.create(fields -> fields.group(
            Codec.STRING.fieldOf("dimension").forGetter(Hunt.Place::dimension),
            Codec.DOUBLE.fieldOf("x").forGetter(Hunt.Place::x),
            Codec.DOUBLE.fieldOf("z").forGetter(Hunt.Place::z)).apply(fields, Hunt.Place::new));
    private static final Codec<Hunt> HUNT = RecordCodecBuilder.create(fields -> fields.group(
            UUIDUtil.CODEC.fieldOf("beast").forGetter(Hunt::beast),
            Codec.STRING.fieldOf("species").forGetter(Hunt::species),
            PLACE.fieldOf("place").forGetter(Hunt::place),
            Entry.CODEC.listOf().fieldOf("hunters").forGetter(hunt -> hunt.hunters().entrySet().stream()
                    .map(hunter -> new Entry(hunter.getKey(), hunter.getValue())).toList()),
            Codec.INT.fieldOf("left").forGetter(Hunt::ticksLeft),
            Codec.INT.fieldOf("absent").forGetter(Hunt::absentTicks))
            .apply(fields, (beast, species, place, hunters, left, absent) -> new Hunt(beast, species, place, shares(hunters), left, absent)));
    private static final Codec<HuntBook> CODEC = RecordCodecBuilder.create(fields -> fields.group(
            Codec.unboundedMap(UUIDUtil.STRING_CODEC, HUNTER).fieldOf("hunters").forGetter(book -> book.hunters),
            PARTY.listOf().fieldOf("parties").forGetter(book -> List.copyOf(book.parties.values())),
            HUNT.listOf().fieldOf("hunts").forGetter(book -> List.copyOf(book.hunts.values()))).apply(fields, HuntBook::new));

    private final Map<UUID, Hunter> hunters;
    private final Map<UUID, Party> parties = new HashMap<>();
    /** By beast. */
    private final Map<UUID, Hunt> hunts = new HashMap<>();

    private HuntBook(Map<UUID, Hunter> hunters, List<Party> parties, List<Hunt> hunts) {
        this.hunters = new HashMap<>(hunters);
        parties.forEach(party -> this.parties.put(party.id(), party));
        hunts.forEach(hunt -> this.hunts.put(hunt.beast(), hunt));
    }

    private static Map<UUID, Hunt.Share> shares(List<Entry> hunters) {
        Map<UUID, Hunt.Share> shares = new LinkedHashMap<>();
        hunters.forEach(entry -> shares.put(entry.id, entry.share));
        return shares;
    }

    public static HuntBook of(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new Factory<>(() -> new HuntBook(Map.of(), List.of(), List.of()), HuntBook::load), NAME);
    }

    /** What cannot be read is told in the log and left out. */
    public static HuntBook load(CompoundTag tag, HolderLookup.Provider registries) {
        return CODEC.parse(NbtOps.INSTANCE, tag.get(TAG)).resultOrPartial(problem -> Wyverncraft.LOGGER.error("Hunts not read entirely: {}", problem))
                .orElseGet(() -> new HuntBook(Map.of(), List.of(), List.of()));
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

    void reward(UUID id, String species, int points) {
        hunters.put(id, hunter(id).rewarded(species, points));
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
