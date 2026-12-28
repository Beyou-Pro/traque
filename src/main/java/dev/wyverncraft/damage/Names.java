package dev.wyverncraft.damage;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.beast.rules.BodyPart;
import dev.wyverncraft.damage.rules.Critical;
import dev.wyverncraft.damage.rules.Element;
import dev.wyverncraft.damage.rules.PhysicalType;
import dev.wyverncraft.damage.rules.Sharpness;
import io.netty.buffer.ByteBuf;
import net.minecraft.locale.Language;
import net.minecraft.world.entity.EntityType;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ByIdMap;

import java.util.Arrays;
import java.util.Locale;

/** How the enums of the rules are written: in files, in packets, and to the players. */
public final class Names {
    private Names() {}

    public static String of(Enum<?> value) {
        return value.name().toLowerCase(Locale.ROOT);
    }

    public static <E extends Enum<E>> Codec<E> codec(E[] values) {
        return Codec.STRING.comapFlatMap(name -> Arrays.stream(values).filter(value -> of(value).equals(name)).findFirst()
                .map(DataResult::success).orElseGet(() -> unknown(name, values)), Names::of);
    }

    public static <T> DataResult<T> unknown(String name, Enum<?>[] known) {
        return DataResult.error(() -> "Unknown name \"" + name + "\", expected one of " + Arrays.stream(known).map(Names::of).toList());
    }

    public static <E extends Enum<E>> StreamCodec<ByteBuf, E> streamCodec(E[] values) {
        return ByteBufCodecs.idMapper(ByIdMap.continuous(E::ordinal, values, ByIdMap.OutOfBoundsStrategy.ZERO), E::ordinal);
    }

    public static MutableComponent text(PhysicalType type) {
        return Component.translatable("physical_type.wyverncraft." + of(type));
    }

    public static MutableComponent text(BodyPart part) {
        return Component.translatable("body_part.wyverncraft." + part);
    }

    /** A part of a creature, by its name: the text of its mod, or ours for the ordinary ones. */
    public static MutableComponent part(EntityType<?> creature, String name) {
        String own = "beast_part." + EntityType.getKey(creature).getNamespace() + "." + name;
        return Component.translatable(Language.getInstance().has(own) ? own : "beast_part." + Wyverncraft.ID + "." + name);
    }

    public static MutableComponent text(Critical critical) {
        return Component.translatable("critical.wyverncraft." + of(critical));
    }

    /** In its own colour, like the elements. */
    public static MutableComponent text(Sharpness sharpness) {
        return Component.translatable("sharpness.wyverncraft." + of(sharpness)).withColor(SharpnessColors.of(sharpness));
    }

    /** In its own colour. */
    public static MutableComponent text(Element element) {
        return Component.translatable("element.wyverncraft." + of(element)).withColor(ElementColors.of(element));
    }
}
