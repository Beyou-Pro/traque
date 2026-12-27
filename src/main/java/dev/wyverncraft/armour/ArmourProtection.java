package dev.wyverncraft.armour;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.armour.rules.Protection;
import dev.wyverncraft.armour.rules.Worn;
import dev.wyverncraft.damage.Names;
import dev.wyverncraft.damage.Strike;
import dev.wyverncraft.damage.rules.Element;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.Map;

/** Applies defence and resistances to what players take. */
@EventBusSubscriber(modid = Wyverncraft.ID)
final class ArmourProtection {
    /** Damage types of each element: {@code wyverncraft:element/fire} and so on. */
    private static final Map<Element, TagKey<DamageType>> TYPES = new EnumMap<>(Element.class);

    static {
        for (Element element : Element.values()) {
            TYPES.put(element, TagKey.create(Registries.DAMAGE_TYPE, Wyverncraft.id("element/" + Names.of(element))));
        }
    }

    private ArmourProtection() {}

    /**
     * On what the guard, the armour of the game, its potions and its enchantments have let through. Before those who only look
     * at the final damage, like the dummy that never kills.
     */
    @SubscribeEvent(priority = EventPriority.HIGH)
    static void onDamage(LivingDamageEvent.Pre event) {
        DamageSource source = event.getSource();
        if (!(event.getEntity() instanceof ServerPlayer player) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return;
        }
        Worn worn = Armour.worn(player);
        if (worn == Worn.NOTHING) {
            return;
        }
        Element element = element(source);
        // Falling, drowning and burning go around the plates, but fire resistance still helps against the flames.
        event.setNewDamage(event.getNewDamage() * Protection.of(source.is(DamageTypeTags.BYPASSES_ARMOR) ? 0 : worn.defence(),
                element == null ? 0 : worn.resistance(element), elementalPart(source)));
    }

    @Nullable
    private static Element element(DamageSource source) {
        if (source instanceof Strike strike) {
            return strike.element;
        }
        for (var type : TYPES.entrySet()) {
            if (source.is(type.getValue())) {
                return type.getKey();
            }
        }
        return null;
    }

    /** The blow of another hunter is mostly physical. A damage type is of its element as a whole. */
    private static float elementalPart(DamageSource source) {
        return source instanceof Strike strike ? strike.damage.elemental() / Math.max(strike.damage.total(), 0.1f) : 1;
    }
}
