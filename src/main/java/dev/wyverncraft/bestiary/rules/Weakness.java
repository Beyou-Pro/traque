package dev.wyverncraft.bestiary.rules;

import dev.wyverncraft.damage.rules.Element;
import dev.wyverncraft.damage.rules.HitZones;

import java.util.Collection;

/** How the bestiary sums up what a beast fears. */
public final class Weakness {
    public static final int MOST = 3;
    private static final float GREAT_FROM = 25, FAIR_FROM = 15;

    private Weakness() {}

    /** From 0, it feels nothing, to {@link #MOST}, for the part that fears this element the most. */
    public static int stars(Collection<HitZones> parts, Element element) {
        float zone = 0;
        for (HitZones part : parts) {
            zone = Math.max(zone, part.of(element));
        }
        return zone >= GREAT_FROM ? MOST : zone >= FAIR_FROM ? 2 : zone > 0 ? 1 : 0;
    }
}
