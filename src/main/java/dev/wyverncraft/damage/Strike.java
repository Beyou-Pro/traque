package dev.wyverncraft.damage;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.armour.Armour;
import dev.wyverncraft.armour.Skills;
import dev.wyverncraft.armour.rules.Condition;
import dev.wyverncraft.armour.rules.SkillParameter;
import dev.wyverncraft.armour.rules.Worn;
import dev.wyverncraft.beast.CreaturePart;
import dev.wyverncraft.beast.rules.BodyPart;
import dev.wyverncraft.combat.Combat;
import dev.wyverncraft.damage.rules.Blow;
import dev.wyverncraft.damage.rules.Critical;
import dev.wyverncraft.damage.rules.Damage;
import dev.wyverncraft.damage.rules.Element;
import dev.wyverncraft.damage.rules.HitZones;
import dev.wyverncraft.damage.rules.PhysicalType;
import dev.wyverncraft.damage.rules.Sharpness;
import dev.wyverncraft.damage.rules.WeaponStats;
import dev.wyverncraft.harm.HarmSource;
import dev.wyverncraft.harm.rules.HarmProfile;
import dev.wyverncraft.net.ElementImpact;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.Set;

/** One of our attacks landing on one creature. For the rest of the game, an ordinary attack of that player. */
@EventBusSubscriber(modid = Wyverncraft.ID)
public final class Strike extends DamageSource implements HarmSource {
    /** How hard it pushes the guard of another hunter. */
    private static final float IMPACT = 35;

    private static final double SEEN_FROM = 32;
    /** Elemental zone from which a creature is sensitive: an ordinary one has 15. */
    private static final float SENSITIVE_FROM = 20;

    public final BodyPart part;
    public final PhysicalType type;
    /** Whether the weapon crushes, whatever this blow does. It cuts nothing off. */
    public final boolean blunt;
    /** Value of the physical zone. */
    public final float zone;
    /** Before what the creature itself changes. */
    public final Damage damage;
    /** Null when it does nothing. */
    @Nullable
    public final Element element;
    private final boolean sensitive;
    private final Vec3 at;

    private Strike(ServerPlayer player, BodyPart part, Blow blow, boolean blunt, HitZones zones, Damage damage, @Nullable Element element, Vec3 at) {
        super(player.damageSources().playerAttack(player).typeHolder(), player);
        this.part = part;
        this.type = blow.type();
        this.blunt = blunt;
        this.zone = zones.of(blow.type());
        this.damage = damage;
        this.element = element;
        this.sensitive = element != null && zones.of(element) >= SENSITIVE_FROM;
        this.at = at;
    }

    /** @param target the creature, or the part of it that is hit */
    public static Strike of(ServerPlayer player, WeaponStats weapon, Sharpness sharpness, Blow blow, Entity target, Vec3 at) {
        BodyPart part = target instanceof CreaturePart<?> ours ? ours.kind() : BodyPart.BODY;
        HitZones zones = zones(target);
        Worn worn = Armour.worn(player);
        Set<Condition> active = conditions(player, weapon, blow, zones.of(blow.type()));
        WeaponStats strengthened = worn.strengthen(weapon, active);
        Damage damage = Damage.of(strengthened, sharpness, blow, zones, Critical.roll(strengthened.affinity(), player.getRandom().nextFloat()),
                worn.value(SkillParameter.CRITICAL, active), worn.value(SkillParameter.CRITICAL_ELEMENT, active));
        Element element = damage.elemental() > 0 ? weapon.element().map(WeaponStats.Charge::type).orElse(null) : null;
        return new Strike(player, part, blow, weapon.type() == PhysicalType.CRUSHING, zones, damage, element, at);
    }

    /** What is true of the player and of this blow. */
    private static Set<Condition> conditions(ServerPlayer player, WeaponStats weapon, Blow blow, float zone) {
        Set<Condition> active = Skills.now(player);
        weapon.element().ifPresent(charge -> active.add(Condition.of(charge.type())));
        if (Combat.get(player).fresh()) {
            active.add(Condition.DRAW_ATTACK);
        }
        active.add(Condition.of(zone, blow.usesBlade()));
        return active;
    }

    /** @param target a creature, or a part of it */
    public static HitZones zones(Entity target) {
        return target instanceof CreaturePart<?> part ? Zones.of(part.getParent(), part.kind()) : Zones.of(target, BodyPart.BODY);
    }

    /** Against another hunter: one conversion to the health of the players, from the blow as it left the weapon. */
    @Override
    public HarmProfile harm() {
        HarmProfile blow = HarmProfile.blow(IMPACT).scaled(HarmProfile.VANILLA_SCALE);
        return element == null ? blow : blow.with(element, damage.elemental() / damage.total());
    }

    @SubscribeEvent
    static void onDamaged(LivingDamageEvent.Post event) {
        if (event.getSource() instanceof Strike strike && strike.element != null && event.getEntity().level() instanceof ServerLevel level
                && event.getNewDamage() + event.getReduction(DamageContainer.Reduction.ABSORPTION) > 0) {
            PacketDistributor.sendToPlayersNear(level, null, strike.at.x, strike.at.y, strike.at.z, SEEN_FROM,
                    new ElementImpact(strike.at, strike.element, strike.sensitive));
        }
    }
}
