package dev.wyverncraft.beast.rules;

import dev.wyverncraft.api.AddonApi;
import dev.wyverncraft.harm.rules.HarmProfile;

/**
 * The numbers of one attack of a creature. Pure Java, shared by the sparring dummy and the beasts.
 *
 * @param lockFrom from this tick on, the creature no longer turns towards its target
 * @param hitsFrom first tick that hurts, {@code hitsTo} being the last one
 * @param damage   in health of the players, before their armour
 * @param heavy    throws hunters to the ground
 */
@AddonApi
public record BeastMove(int ticks, int lockFrom, int hitsFrom, int hitsTo, float damage, HarmProfile harm, boolean heavy, Zone zone) {

    /**
     * A slice of a flat ring that turns around the creature while the attack hurts.
     *
     * @param reach     in blocks from the axis of the creature
     * @param height    from its feet
     * @param halfWidth half of the angle covered at one moment, in degrees
     * @param from      direction of the middle at the first hit tick, in degrees: 0 in front, positive to the left
     * @param to        the same at the end of the last hit tick
     */
    public record Zone(double reach, double height, double halfWidth, double from, double to) {}

    /** One that hurts nobody: a fall, a stagger. */
    public static BeastMove harmless(int ticks) {
        return new BeastMove(ticks, 0, 1, 0, 0, HarmProfile.blow(0), false, new Zone(0, 0, 0, 0, 0));
    }

    /** The same attack from a creature this many times bigger. It hurts further, not more. */
    public BeastMove scaled(double scale) {
        return new BeastMove(ticks, lockFrom, hitsFrom, hitsTo, damage, harm, heavy,
                new Zone(zone.reach * scale, zone.height * scale, zone.halfWidth, zone.from, zone.to));
    }

    /** The same attack that hurts this many times as much. */
    public BeastMove stronger(double times) {
        return new BeastMove(ticks, lockFrom, hitsFrom, hitsTo, (float) (damage * times), harm, heavy, zone);
    }

    public boolean isHitting(int ticks) {
        return ticks >= hitsFrom && ticks <= hitsTo;
    }

    /** Direction of the middle of the zone, with fractional ticks so that animations can follow it. */
    public double angle(double ticks) {
        double progress = Math.clamp((ticks - hitsFrom) / (hitsTo + 1.0 - hitsFrom), 0.0, 1.0);
        return zone.from() + (zone.to() - zone.from()) * progress;
    }

    /**
     * Whether a body is hurt during this tick, from its position relative to the creature.
     *
     * @param left    blocks to the left of the creature, {@code forward} in front of it
     * @param radius  half of the width of the body
     * @param bottom  height of its feet above those of the creature, {@code top} of its head
     */
    public boolean hurts(int ticks, double left, double forward, double radius, double bottom, double top) {
        double distance = Math.hypot(left, forward);
        if (!isHitting(ticks) || distance - radius > zone.reach() || bottom > zone.height() || top < 0) {
            return false;
        }
        if (distance <= radius) {
            return true;
        }
        double start = angle(ticks), end = angle(ticks + 1);
        double middle = (start + end) / 2;
        double covered = Math.abs(end - start) / 2 + zone.halfWidth() + Math.toDegrees(Math.asin(radius / distance));
        double away = Math.IEEEremainder(Math.toDegrees(Math.atan2(left, forward)) - middle, 360);
        return Math.abs(away) <= covered;
    }
}
