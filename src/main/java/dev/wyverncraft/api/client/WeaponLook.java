package dev.wyverncraft.api.client;

import dev.wyverncraft.combat.rules.Moveset;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;

/**
 * How a hunter moves with a family of weapons, and where the weapon hangs. An animation is a file of Player Animation Library,
 * {@code assets/<your mod>/player_animations/<name>.json}, made for the right hand. What you leave out looks like a greatsword.
 */
public final class WeaponLook {
    /** What every weapon does besides its own moves. */
    public enum Pose {
        DRAW, SHEATHE,
        /** Standing and walking with the weapon out. */
        IDLE, WALK,
        /** GUARD_HIT is the shock of a blow on the guard. */
        GUARD, GUARD_HIT,
        /** Thrown to the ground, with the weapon in the hand or on the back. */
        DOWNED, DOWNED_ON_BACK
    }

    /** @param fade ticks from the pose before to this animation */
    public record Motion(ResourceLocation animation, int fade) {}

    /**
     * Across the back: pixels to the right, down from the neck and away from the back, then degrees towards the shoulder, then the height of the
     * middle of the weapon in its model, in pixels.
     */
    public record Place(float right, float down, float away, float tilt, float middle) {}

    private final Map<Pose, ResourceLocation> poses = new EnumMap<>(Pose.class);
    private final Map<String, Motion> moves = new HashMap<>();
    private final Map<String, Integer> lingers = new HashMap<>();
    private final Map<String, Float> shakes = new HashMap<>();
    private final Map<String, Integer> stops = new HashMap<>();
    @Nullable
    private Place place;

    public WeaponLook pose(Pose pose, ResourceLocation animation) {
        poses.put(pose, animation);
        return this;
    }

    /**
     * @param name of an attack or of a charge of the {@link Moveset}
     * @param fade ticks from the pose before to this animation: 2 or 3 for a blow, 5 for a charge
     */
    public WeaponLook move(String name, ResourceLocation animation, int fade) {
        moves.put(name, new Motion(animation, fade));
        return this;
    }

    /** From this move to that one the weapon has a long way to go: it leaves slowly, and takes this many ticks. */
    public WeaponLook linger(String from, String to, int ticks) {
        lingers.put(from + " " + to, ticks);
        return this;
    }

    /** How much more than usual the view of the hunter shakes when this attack hits: 1 is as usual. */
    public WeaponLook shake(String attack, float factor) {
        shakes.put(attack, factor);
        return this;
    }

    /** How many ticks the hunter seems to stop when this attack hits, before catching up: 0 is as usual, 3 is a lot. */
    public WeaponLook stop(String attack, int ticks) {
        stops.put(attack, ticks);
        return this;
    }

    public WeaponLook onBack(float right, float down, float away, float tilt, float middle) {
        place = new Place(right, down, away, tilt, middle);
        return this;
    }

    /** Null when this look says nothing. */
    @Nullable
    public ResourceLocation pose(Pose pose) {
        return poses.get(pose);
    }

    @Nullable
    public Motion move(String name) {
        return moves.get(name);
    }

    /** 0 when nothing lingers. */
    public int linger(String from, String to) {
        return lingers.getOrDefault(from + " " + to, 0);
    }

    public float shake(String attack) {
        return shakes.getOrDefault(attack, 1f);
    }

    public int stop(String attack) {
        return stops.getOrDefault(attack, 0);
    }

    @Nullable
    public Place onBack() {
        return place;
    }
}
