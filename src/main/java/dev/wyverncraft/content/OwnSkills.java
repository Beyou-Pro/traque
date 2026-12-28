package dev.wyverncraft.content;

import dev.wyverncraft.Wyverncraft;

/** The skills of our own weapons. What they do is in {@code data/wyverncraft/wyverncraft/skill}. */
final class OwnSkills {
    static final String ATTACK = own("attack"), LASTING_EDGE = own("lasting_edge");

    private OwnSkills() {}

    private static String own(String name) {
        return Wyverncraft.id(name).toString();
    }
}
