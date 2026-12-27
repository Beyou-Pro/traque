package dev.wyverncraft.damage;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.armour.Armour;
import dev.wyverncraft.armour.rules.SkillParameter;
import dev.wyverncraft.combat.rules.GuardStrength;
import dev.wyverncraft.damage.rules.Edge;
import dev.wyverncraft.damage.rules.Element;
import dev.wyverncraft.damage.rules.PhysicalType;
import dev.wyverncraft.damage.rules.Sharpness;
import dev.wyverncraft.damage.rules.WeaponStats;
import dev.wyverncraft.equipment.Equipment;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

/** What an item is worth as a weapon. */
public final class Weapons {
    public static final TagKey<Item> GREATSWORDS = TagKey.create(Registries.ITEM, Wyverncraft.id("greatswords"));
    /** For a weapon that says nothing about itself. */
    public static final WeaponStats ORDINARY = new WeaponStats(100, PhysicalType.SEVERING, Optional.empty(), 0);

    private static final Codec<Float> STRENGTH = Codec.FLOAT.validate(value -> Float.isFinite(value) && value >= 0
            ? DataResult.success(value) : DataResult.error(() -> "Must be a number, 0 or more: " + value));
    private static final Codec<Float> AFFINITY = Codec.FLOAT.flatXmap(Weapons::clamp, Weapons::clamp);
    private static final Codec<WeaponStats.Charge> CHARGE = RecordCodecBuilder.create(fields -> fields.group(
            Names.codec(Element.values()).fieldOf("type").forGetter(WeaponStats.Charge::type),
            STRENGTH.fieldOf("value").forGetter(WeaponStats.Charge::value)).apply(fields, WeaponStats.Charge::new));
    static final Codec<WeaponStats> CODEC = RecordCodecBuilder.create(fields -> fields.group(
            STRENGTH.fieldOf("raw").forGetter(WeaponStats::raw),
            Names.codec(PhysicalType.values()).optionalFieldOf("type", PhysicalType.SEVERING).forGetter(WeaponStats::type),
            CHARGE.optionalFieldOf("element").forGetter(WeaponStats::element),
            AFFINITY.optionalFieldOf("affinity", 0f).forGetter(WeaponStats::affinity),
            Names.codec(WeaponStats.Scale.values()).optionalFieldOf("scale", WeaponStats.Scale.GREATSWORD_V1).forGetter(WeaponStats::scale)).apply(fields, WeaponStats::new));

