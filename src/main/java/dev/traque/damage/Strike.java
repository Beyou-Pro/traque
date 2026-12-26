package dev.traque.damage;

import dev.traque.beast.CreaturePart;
import dev.traque.beast.rules.BodyPart;
import dev.traque.damage.rules.Blow;
import dev.traque.damage.rules.Damage;
import dev.traque.damage.rules.HitZones;
import dev.traque.damage.rules.PhysicalType;
import dev.traque.damage.rules.WeaponStats;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;

/** One of our attacks landing on one creature. For the rest of the game, an ordinary attack of that player. */
public final class Strike extends DamageSource {
    public final BodyPart part;
    public final PhysicalType type;
    /** Value of the physical zone. */
    public final float zone;
    /** Before what the creature itself changes. */
    public final Damage damage;

    private Strike(ServerPlayer player, BodyPart part, Blow blow, HitZones zones, Damage damage) {
        super(player.damageSources().playerAttack(player).typeHolder(), player);
        this.part = part;
        this.type = blow.type();
        this.zone = zones.of(blow.type());
        this.damage = damage;
    }

    /** @param target the creature, or the part of it that is hit */
    public static Strike of(ServerPlayer player, WeaponStats weapon, Blow blow, Entity target) {
        BodyPart part = target instanceof CreaturePart<?> ours ? ours.kind() : BodyPart.BODY;
        HitZones zones = zones(target);
        Damage damage = Damage.of(weapon, blow, zones);
        return new Strike(player, part, blow, zones, damage);
    }

    /** @param target a creature, or a part of it */
    public static HitZones zones(Entity target) {
        return target instanceof CreaturePart<?> part ? Zones.of(part.getParent(), part.kind()) : Zones.of(target, BodyPart.BODY);
    }
}
