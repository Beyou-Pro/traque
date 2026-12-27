package dev.wyverncraft.dummy;

import dev.wyverncraft.beast.rules.SparringMove;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Where the head and the two weights can be hit, close to what the model shows. In blocks from the feet of the dummy:
 * to the left, up, forward.
 */
record SparringPose(Vec3 head, Vec3 right, Vec3 left) {
    static final SparringPose ASLEEP = pose(0, 2.2, 0.6, -0.9, 0.5, 1.5, 0.9, 0.55, 1.5);
    static final SparringPose READY = pose(0, 2.4, 0.1, -0.9, 0.7, 1.2, 0.9, 0.8, 1.1);

    private record Key(int tick, SparringPose pose) {}

    private static final Key[] SLAM = {
            new Key(0, READY),
            new Key(10, pose(0.3, 2.3, -0.2, -1.2, 2.9, -1.7, 1, 0.8, 1.2)),
            new Key(22, pose(0.5, 2.3, -0.3, -0.2, 3.4, -1.6, 1, 0.9, 1.4)),
            new Key(24, pose(0.1, 2.25, 0.7, -0.8, 2.5, 2.4, 2.2, 0.7, 0)),
            new Key(25, pose(0.4, 1.85, 1.2, 0.2, 0.35, 2.75, 2.2, 1.1, -0.4)),
            new Key(34, pose(0.4, 1.85, 1.2, 0.2, 0.35, 2.75, 2.2, 1.1, -0.4)),
            new Key(44, READY),
    };
    private static final Key[] SPIN = {
            new Key(0, READY),
            new Key(10, pose(0, 2.4, 0, -1.9, 1.6, -1.8, 1.8, 1.6, 2)),
            new Key(28, pose(0, 2.4, 0, 1.95, 1.7, -1.6, -2.2, 1.4, 1.7)),
            new Key(30, spinning(-180)),
            new Key(36, spinning(180)),
            new Key(40, pose(0, 2.4, 0.1, -1.7, 1.2, -0.5, 1.5, 1.2, 0.6)),
            new Key(52, READY),
    };
    private static final Key[] CRUSH = {
            new Key(0, READY),
            new Key(12, pose(0, 2.3, 0.3, -1.1, 2.4, 1.4, 1.1, 2.4, 1.4)),
            new Key(32, pose(0, 2.3, -0.5, -0.6, 3.5, -1.1, 0.6, 3.5, -1.1)),
            new Key(38, pose(0, 2.3, -0.5, -0.6, 3.5, -1.1, 0.6, 3.5, -1.1)),
            new Key(40, pose(0, 2.2, 0.8, -0.6, 2.6, 2.4, 0.6, 2.6, 2.4)),
            new Key(41, pose(0, 1.6, 1.5, -0.7, 0.4, 2.9, 0.7, 0.4, 2.9)),
            new Key(54, pose(0, 1.6, 1.5, -0.7, 0.4, 2.9, 0.7, 0.4, 2.9)),
            new Key(72, READY),
    };

    static SparringPose at(SparringMove move, int ticks) {
        if (move == SparringMove.SPIN && move.move().isHitting(ticks)) {
            return spinning(move.move().angle(ticks));
        }
        Key[] keys = switch (move) {
            case SLAM -> SLAM;
            case SPIN -> SPIN;
            case CRUSH -> CRUSH;
        };
        int next = 1;
        while (next < keys.length - 1 && ticks > keys[next].tick) {
            next++;
        }
        Key from = keys[next - 1], to = keys[next];
        double t = Mth.clamp((ticks - from.tick) / (double) (to.tick - from.tick), 0, 1);
        return new SparringPose(from.pose.head.lerp(to.pose.head, t), from.pose.right.lerp(to.pose.right, t),
                from.pose.left.lerp(to.pose.left, t));
    }

    /** The right weight flies around, the left one is folded against the body. */
    private static SparringPose spinning(double degrees) {
        double sin = Math.sin(Math.toRadians(degrees)), cos = Math.cos(Math.toRadians(degrees));
        return pose(0, 2.4, 0, 2.6 * sin, 1.2, 2.6 * cos, -1.05 * sin, 2, -1.05 * cos);
    }

    private static SparringPose pose(double... at) {
        return new SparringPose(new Vec3(at[0], at[1], at[2]), new Vec3(at[3], at[4], at[5]), new Vec3(at[6], at[7], at[8]));
    }
}
