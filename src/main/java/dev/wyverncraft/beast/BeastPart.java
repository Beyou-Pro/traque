package dev.wyverncraft.beast;

import dev.wyverncraft.api.AddonApi;
import dev.wyverncraft.beast.rules.BodyPart;
import dev.wyverncraft.beast.rules.WheelPart;
import net.minecraft.world.entity.EntityType;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Supplier;

/**
 * A part of a species of great beasts: what a hunter can choose, what enough blows do to it, and where it is. Its name is written in saves.
 *
 * @param strength damage that breaks it, infinite for what cannot break
 * @param boxes    what can be hit. The first one is the one to aim at.
 * @param lost     bones that are no longer drawn once it is broken, with all that hangs on them
 * @param bared    bones that are only drawn once it is broken
 * @param severed  what falls when it is cut, or null
 */
@AddonApi
public record BeastPart(String name, BodyPart kind, float angle, float strength, List<Box> boxes, List<String> lost, List<String> bared,
                        @Nullable Severed severed) {
    /** For {@code angle}: in the middle of the wheel. At most one part is there. */
    public static final float CENTRE = WheelPart.CENTRE;

    /** A place on a bone, in its pixels: to the left, down, backwards. */
    @AddonApi
    public record Point(String bone, float x, float y, float z) {}

    /**
     * A box around one place, or halfway between two, in blocks of a beast of the ordinary size. Boxes never turn, so they are a little wider than
     * what they cover.
     *
     * @param broken where it goes once the part is broken, or null when it stays there
     */
    @AddonApi
    public record Box(float width, float height, Point at, @Nullable Point other, @Nullable Point broken) {
        public Box(float width, float height, String bone, float x, float y, float z) {
            this(width, height, new Point(bone, x, y, z), null, null);
        }

        public Box to(String bone, float x, float y, float z) {
            return new Box(width, height, at, new Point(bone, x, y, z), broken);
        }

        public Box onceBroken(String bone, float x, float y, float z) {
            return new Box(width, height, at, other, new Point(bone, x, y, z));
        }
    }

    /**
     * What lies on the ground once a part is cut.
     *
     * @param middle of the bone that falls
     * @param cut    a bone on that one, only drawn then: the side that was inside
     */
    @AddonApi
    public record Severed(Supplier<? extends EntityType<? extends SeveredPart>> type, Point middle, String cut) {}

    /**
     * One that never breaks.
     *
     * @param angle its place on the wheel, in degrees from the top, clockwise, or {@link #CENTRE}
     */
    public static BeastPart solid(String name, BodyPart kind, float angle) {
        return breaking(name, kind, angle, Float.POSITIVE_INFINITY);
    }

    /** @param strength damage that breaks it, once the zones have been counted */
    public static BeastPart breaking(String name, BodyPart kind, float angle, float strength) {
        return new BeastPart(name, kind, angle, strength, List.of(), List.of(), List.of(), null);
    }

    public BeastPart boxes(Box... boxes) {
        return new BeastPart(name, kind, angle, strength, List.of(boxes), lost, bared, severed);
    }

    public BeastPart loses(String... bones) {
        return new BeastPart(name, kind, angle, strength, boxes, List.of(bones), bared, severed);
    }

    public BeastPart bares(String... bones) {
        return new BeastPart(name, kind, angle, strength, boxes, lost, List.of(bones), severed);
    }

    /** It is cut instead of broken, and this falls. */
    public BeastPart falls(Supplier<? extends EntityType<? extends SeveredPart>> type, String bone, float x, float y, float z, String cut) {
        return new BeastPart(name, kind, angle, strength, boxes, lost, bared, new Severed(type, new Point(bone, x, y, z), cut));
    }

    public boolean canBreak() {
        return strength < Float.POSITIVE_INFINITY;
    }

    WheelPart onWheel() {
        return new WheelPart(name, kind, angle, severed != null ? WheelPart.Fate.SEVERED
                : canBreak() ? WheelPart.Fate.BREAKS : WheelPart.Fate.NONE);
    }

    @Override
    public String toString() {
        return name;
    }
}
