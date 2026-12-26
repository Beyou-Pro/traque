package dev.traque.damage;

import com.mojang.serialization.Codec;
import dev.traque.Traque;
import dev.traque.beast.rules.BodyPart;
import dev.traque.damage.rules.HitZones;
import dev.traque.damage.rules.PhysicalType;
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

import java.util.Map;

/** The hit zones of each creature, read from {@code data/traque/data_maps/entity_type/hit_zones.json}. Known by the server only. */
public final class Zones {
    /** All the zones of a part side by side: {@code {"severing": 75, "crushing": 60}}. */
    private static final Codec<HitZones> PART = Codec.unboundedMap(Names.codec(PhysicalType.values()), Codec.floatRange(0, 100))
            .xmap(HitZones::new, HitZones::physical);
    static final Codec<Map<BodyPart, HitZones>> CODEC = Codec.unboundedMap(Names.codec(BodyPart.values()), PART);
    private static final DataMapType<EntityType<?>, Map<BodyPart, HitZones>> MAP =
            DataMapType.builder(Traque.id("hit_zones"), Registries.ENTITY_TYPE, CODEC).build();

    private Zones() {}

    public static void register(RegisterDataMapTypesEvent event) {
        event.register(MAP);
    }

    public static HitZones of(Entity creature, BodyPart part) {
        var parts = BuiltInRegistries.ENTITY_TYPE.wrapAsHolder(creature.getType()).getData(MAP);
        HitZones zones = parts == null ? null : parts.getOrDefault(part, parts.get(BodyPart.BODY));
        return zones != null ? zones : HitZones.DEFAULT;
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
}
