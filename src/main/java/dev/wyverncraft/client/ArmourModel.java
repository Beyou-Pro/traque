package dev.wyverncraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.armour.ArmourItem;
import dev.wyverncraft.armour.Look;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * One piece of our armour, posed and drawn by the game as it does its own, on whoever wears it. What hangs from the waist, in the bones
 * {@code <shape>_<front|back>_<right|left>}, is pushed by the legs. {@code <shape>_glow}, on the head, shines in the dark.
 */
final class ArmourModel extends HumanoidModel<LivingEntity> {
    static final List<String> PARTS = List.of("head", "hat", "body", "right_arm", "left_arm", "right_leg", "left_leg");

    private final List<Hanging> hanging = new ArrayList<>();
    @Nullable
    private final ModelPart glow;

    private ArmourModel(ModelPart root, String shape) {
        super(root);
        for (String end : List.of("front", "back")) {
            for (String side : List.of("right", "left")) {
                String bone = shape + "_" + end + "_" + side;
                if (body.hasChild(bone)) {
                    hanging.add(new Hanging(body.getChild(bone), side.equals("right") ? rightLeg : leftLeg, end.equals("front")));
                }
            }
        }
        glow = head.hasChild(shape + "_glow") ? head.getChild(shape + "_glow") : null;
    }

    private record Hanging(ModelPart part, ModelPart leg, boolean front) {}

    /** The bones {@code <shape>_<part>}, and nothing on the other parts of the body. */
    static ArmourModel of(Look look, String shape) {
        ModelPart boxes = Geometry.read(look.geometry()).bakeRoot();
        Map<String, ModelPart> parts = new HashMap<>();
        for (String part : PARTS) {
            String bone = shape + "_" + part;
            parts.put(part, boxes.hasChild(bone) ? boxes.getChild(bone) : new ModelPart(List.of(), Map.of()));
        }
        return new ArmourModel(new ModelPart(List.of(), parts), shape);
    }

    /** Takes the pose of the wearer. */
    void follow(HumanoidModel<? extends LivingEntity> wearer) {
        @SuppressWarnings("unchecked") var same = (HumanoidModel<LivingEntity>) wearer;
        same.copyPropertiesTo(this);
        for (var each : hanging) {
            // It falls straight down whatever the back does, unless the thigh pushes it.
            float push = each.front ? Math.min(0, each.leg.xRot) : Math.max(0, each.leg.xRot);
            each.part.xRot = push - body.xRot;
            // Bent over, the hips are in front of the end of the back.
            float down = each.leg.y - body.y, behind = each.leg.z - body.z;
            var rest = each.part.getInitialPose();
            each.part.y = (rest.y + down * Mth.cos(body.xRot) + behind * Mth.sin(body.xRot)) / 2;
            each.part.z = behind * Mth.cos(body.xRot) - down * Mth.sin(body.xRot);
        }
    }

    @Override
    public void renderToBuffer(PoseStack pose, VertexConsumer buffer, int light, int overlay, int colour) {
        if (glow == null || young) {
            super.renderToBuffer(pose, buffer, light, overlay, colour);
            return;
        }
        glow.visible = false;
        super.renderToBuffer(pose, buffer, light, overlay, colour);
        glow.visible = true;
        if (head.visible) {
            pose.pushPose();
            head.translateAndRotate(pose);
            glow.render(pose, buffer, LightTexture.FULL_BRIGHT, overlay, colour);
            pose.popPose();
        }
    }

    static void register(RegisterClientExtensionsEvent event) {
        for (var piece : Wyverncraft.ARMOUR) {
            if (piece.get() instanceof ArmourItem item) {
                event.registerItem(new Worn(of(item.look, item.shape)), item);
            }
        }
    }

    private record Worn(ArmourModel model) implements IClientItemExtensions {
        /** Not {@code getHumanoidArmorModel}: it would hide the gloves of old, which are worn at the feet. */
        @Override
        public Model getGenericArmorModel(LivingEntity wearer, ItemStack stack, EquipmentSlot slot, HumanoidModel<?> original) {
            model.follow(original);
            return model;
        }
    }
}
