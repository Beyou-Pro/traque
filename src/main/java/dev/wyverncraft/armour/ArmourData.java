package dev.wyverncraft.armour;

import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.Decoder;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.wyverncraft.armour.rules.ArmourGroup;
import dev.wyverncraft.armour.rules.ArmourPiece;
import dev.wyverncraft.armour.rules.ArmourSet;
import dev.wyverncraft.armour.rules.Condition;
import dev.wyverncraft.armour.rules.Jewel;
import dev.wyverncraft.armour.rules.Named;
import dev.wyverncraft.armour.rules.Reinforcement;
import dev.wyverncraft.armour.rules.Skill;
import dev.wyverncraft.armour.rules.SkillFamily;
import dev.wyverncraft.armour.rules.SkillParameter;
import dev.wyverncraft.armour.rules.Socket;
import dev.wyverncraft.damage.Names;
import dev.wyverncraft.damage.rules.Element;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/** How the armour and the skills are written, in files, on items and in packets. An error says which field is wrong. */
final class ArmourData {
    /** Far above any use, and low enough for every sum. */
    private static final int MOST_DEFENCE = 1000, MOST_LEVELS = 100, MOST_POINTS = 100000;
    private static final int MOST_SOCKETS = 3;
    /** The first files said the bonuses of a set, that add up. These say its tiers, that replace each other. */
    private static final int SET_VERSION = 2;