    static final StreamCodec<ByteBuf, WeaponStats> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.FLOAT, WeaponStats::raw,
            Names.streamCodec(PhysicalType.values()), WeaponStats::type,
            ByteBufCodecs.optional(StreamCodec.composite(Names.streamCodec(Element.values()), WeaponStats.Charge::type,
                    ByteBufCodecs.FLOAT, WeaponStats.Charge::value, WeaponStats.Charge::new)), WeaponStats::element,
            ByteBufCodecs.FLOAT, WeaponStats::affinity,
            Names.streamCodec(WeaponStats.Scale.values()), WeaponStats::scale,
            WeaponStats::new);

    /** Far above any use, and low enough for every sum. */
    private static final int MOST_POINTS = 10000;
    static final Codec<Edge> EDGE_CODEC = Codec.INT.listOf().comapFlatMap(Weapons::readEdge, Edge::points);
    static final StreamCodec<ByteBuf, Edge> EDGE_STREAM_CODEC = ByteBufCodecs.VAR_INT
            .apply(ByteBufCodecs.list(Sharpness.values().length)).map(Edge::new, Edge::points);

    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, Wyverncraft.ID);
    public static final Supplier<DataComponentType<WeaponStats>> STATS = COMPONENTS.registerComponentType("weapon_stats",
            type -> type.persistent(CODEC).networkSynchronized(STREAM_CODEC));

    public static final Supplier<DataComponentType<Edge>> EDGE = COMPONENTS.registerComponentType("edge",
            type -> type.persistent(EDGE_CODEC).networkSynchronized(EDGE_STREAM_CODEC));
    /** What {@link SkillParameter#EDGE_POINTS} reveals, from RED on. Without it, the best level of the weapon goes on. */
    public static final Supplier<DataComponentType<List<Integer>>> HIDDEN_EDGE = COMPONENTS.registerComponentType("hidden_edge",
            type -> type.persistent(Codec.intRange(0, MOST_POINTS).sizeLimitedListOf(Sharpness.values().length))
                    .networkSynchronized(ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(Sharpness.values().length))));
    /** Points lost since the last sharpening. Read it with {@link #edgeLost}: anybody can write anything here. */
    public static final Supplier<DataComponentType<Integer>> EDGE_LOST = COMPONENTS.registerComponentType("edge_lost",
            type -> type.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT));

    private static final Codec<GuardStrength> GUARD_CODEC = RecordCodecBuilder.<GuardStrength>create(fields -> fields.group(
            STRENGTH.fieldOf("weak").forGetter(GuardStrength::weak),
            STRENGTH.fieldOf("medium").forGetter(GuardStrength::medium)).apply(fields, GuardStrength::new))
            .validate(guard -> guard.weak() <= guard.medium() ? DataResult.success(guard)
                    : DataResult.error(() -> "The weak threshold is above the medium one: " + guard));
    public static final Supplier<DataComponentType<GuardStrength>> GUARD = COMPONENTS.registerComponentType("guard",
            type -> type.persistent(GUARD_CODEC).networkSynchronized(StreamCodec.composite(
                    ByteBufCodecs.FLOAT, GuardStrength::weak, ByteBufCodecs.FLOAT, GuardStrength::medium, GuardStrength::new)));

    private Weapons() {}

    public static void register(IEventBus modBus) {
        COMPONENTS.register(modBus);
    }

    private static DataResult<Float> clamp(float affinity) {
        return Float.isFinite(affinity) ? DataResult.success(Math.clamp(affinity, -100, 100))
                : DataResult.error(() -> "Must be a number: " + affinity);
    }

    public static WeaponStats stats(ItemStack stack) {
        return stack.getOrDefault(STATS.get(), ORDINARY);
    }

    public static GuardStrength guard(ItemStack stack) {
        return stack.getOrDefault(GUARD.get(), GuardStrength.ORDINARY);
    }

    private static DataResult<Edge> readEdge(List<Integer> points) {
        int levels = Sharpness.values().length;
        boolean right = !points.isEmpty() && points.size() <= levels && points.stream().allMatch(length -> length >= 0 && length <= MOST_POINTS)
                && points.stream().anyMatch(length -> length > 0);
        return right ? DataResult.success(new Edge(points)) : DataResult.error(() -> "An edge is a list of 1 to " + levels
                + " lengths from 0 to " + MOST_POINTS + ", not all 0: " + points);
    }

    public static Edge edge(ItemStack stack) {
        return stack.getOrDefault(EDGE.get(), Edge.ORDINARY);
    }

    public static int edgeLost(ItemStack stack) {
        return Math.clamp(stack.getOrDefault(EDGE_LOST.get(), 0), 0, edge(stack).max());
    }

    /** The edge of the equipped weapon, with what the skills of the player reveal. */
    public static Edge edge(Player player) {
        ItemStack weapon = Equipment.weapon(player);
        return edge(weapon).with((int) Armour.worn(player).value(SkillParameter.EDGE_POINTS), weapon.getOrDefault(HIDDEN_EDGE.get(), List.of()));
    }

    public static int edgeLost(Player player) {
        return Math.clamp(Equipment.weapon(player).getOrDefault(EDGE_LOST.get(), 0), 0, edge(player).max());
    }

    public static boolean isGreatsword(ItemStack stack) {
        return stack.is(GREATSWORDS);
    }
}
