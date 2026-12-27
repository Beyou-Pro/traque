package dev.wyverncraft.harm;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.damage.Names;
import dev.wyverncraft.damage.rules.Element;
import dev.wyverncraft.harm.rules.HarmProfile;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.neoforged.neoforge.registries.datamaps.AdvancedDataMapType;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** The profile of each damage type, read from {@code data/wyverncraft/data_maps/damage_type/harm.json}. Known by the server only. */
public final class HarmProfiles {
    private static final Codec<Float> SHARE = Codec.floatRange(0, 1);
    static final Codec<HarmProfile> CODEC = RecordCodecBuilder.<HarmProfile>create(fields -> fields.group(
            Codec.floatRange(0, 1000).optionalFieldOf("scale", HarmProfile.VANILLA_SCALE).forGetter(HarmProfile::scale),
            Codec.unboundedMap(Names.codec(Element.values()), SHARE).optionalFieldOf("elements", Map.of()).forGetter(HarmProfile::elements),
            SHARE.optionalFieldOf("fixed", 0f).forGetter(HarmProfile::fixed),
            Codec.BOOL.optionalFieldOf("fixed_blockable", false).forGetter(HarmProfile::fixedBlockable),
            Names.codec(HarmProfile.Blocking.values()).optionalFieldOf("blocking", HarmProfile.Blocking.NONE).forGetter(HarmProfile::blocking),
            Codec.floatRange(0, 1000).optionalFieldOf("impact", 0f).forGetter(HarmProfile::impact),
            Codec.BOOL.optionalFieldOf("firm", false).forGetter(HarmProfile::firm),
            Codec.BOOL.optionalFieldOf("recoverable", false).forGetter(HarmProfile::recoverable)).apply(fields, HarmProfile::new))
            .validate(HarmProfiles::check);

    /** The id of a damage type beats its tags. Between two tags, the last one of the file wins. */
    private static final DataMapType<DamageType, HarmProfile> MAP = AdvancedDataMapType
            .<HarmProfile, DamageType>builder(Wyverncraft.id("harm"), Registries.DAMAGE_TYPE, CODEC)
            .merger((registry, first, firstValue, second, secondValue) ->
                    first.right().isPresent() && second.left().isPresent() ? firstValue : secondValue).build();

    /** Damage types already reported as unknown. */
    private static final Set<String> REPORTED = new HashSet<>();

    private HarmProfiles() {}

    public static void register(RegisterDataMapTypesEvent event) {
        event.register(MAP);
    }

    public static HarmProfile of(DamageSource source) {
        if (source instanceof HarmSource known) {
            return known.harm();
        }
        HarmProfile profile = source.typeHolder().getData(MAP);
        if (profile != null) {
            return profile;
        }
        if (REPORTED.add(source.typeHolder().getRegisteredName())) {
            Wyverncraft.LOGGER.warn("No harm profile for the damage type {}: it counts as physical, on the scale of the game",
                    source.typeHolder().getRegisteredName());
        }
        return HarmProfile.UNKNOWN;
    }

    private static DataResult<HarmProfile> check(HarmProfile profile) {
        double shares = profile.fixed() + profile.elements().values().stream().mapToDouble(Float::doubleValue).sum();
        return shares <= 1 + 1e-4 ? DataResult.success(profile) : DataResult.error(() -> "The shares of a blow make more than 1: " + shares);
    }
}
