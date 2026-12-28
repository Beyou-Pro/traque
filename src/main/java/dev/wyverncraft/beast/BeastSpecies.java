package dev.wyverncraft.beast;

import com.google.common.base.Suppliers;
import dev.wyverncraft.api.AddonApi;
import dev.wyverncraft.beast.rules.BeastAction;
import dev.wyverncraft.beast.rules.BeastPoses;
import dev.wyverncraft.beast.rules.BeastSize;
import dev.wyverncraft.beast.rules.BeastThought;
import dev.wyverncraft.beast.rules.WheelPart;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

/**
 * All that is true of every beast of one species, besides its hit zones and its habitat, which are data. {@link GreatBeast} does the rest.
 * Distances are in blocks and for one of the ordinary size: they grow with the beast.
 */
@AddonApi
public final class BeastSpecies<M extends BeastAction, T extends BeastThought> {
    /** Pixels of a model in one block of the game. */
    static final float PIXELS = 16;

    private final List<M> moves;
    private final List<T> thoughts;
    private final BeastPoses<M, T> poses;
    private final BeastSize size;
    private final float drawn, turn, fleeingTurn, fleesBelow;
    private final double shoulder, stopsAt, runsFrom;
    private final int carvings, corpseTicks;
    private final List<BeastPart> parts;
    private final List<WheelPart> wheel;
    private final Supplier<BeastSkeleton.Shape> shape;

    private BeastSpecies(Builder<M, T> made) {
        moves = made.moves;
        thoughts = made.thoughts;
        poses = made.poses;
        size = made.size;
        drawn = size.ordinary() * PIXELS / made.pixels;
        turn = made.turn;
        fleeingTurn = made.fleeingTurn;
        fleesBelow = made.fleesBelow;
        shoulder = made.shoulder;
        stopsAt = made.stopsAt;
        runsFrom = made.runsFrom;
        carvings = made.carvings;
        corpseTicks = made.corpseTicks;
        parts = List.copyOf(made.parts);
        wheel = parts.stream().sorted(Comparator.comparingDouble(BeastPart::angle)).map(BeastPart::onWheel).toList();
        // Only once somebody needs it: the files of the mods are not there yet when the species is written in a constant.
        shape = Suppliers.memoize(() -> BeastSkeleton.Shape.read(made.geometry));
    }

    /**
     * @param geometry its boxes, see {@link dev.wyverncraft.api.ModFiles#geometry}
     * @param moves    all that it can do. Their order is the one sent to clients.
     * @param thoughts the same for what it does between two moves
     */
    public static <M extends BeastAction, T extends BeastThought> Builder<M, T> of(ResourceLocation geometry, M[] moves, T[] thoughts,
                                                                                                 BeastPoses<M, T> poses) {
        return new Builder<>(geometry, List.of(moves), List.of(thoughts), poses);
    }

    /** What is left out has the value that suits most great beasts. */
    @AddonApi
    public static final class Builder<M extends BeastAction, T extends BeastThought> {
        private final ResourceLocation geometry;
        private final List<M> moves;
        private final List<T> thoughts;
        private final BeastPoses<M, T> poses;
        private final List<BeastPart> parts = new ArrayList<>();
        private BeastSize size;
        private float pixels, turn = 4, fleeingTurn = 8, fleesBelow;
        private double shoulder = 1.5, stopsAt = 3, runsFrom = 9;
        private int carvings = 3, corpseTicks = 60 * 20;

        private Builder(ResourceLocation geometry, List<M> moves, List<T> thoughts, BeastPoses<M, T> poses) {
            this.geometry = geometry;
            this.moves = moves;
            this.thoughts = thoughts;
            this.poses = poses;
        }

        /**
         * How tall it stands, in blocks.
         *
         * @param smallest what appears is between this and {@code largest}
         * @param ordinary the height all its other numbers are written for
         * @param pixels   from the ground to the top of its model
         */
        public Builder<M, T> height(float smallest, float ordinary, float largest, float pixels) {
            this.size = new BeastSize(smallest, ordinary, largest);
            this.pixels = pixels;
            return this;
        }

        public Builder<M, T> parts(BeastPart... parts) {
            this.parts.addAll(List.of(parts));
            return this;
        }

        /** Degrees in one tick. The fewer, the longer a hunter who runs around it stays behind it. */
        public Builder<M, T> turns(float hunting, float fleeing) {
            this.turn = hunting;
            this.fleeingTurn = fleeing;
            return this;
        }

        /** It walks up to {@code stopsAt} of its target, and runs when it is further than {@code runsFrom}. */
        public Builder<M, T> comes(double stopsAt, double runsFrom) {
            this.stopsAt = stopsAt;
            this.runsFrom = runsFrom;
            return this;
        }

        /** Height its blows come from: a lower wall does not stop them. */
        public Builder<M, T> shoulder(double height) {
            this.shoulder = height;
            return this;
        }

        /** It runs away, once, below this share of its health. Never when this is left out. */
        public Builder<M, T> flees(float below) {
            this.fleesBelow = below;
            return this;
        }

        /** How many times each hunter carves its body, and how long that one stays, in ticks. */
        public Builder<M, T> body(int carvings, int ticks) {
            this.carvings = carvings;
            this.corpseTicks = ticks;
            return this;
        }

        public BeastSpecies<M, T> build() {
            Set<String> names = new HashSet<>();
            for (BeastPart part : parts) {
                if (!names.add(part.name()) || part.boxes().isEmpty()) {
                    throw new IllegalStateException("The part " + part + " of " + geometry + " is there twice, or has no box");
                }
            }
            if (size == null || parts.isEmpty() || parts.size() > Integer.SIZE) {
                throw new IllegalStateException(geometry + " needs a height, and from 1 to " + Integer.SIZE + " parts");
            }
            return new BeastSpecies<>(this);
        }
    }

    public List<M> moves() {
        return moves;
    }

    public List<T> thoughts() {
        return thoughts;
    }

    public BeastPoses<M, T> poses() {
        return poses;
    }

    public BeastSize size() {
        return size;
    }

    public List<BeastPart> parts() {
        return parts;
    }

    /** Null for a part of something else. */
    @Nullable
    public BeastPart part(String name) {
        for (BeastPart part : parts) {
            if (part.name().equals(name)) {
                return part;
            }
        }
        return null;
    }

    /** What is in the middle first, then clockwise. */
    public List<WheelPart> wheel() {
        return wheel;
    }

    /** Blocks for each block of the model, so that the ordinary one has the ordinary height. The scale of each one comes on top of it. */
    public float drawn() {
        return drawn;
    }

    public int carvings() {
        return carvings;
    }

    /** From its last fall to the moment it begins to fade. */
    public int corpseTicks() {
        return corpseTicks;
    }

    /** From its death to the moment nothing is left. */
    public int goneTicks() {
        return poses.deathTicks() + corpseTicks + GreatBeast.FADE_TICKS;
    }

    BeastSkeleton.Shape shape() {
        return shape.get();
    }

    float turn(boolean fleeing) {
        return fleeing ? fleeingTurn : turn;
    }

    double shoulder() {
        return shoulder;
    }

    double stopsAt() {
        return stopsAt;
    }

    double runsFrom() {
        return runsFrom;
    }

    float fleesBelow() {
        return fleesBelow;
    }
}
