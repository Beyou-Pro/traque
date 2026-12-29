package dev.wyverncraft.beast;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import org.joml.Vector3f;

import java.util.List;

/** What can have open wounds, and be the target of a focus attack. Server side. */
public interface Woundable {
    /** @param box one of those that cover the part */
    record Wound(String part, Entity box) {}

    /** The boxes of every wound that a focus attack can still take hold of. */
    List<Wound> wounds();

    /** Whether there is an open wound where this box is. */
    boolean isWoundedAt(Entity box);

    /** A focus attack takes hold of the wound of this part. It closes this soon if nothing else happens. */
    void seizeWound(String part, int ticks);

    /** The end of the focus attack: the wound is no more. */
    void burstWound(String part);

    /** Red drops around a wound. */
    static void bleed(ServerLevel level, AABB box, int count) {
        var middle = box.getCenter();
        level.sendParticles(new DustParticleOptions(new Vector3f(0.95f, 0.08f, 0.05f), 1.3f), middle.x, middle.y, middle.z, count,
                box.getXsize() / 3, box.getYsize() / 3, box.getZsize() / 3, 0);
    }
}