    private static final Codec<String> ID = ResourceLocation.CODEC.xmap(ResourceLocation::toString, ResourceLocation::parse);
    private static final Codec<Map<String, Integer>> LEVELS = named("skills", Codec.unboundedMap(ID, Codec.intRange(1, MOST_LEVELS)));
    private static final StreamCodec<ByteBuf, Map<String, Integer>> LEVELS_STREAM =
            ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.VAR_INT);
    private static final Codec<SkillFamily> FAMILY = Names.codec(SkillFamily.values());
    private static final Codec<Integer> TIER = named("tier", Codec.intRange(1, Socket.MOST_TIER));

    private static final Codec<Socket> SOCKET = RecordCodecBuilder.create(fields -> fields.group(
            named("kind", FAMILY).fieldOf("kind").forGetter(Socket::kind),
            TIER.fieldOf("tier").forGetter(Socket::tier)).apply(fields, Socket::new));

    static final Codec<ArmourPiece> PIECE = RecordCodecBuilder.create(fields -> fields.group(
            named("defence", Codec.intRange(0, MOST_DEFENCE)).optionalFieldOf("defence", 0).forGetter(ArmourPiece::defence),
            named("resistances", Codec.unboundedMap(Names.codec(Element.values()), Codec.intRange(-100, 100)))
                    .optionalFieldOf("resistances", Map.of()).forGetter(ArmourPiece::resistances),
            LEVELS.optionalFieldOf("skills", Map.of()).forGetter(ArmourPiece::skills),
            named("set", ID).optionalFieldOf("set").forGetter(ArmourPiece::set),
            named("groups", ID.listOf()).optionalFieldOf("groups", List.of()).forGetter(ArmourPiece::groups),
            named("sockets", SOCKET.sizeLimitedListOf(MOST_SOCKETS)).optionalFieldOf("sockets", List.of()).forGetter(ArmourPiece::sockets))
            .apply(fields, ArmourPiece::new));
    static final StreamCodec<ByteBuf, ArmourPiece> PIECE_STREAM = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, ArmourPiece::defence,
            ByteBufCodecs.map(HashMap::new, Names.streamCodec(Element.values()), ByteBufCodecs.VAR_INT), ArmourPiece::resistances,
            LEVELS_STREAM, ArmourPiece::skills,
            ByteBufCodecs.optional(ByteBufCodecs.STRING_UTF8), ArmourPiece::set,
            ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), ArmourPiece::groups,
            StreamCodec.composite(Names.streamCodec(SkillFamily.values()), Socket::kind, ByteBufCodecs.VAR_INT, Socket::tier, Socket::new)
                    .apply(ByteBufCodecs.list()), ArmourPiece::sockets,
            ArmourPiece::new);

    static final Codec<Jewel> JEWEL = RecordCodecBuilder.create(fields -> fields.group(
            named("kind", FAMILY).fieldOf("kind").forGetter(Jewel::kind),
            TIER.fieldOf("tier").forGetter(Jewel::tier),
            LEVELS.fieldOf("skills").forGetter(Jewel::skills)).apply(fields, Jewel::new));
    static final StreamCodec<ByteBuf, Jewel> JEWEL_STREAM = StreamCodec.composite(
            Names.streamCodec(SkillFamily.values()), Jewel::kind, ByteBufCodecs.VAR_INT, Jewel::tier, LEVELS_STREAM, Jewel::skills, Jewel::new);

    static final Codec<Reinforcement> REINFORCEMENT = RecordCodecBuilder.create(fields -> fields.group(
            named("defence", Codec.intRange(1, MOST_DEFENCE)).fieldOf("defence").forGetter(Reinforcement::defence),
            named("points", Codec.intRange(1, MOST_POINTS).listOf(1, MOST_LEVELS).validate(ArmourData::rising)).fieldOf("points")
                    .forGetter(Reinforcement::points)).apply(fields, Reinforcement::new));
    static final StreamCodec<ByteBuf, Reinforcement> REINFORCEMENT_STREAM = StreamCodec.composite(ByteBufCodecs.VAR_INT, Reinforcement::defence,
            ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list()), Reinforcement::points, Reinforcement::new);
    /** Not checked here: {@link Reinforcement#clamp} does it, with what the piece allows. */
    static final Codec<Reinforcement.State> REINFORCED = RecordCodecBuilder.create(fields -> fields.group(
            Codec.INT.fieldOf("level").forGetter(Reinforcement.State::level),
            Codec.INT.optionalFieldOf("credit", 0).forGetter(Reinforcement.State::credit)).apply(fields, Reinforcement.State::new));
    static final StreamCodec<ByteBuf, Reinforcement.State> REINFORCED_STREAM = StreamCodec.composite(ByteBufCodecs.VAR_INT,
            Reinforcement.State::level, ByteBufCodecs.VAR_INT, Reinforcement.State::credit, Reinforcement.State::new);

    /** Asked at each reading: other mods add some while the game loads. */
    private static final Codec<SkillParameter> PARAMETER = called(SkillParameter::of, SkillParameter::all);
    /** What a level can say: the parameters that always count, and under each condition those that only count then. */
    private static final Codec<Named<?>> LEVEL_KEY = called(id -> {
        SkillParameter parameter = SkillParameter.of(id);
        return parameter != null ? parameter : Condition.of(id) == Condition.ALWAYS ? null : Condition.of(id);
    }, () -> Stream.<Named<?>>concat(SkillParameter.all().stream(), conditions().stream()).toList());
    private static final Codec<Map<SkillParameter, Float>> CHANGES = Codec.dispatchedMap(PARAMETER, ArmourData::change);
    /** Flat, like the first files: {@code {"raw": 3, "full_health": {"raw": 5}}}. */
    private static final Codec<Map<Condition, Map<SkillParameter, Float>>> LEVEL = Codec.<Named<?>, Object>dispatchedMap(LEVEL_KEY,
            key -> key instanceof SkillParameter parameter ? change(parameter) : named(key.id, CHANGES))
            .xmap(ArmourData::readLevel, ArmourData::writeLevel).validate(ArmourData::timed);

    private static final Codec<Skill> SKILL_NOW = RecordCodecBuilder.create(fields -> fields.group(
            named("family", FAMILY).fieldOf("family").forGetter(Skill::family),
            named("levels", LEVEL.listOf(1, MOST_LEVELS)).fieldOf("levels").forGetter(Skill::levels)).apply(fields, Skill::new));
    /** Of 0.8.0 and 0.9.0: only a highest level, that does nothing by itself. All the skills came from the armour then. */
    private static final Codec<Skill> SKILL_THEN = Codec.intRange(1, MOST_LEVELS).fieldOf("max_level")
            .xmap(most -> new Skill(SkillFamily.ARMOUR, Collections.nCopies(most, Map.of())), Skill::maxLevel).codec();
    static final Codec<Skill> SKILL = versions("levels", SKILL_NOW, SKILL_THEN, skill -> false);

    /** The talisman counted too when these were written. */
    private static final Codec<ArmourSet> SET_THEN = named("bonuses", tier(6).listOf()).optionalFieldOf("bonuses", List.of())
            .xmap(tiers -> new ArmourSet(tiers, false), ArmourSet::tiers).codec();
    private static final Codec<ArmourSet> SET_NOW = RecordCodecBuilder.create(fields -> fields.group(
            named("version", Codec.intRange(SET_VERSION, SET_VERSION)).fieldOf("version").forGetter(set -> SET_VERSION),
            named("tiers", tier(5).listOf().validate(ArmourData::distinct)).fieldOf("tiers").forGetter(ArmourSet::tiers))
            .apply(fields, (version, tiers) -> new ArmourSet(tiers, true)));
    static final Codec<ArmourSet> SET = versions("version", SET_NOW, SET_THEN, set -> !set.replacing());

    static final Codec<ArmourGroup> GROUP = RecordCodecBuilder.create(fields -> fields.group(
            named("pieces", Codec.intRange(1, 5)).fieldOf("pieces").forGetter(ArmourGroup::pieces),
            LEVELS.fieldOf("skills").forGetter(ArmourGroup::skills)).apply(fields, ArmourGroup::new));

    private ArmourData() {}

    private static Codec<ArmourSet.Tier> tier(int mostPieces) {
        return RecordCodecBuilder.create(fields -> fields.group(
                named("pieces", Codec.intRange(2, mostPieces)).fieldOf("pieces").forGetter(ArmourSet.Tier::pieces),
                LEVELS.fieldOf("skills").forGetter(ArmourSet.Tier::skills)).apply(fields, ArmourSet.Tier::new));
    }

    private static DataResult<List<ArmourSet.Tier>> distinct(List<ArmourSet.Tier> tiers) {
        return tiers.stream().map(ArmourSet.Tier::pieces).distinct().count() == tiers.size() ? DataResult.success(tiers)
                : DataResult.error(() -> "two of them need the same number of pieces");
    }

    private static List<Condition> conditions() {
        return Condition.all().stream().filter(condition -> condition != Condition.ALWAYS).toList();
    }

    /** @param known for the error, all that {@code of} can find */
    private static <T extends Named<?>> Codec<T> called(Function<String, T> of, Supplier<List<T>> known) {
        return Codec.STRING.comapFlatMap(id -> Optional.ofNullable(of.apply(id)).map(DataResult::success)
                .orElseGet(() -> DataResult.error(() -> "Unknown name \"" + id + "\", expected one of " + known.get())), value -> value.id);
    }

    private static Codec<Float> change(SkillParameter parameter) {
        return Codec.FLOAT.validate(value -> value >= parameter.least && value <= parameter.most ? DataResult.success(value)
                : DataResult.error(() -> parameter + " must be from " + parameter.least + " to " + parameter.most + ": " + value));
    }

    @SuppressWarnings("unchecked")
    private static Map<Condition, Map<SkillParameter, Float>> readLevel(Map<Named<?>, Object> written) {
        Map<Condition, Map<SkillParameter, Float>> level = new TreeMap<>();
        written.forEach((key, value) -> {
            if (key instanceof SkillParameter parameter) {
                level.computeIfAbsent(Condition.ALWAYS, any -> new TreeMap<>()).put(parameter, (Float) value);
            } else {
                level.put((Condition) key, (Map<SkillParameter, Float>) value);
            }
        });
        return level;
    }

    private static Map<Named<?>, Object> writeLevel(Map<Condition, Map<SkillParameter, Float>> level) {
        Map<Named<?>, Object> written = new LinkedHashMap<>();
        level.forEach((condition, changes) -> {
            if (condition == Condition.ALWAYS) {
                written.putAll(changes);
            } else {
                written.put(condition, changes);
            }
        });
        return written;
    }

    private static DataResult<Map<Condition, Map<SkillParameter, Float>>> timed(Map<Condition, Map<SkillParameter, Float>> level) {
        for (var part : level.entrySet()) {
            if (part.getKey().isTimed() != part.getValue().getOrDefault(SkillParameter.SECONDS, 0f) > 0) {
                return DataResult.error(() -> part.getKey().isTimed() ? part.getKey() + " needs its seconds"
                        : "seconds only go with what ends by itself, not with " + part.getKey());
            }
        }
        return DataResult.success(level);
    }

    private static DataResult<List<Integer>> rising(List<Integer> points) {
        return IntStream.range(1, points.size()).allMatch(i -> points.get(i) > points.get(i - 1)) ? DataResult.success(points)
                : DataResult.error(() -> "each level needs more than the one before: " + points);
    }

    /** The errors of the game do not say where they are. */
    private static <A> Codec<A> named(String field, Codec<A> codec) {
        return Codec.of(codec, new Decoder<>() {
            @Override
            public <T> DataResult<Pair<A, T>> decode(DynamicOps<T> ops, T input) {
                return codec.decode(ops, input).mapError(error -> field + ": " + error);
            }
        });
    }

    /** The present format where this field is there, the former one elsewhere: that way the error is about the right one. */
    private static <A> Codec<A> versions(String field, Codec<A> now, Codec<A> then, Predicate<A> isOld) {
        return new Codec<>() {
            @Override
            public <T> DataResult<Pair<A, T>> decode(DynamicOps<T> ops, T input) {
                return (ops.get(input, field).isSuccess() ? now : then).decode(ops, input);
            }

            @Override
            public <T> DataResult<T> encode(A value, DynamicOps<T> ops, T prefix) {
                return (isOld.test(value) ? then : now).encode(value, ops, prefix);
            }
        };
    }
}
