package dev.wyverncraft.beast;

import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.List;
import java.util.function.BiPredicate;

/**
 * The boxes of a creature made of several, and the one being hurt. Both sides must give them the same ids, so they follow the one of the creature:
 * its constructor ends with {@code setId(ENTITY_COUNTER.getAndAdd(body.size() + 1) + 1)} and its {@code setId} calls {@link #follow}.
 */
public final class MultipartBody {
    private final CreaturePart<?>[] boxes;
    private float scale = 1;
    @Nullable
    private CreaturePart<?> struck;

    public MultipartBody(CreaturePart<?>... boxes) {
        this.boxes = boxes;
    }

    /** For {@code getParts} of the creature. */
    public CreaturePart<?>[] boxes() {
        return boxes;
    }

    public int size() {
        return boxes.length;
    }

    public List<AABB> places() {
        return Arrays.stream(boxes).map(Entity::getBoundingBox).toList();
    }

    public void follow(int id) {
        for (int i = 0; i < boxes.length; i++) {
            boxes[i].setId(id + i + 1);
        }
    }

    /** Hurts the creature through this box, which is the {@link #struck} one meanwhile. */
    public boolean hurt(CreaturePart<?> box, DamageSource source, float amount, BiPredicate<DamageSource, Float> creature) {
        struck = box;
        try {
            return creature.test(source, amount);
        } finally {
            struck = null;
        }
    }

    /** The box being hurt right now, or null when the creature is as a whole. */
    @Nullable
    public CreaturePart<?> struck() {
        return struck;
    }

    /** This many times the size the boxes were made with. */
    public void resize(float scale) {
        if (scale != this.scale) {
            this.scale = scale;
            for (CreaturePart<?> box : boxes) {
                box.resize(scale);
            }
        }
    }

    /** @param middle of this box, in the world */
    public void place(int box, Vec3 middle) {
        boxes[box].setOldPosAndRot();
        boxes[box].setPos(middle.x, middle.y - boxes[box].getBbHeight() / 2, middle.z);
    }

    /** A point of a creature that is turned as it is now, in the world. In blocks from its feet: to its left, up, forward. */
    public static Vec3 toWorld(Entity creature, double left, double up, double forward) {
        double sin = Math.sin(creature.getYRot() * Mth.DEG_TO_RAD), cos = Math.cos(creature.getYRot() * Mth.DEG_TO_RAD);
        return creature.position().add(left * cos - forward * sin, up, left * sin + forward * cos);
    }
}
