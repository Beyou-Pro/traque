package dev.wyverncraft.combat;

/**
 * What a player aims at. Only ids: {@link Aims} finds what they mean now, if anything.
 *
 * @param part its place in the wheel of the creature
 */
public record Aim(int creatureId, int part) {
    public static final Aim NONE = new Aim(-1, -1);
}
