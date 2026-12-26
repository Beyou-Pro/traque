package dev.traque.damage;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.traque.Traque;
import dev.traque.damage.rules.Element;
import dev.traque.damage.rules.PhysicalType;
import dev.traque.damage.rules.WeaponStats;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Optional;
import java.util.function.Supplier;

/** What an item is worth as a weapon. */
public final class Weapons {
    public static final TagKey<Item> GREATSWORDS = TagKey.create(Registries.ITEM, Traque.id("greatswords"));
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
            AFFINITY.optionalFieldOf("affinity", 0f).forGetter(WeaponStats::affinity)).apply(fields, WeaponStats::new));

    static final StreamCodec<ByteBuf, WeaponStats> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.FLOAT, WeaponStats::raw,
            Names.streamCodec(PhysicalType.values()), WeaponStats::type,
            ByteBufCodecs.optional(StreamCodec.composite(Names.streamCodec(Element.values()), WeaponStats.Charge::type,
                    ByteBufCodecs.FLOAT, WeaponStats.Charge::value, WeaponStats.Charge::new)), WeaponStats::element,
            ByteBufCodecs.FLOAT, WeaponStats::affinity,
            WeaponStats::new);

    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, Traque.ID);
    public static final Supplier<DataComponentType<WeaponStats>> STATS = COMPONENTS.registerComponentType("weapon_stats",
            type -> type.persistent(CODEC).networkSynchronized(STREAM_CODEC));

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

    public static boolean isGreatsword(ItemStack stack) {
        return stack.is(GREATSWORDS);
    }
}
