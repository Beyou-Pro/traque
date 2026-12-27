package dev.wyverncraft.hunt;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.wyverncraft.Wyverncraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;

/** What a hunt is worth, from {@code data/wyverncraft/data_maps/entity_type/hunter_points.json}: the first of a species, then each other one. */
public record HunterPoints(int first, int again) {
    private static final HunterPoints NONE = new HunterPoints(0, 0);
    private static final Codec<HunterPoints> CODEC = RecordCodecBuilder.create(fields -> fields.group(
            ExtraCodecs.NON_NEGATIVE_INT.fieldOf("first").forGetter(HunterPoints::first),
            ExtraCodecs.NON_NEGATIVE_INT.fieldOf("again").forGetter(HunterPoints::again)).apply(fields, HunterPoints::new));
    private static final DataMapType<EntityType<?>, HunterPoints> MAP =
            DataMapType.builder(Wyverncraft.id("hunter_points"), Registries.ENTITY_TYPE, CODEC).synced(CODEC, false).build();

    public static void register(RegisterDataMapTypesEvent event) {
        event.register(MAP);
    }

    public static HunterPoints of(EntityType<?> species) {
        HunterPoints points = BuiltInRegistries.ENTITY_TYPE.wrapAsHolder(species).getData(MAP);
        return points == null ? NONE : points;
    }
}
