package dev.wyverncraft.combat.rules;

/** What the hammer can do. Every number of it is in the file. */
public final class HammerMoves {
    public static final Moveset MOVES = MovesetFile.read(HammerMoves.class, "data/wyverncraft/moveset/hammer.json");

    private HammerMoves() {}
}
