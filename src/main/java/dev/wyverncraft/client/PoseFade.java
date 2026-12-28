package dev.wyverncraft.client;

import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranimcore.animation.layered.modifier.AbstractFadeModifier;
import com.zigythebird.playeranimcore.bones.PlayerAnimBone;
import com.zigythebird.playeranimcore.enums.FadeType;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;

import java.util.HashMap;
import java.util.Map;

/**
 * Goes from the pose on screen to the next animation. The library fades each angle on its own, which can spin a limb
 * the long way round, and forgets a fade that was still going on. This one turns the shortest way from what was visible.
 */
public final class PoseFade extends AbstractFadeModifier {
    private static final String[] BONES = {"body", "head", "right_arm", "left_arm", "right_leg", "left_leg", "right_item"};

    private final Map<String, PlayerAnimBone> from = new HashMap<>();
    private final boolean slowStart;

    private PoseFade(int ticks, boolean slowStart) {
        super(ticks);
        this.slowStart = slowStart;
    }

    /** @param slowStart lingers in the old pose, for a weapon that needs time to leave the ground */
    public static PoseFade from(PlayerAnimationController layer, int ticks, boolean slowStart) {
        var fade = new PoseFade(ticks, slowStart);
        if (layer.isActive()) {
            for (String name : BONES) {
                if (layer.getBoneSnapshot(name) != null) {
                    fade.from.put(name, layer.get3DTransform(new PlayerAnimBone(name)));
                }
            }
        }
        return fade;
    }

    @Override
    public PlayerAnimBone get3DTransform(PlayerAnimBone bone) {
        float progress = calculateProgress(tickDelta, bone.getName());
        if (anim == null || progress >= 1) {
            return anim == null ? bone : anim.get3DTransform(bone);
        }
        var start = new PlayerAnimBone(bone.getName());
        start.copyOtherBone(from.getOrDefault(bone.getName(), bone));
        PlayerAnimBone end = anim.get3DTransform(bone);
        float amount = getAlpha(bone.getName(), progress);
        Quaternionf turn = rotation(start).slerp(rotation(end), amount);
        end.scale(amount).add(start.scale(1 - amount));
        setRotation(end, turn);
        return end;
    }

    /** The library turns an item by its angles in another order, and backwards. */
    private static boolean isItem(PlayerAnimBone bone) {
        return bone.getName().equals("right_item");
    }

    private static Quaternionf rotation(PlayerAnimBone bone) {
        return isItem(bone) ? new Quaternionf().rotationZYX(-bone.rotY, -bone.rotZ, -bone.rotX)
                : new Quaternionf().rotationZYX(bone.rotZ, bone.rotY, bone.rotX);
    }

    private static void setRotation(PlayerAnimBone bone, Quaternionf q) {
        // Not Quaternionf.getEulerAnglesZYX: its x is wrong in the version the game ships (1.10.5).
        float x = (float) Mth.atan2(q.y * q.z + q.w * q.x, 0.5f - q.x * q.x - q.y * q.y);
        float y = (float) Math.asin(Mth.clamp(2 * (q.w * q.y - q.x * q.z), -1, 1));
        float z = (float) Mth.atan2(q.x * q.y + q.w * q.z, 0.5f - q.y * q.y - q.z * q.z);
        if (isItem(bone)) {
            bone.updateRotation(-x, -z, -y);
        } else {
            bone.updateRotation(x, y, z);
        }
    }

    @Override
    protected float getAlpha(String bone, float progress) {
        return slowStart ? progress * progress : progress;
    }

    @Override
    protected FadeType getFadeType() {
        return FadeType.FADE_IN;
    }
}
