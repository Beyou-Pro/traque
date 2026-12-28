package dev.wyverncraft.content;

import dev.wyverncraft.Wyverncraft;

/** The skills of our own items. What they do is in {@code data/wyverncraft/wyverncraft/skill}. */
final class OwnSkills {
    static final String ATTACK = own("attack"), KEEN_EYE = own("keen_eye"), LASTING_EDGE = own("lasting_edge"),
            CONSTITUTION = own("constitution"), STAMINA_REGENERATION = own("stamina_regeneration"), EVASION = own("evasion"),
            LONGER_ROLL = own("longer_roll"), WEAK_POINT = own("weak_point"), GUARD = own("guard"), QUIET_STRENGTH = own("quiet_strength");

    private OwnSkills() {}

    private static String own(String name) {
        return Wyverncraft.id(name).toString();
    }
}
