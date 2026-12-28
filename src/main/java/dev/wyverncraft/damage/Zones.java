package dev.wyverncraft.damage;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.beast.rules.BodyPart;
import dev.wyverncraft.damage.rules.Element;
import dev.wyverncraft.damage.rules.HitZones;
import dev.wyverncraft.damage.rules.PhysicalType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;

/** The hit zones of each creature, read from {@code data/wyverncraft/data_maps/entity_type/hit_zones.json}. Clients know them too, for the wheel. */
public final class Zones {
    /** All the zones of a part side by side: {@code {"severing": 75, "fire": 30}}. */
    private static final Codec<HitZones> PART = Codec.unboundedMap(Codec.STRING, Codec.floatRange(0, 100))
            .comapFlatMap(Zones::read, Zones::write);
    /** Any name: a species may have horns or wings. */
    private static final Codec<BodyPart> KIND = Codec.STRING.comapFlatMap(name -> BodyPart.isName(name) ? DataResult.success(new BodyPart(name))
            : DataResult.error(() -> "Not a name for a part, only a-z, 0-9 and _: " + name), BodyPart::name);
    static final Codec<Map<BodyPart, HitZones>> CODEC = Codec.unboundedMap(KIND, PART);
    private static final DataMapType<EntityType<?>, Map<BodyPart, HitZones>> MAP =
            DataMapType.builder(Wyverncraft.id("hit_zones"), Registries.ENTITY_TYPE, CODEC).synced(CODEC, false).build();
    private static final HitZones FIREPROOF = withoutFire(HitZones.DEFAULT);

    private Zones() {}

    public static void register(RegisterDataMapTypesEvent event) {
        event.register(MAP);
    }

    public static HitZones of(Entity creature, BodyPart part) {
        var parts = BuiltInRegistries.ENTITY_TYPE.wrapAsHolder(creature.getType()).getData(MAP);
        HitZones zones = parts == null ? null : parts.getOrDefault(part, parts.get(BodyPart.BODY));
        return zones != null ? zones : creature.fireImmune() ? FIREPROOF : HitZones.DEFAULT;
    }

    /** How a blow that is not one of our attacks hurts. */
    public static PhysicalType type(DamageSource source) {
        if (source.getDirectEntity() instanceof AbstractArrow) {
            return PhysicalType.PIERCING;
        }
        ItemStack weapon = source.isDirect() ? source.getWeaponItem() : null;
        return weapon != null && (weapon.is(ItemTags.SWORDS) || weapon.is(ItemTags.AXES))
                ? PhysicalType.SEVERING : PhysicalType.CRUSHING;
    }

    private static DataResult<HitZones> read(Map<String, Float> values) {
        Map<PhysicalType, Float> physical = new EnumMap<>(PhysicalType.class);
        Map<Element, Float> elements = new EnumMap<>(Element.class);
        Map<String, Float> left = new HashMap<>(values);
        for (PhysicalType type : PhysicalType.values()) {
            Float value = left.remove(Names.of(type));
            if (value != null) physical.put(type, value);
        }
        for (Element element : Element.values()) {
            Float value = left.remove(Names.of(element));
            if (value != null) elements.put(element, value);
        }
        return left.isEmpty() ? DataResult.success(new HitZones(physical, elements))
                : DataResult.error(() -> "Unknown hit zones " + left.keySet());
    }

    private static Map<String, Float> write(HitZones zones) {
        Map<String, Float> values = new HashMap<>();
        zones.physical().forEach((type, value) -> values.put(Names.of(type), value));
        zones.elements().forEach((element, value) -> values.put(Names.of(element), value));
        return values;
    }

    private static HitZones withoutFire(HitZones zones) {
        Map<Element, Float> elements = new HashMap<>(zones.elements());
        elements.remove(Element.FIRE);
        return new HitZones(zones.physical(), elements);
    }
}
