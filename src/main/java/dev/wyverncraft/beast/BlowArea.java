package dev.wyverncraft.beast;

import dev.wyverncraft.beast.baton.RayShown;
import dev.wyverncraft.beast.baton.SliceShown;
import dev.wyverncraft.beast.rules.BeastMove;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.stream.Stream;

/** Where an attack hurts during one tick. */
interface BlowArea {
    boolean covers(LivingEntity one);

    /** Nobody is covered further than this. */
    AABB bounds();

    /** What to draw on the ground for those who look at the attacks, see {@link dev.wyverncraft.beast.baton.BeastWatch}. */
    default List<CustomPacketPayload> shown() {
        return List.of();
    }

    default BlowArea or(BlowArea other) {
        BlowArea self = this;
        return new BlowArea() {
            @Override
            public boolean covers(LivingEntity one) {
                return self.covers(one) || other.covers(one);
            }

            @Override
            public AABB bounds() {
                return self.bounds().minmax(other.bounds());
            }

            @Override
            public List<CustomPacketPayload> shown() {
                return Stream.concat(self.shown().stream(), other.shown().stream()).toList();
            }
        };
    }

    /**
     * The zone of this attack at this tick.
     *
     * @param below how far it also goes under the feet of the creature, for one that flies
     */
    record Slice(LivingEntity creature, BeastMove move, int ticks, double below) implements BlowArea {
        @Override
        public boolean covers(LivingEntity one) {
            double sin = Math.sin(creature.getYRot() * Mth.DEG_TO_RAD), cos = Math.cos(creature.getYRot() * Mth.DEG_TO_RAD);
            double x = one.getX() - creature.getX(), z = one.getZ() - creature.getZ(), bottom = one.getY() - creature.getY();
            return move.hurts(ticks, x * cos + z * sin, z * cos - x * sin, one.getBbWidth() / 2, bottom, bottom + one.getBbHeight() + below);
        }

        @Override
        public AABB bounds() {
            double reach = move.zone().reach();
            return new AABB(creature.position(), creature.position()).inflate(reach, 0, reach).expandTowards(0, move.zone().height(), 0).expandTowards(0, -below, 0);
        }

        @Override
        public List<CustomPacketPayload> shown() {
            double start = move.angle(ticks), end = move.angle(ticks + 1);
            return List.of(new SliceShown(creature.position(), (float) move.zone().reach(), (float) move.zone().height(), (float) below,
                    (float) (creature.getYRot() - (start + end) / 2), (float) (Math.abs(end - start) / 2 + move.zone().halfWidth())));
        }
    }

    /** A straight ray, and this many blocks around it. */
    record Ray(Vec3 from, Vec3 to, double radius) implements BlowArea {
        @Override
        public boolean covers(LivingEntity one) {
            AABB box = one.getBoundingBox().inflate(radius);
            return box.contains(from) || box.clip(from, to).isPresent();
        }

        @Override
        public AABB bounds() {
            return new AABB(from, to).inflate(radius);
        }

        @Override
        public List<CustomPacketPayload> shown() {
            return List.of(new RayShown(from, to, (float) radius));
        }
    }

    /** Somebody that it holds. */
    record Held(LivingEntity held) implements BlowArea {
        @Override
        public boolean covers(LivingEntity one) {
            return one == held;
        }

        @Override
        public AABB bounds() {
            return held.getBoundingBox();
        }
    }
}
