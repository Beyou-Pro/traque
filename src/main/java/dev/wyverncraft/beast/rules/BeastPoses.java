package dev.wyverncraft.beast.rules;

import dev.wyverncraft.api.AddonApi;

/**
 * How a species holds itself. A pose is a list of numbers that only this class understands. The model shows them and the server places what can be hit
 * from the same ones, so that a blade meets what the eye sees. Several beasts share it: it keeps nothing.
 */
@AddonApi
public interface BeastPoses<M extends BeastAction, T extends BeastThought> {
    /** The bone that carries all the others. No file names it. */
    String ROOT = "root";

    /** What a pose moves, by the names of the geometry of the species. */
    @AddonApi
    interface Bones {
        /** @param x to the left, {@code y} down, {@code z} backwards, in pixels */
        void move(String bone, float x, float y, float z);

        /** Neither forward nor backwards. */
        default void move(String bone, float x, float y) {
            move(bone, x, y, 0);
        }

        /** Around the axes of the model, in degrees, added to those it already has. */
        void turn(String bone, float x, float y, float z);
    }

    /** How many numbers a pose has. */
    int size();

    void move(M move, float ticks, float[] out);

    /** @param length of the thought in ticks: it should start and end standing still */
    void thought(T thought, float ticks, float length, float[] out);

    /** Its last fall. From {@link #deathTicks} on it no longer moves. */
    void death(float ticks, float[] out);

    int deathTicks();

    /**
     * Turns its head on top of a pose.
     *
     * @param yaw    of the head from the body, in degrees, positive to the right
     * @param pitch  positive down
     * @param amount from 0, when a move holds the head, to 1
     */
    void look(float yaw, float pitch, float amount, float[] out);

    /** Puts the bones in this pose. {@code turned}: degrees that the whole body has turned to the left, to give to {@link #ROOT}. */
    void apply(float[] pose, float turned, Bones bones);
}
