package dev.wyverncraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.api.ModFiles;
import dev.wyverncraft.armour.ArmourItem;
import dev.wyverncraft.armour.Look;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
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
 * {@code <shape>_<front|back>_<right|left>}, is pushed by the legs. A cloak, in {@code <shape>_cloak} from the neck and {@code <shape>_cloak_low} on it
 * from the waist, trails behind whoever runs. {@code <shape>_glow}, on the head, shines in the dark.
 */
public final class ArmourModel extends HumanoidModel<LivingEntity> {
    static final List<String> PARTS = List.of("head", "hat", "body", "right_arm", "left_arm", "right_leg", "left_leg");

    /** How far a cloak rises at full speed, its top and then its bottom, and how much the legs lift it. In radians. */
    private static final float CLOAK_TOP = 0.3f, CLOAK_BOTTOM = 0.6f, CLOAK_KICK = 0.3f;

    private final List<Hanging> hanging = new ArrayList<>();
    @Nullable
    private final ModelPart glow, cloak, cloakLow;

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
        cloak = body.hasChild(shape + "_cloak") ? body.getChild(shape + "_cloak") : null;
        cloakLow = cloak == null ? null : cloak.getChild(shape + "_cloak_low");
    }

    private record Hanging(ModelPart part, ModelPart leg, boolean front) {}

    /** The model of this item, or one without any box when its file is missing or wrong: one bad set must not take the game down with it. */
    static ArmourModel of(Item item, Look look, String shape) {
        try {
            return read(look, shape);
        } catch (RuntimeException e) {
            Wyverncraft.LOGGER.error("The body will not show {}, of shape {}: {}", BuiltInRegistries.ITEM.getKey(item), look.geometry(), e.getMessage());
            return assemble(Map.of(), shape);
        }
    }

    /** The bones {@code <shape>_<part>}, and nothing on the other parts of the body. An error says which file is wrong, and why. */
    static ArmourModel read(Look look, String shape) {
        ModelPart boxes = Geometry.read(look.geometry()).bakeRoot();
        Map<String, ModelPart> parts = new HashMap<>();
        for (String part : PARTS) {
            if (boxes.hasChild(shape + "_" + part)) {
                parts.put(part, boxes.getChild(shape + "_" + part));
            }
        }
        if (parts.isEmpty()) {
            throw new IllegalArgumentException("No bone called " + shape + "_<part of the body> in " + ModFiles.geometryFile(look.geometry()));
        }
        return assemble(parts, shape);
    }

    /** @param parts of the body that the piece covers */
    private static ArmourModel assemble(Map<String, ModelPart> parts, String shape) {
        Map<String, ModelPart> all = new HashMap<>(parts);
        PARTS.forEach(part -> all.computeIfAbsent(part, any -> new ModelPart(List.of(), Map.of())));
        return new ArmourModel(new ModelPart(List.of(), all), shape);
    }

    /** Takes the pose of the wearer. */
    void follow(HumanoidModel<? extends LivingEntity> wearer, LivingEntity entity) {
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
        if (cloak != null) {
            trail(entity);
        }
    }

    /** Whether this chestplate puts a cloak on the back, under the weapon and in place of any other cape. */
    public static boolean hasCloak(ItemStack chest) {
        return IClientItemExtensions.of(chest) instanceof Worn worn && worn.model.cloak != null;
    }

    private void trail(LivingEntity entity) {
        float speed = entity.walkAnimation.speed(Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true));
        // The weapon on the back holds it against the body.
        boolean held = entity instanceof AbstractClientPlayer player && ShownHands.isWeaponOnBack(player);
        float top = held ? 0 : CLOAK_TOP * speed;
        float bottom = held ? 0 : CLOAK_BOTTOM * speed + CLOAK_KICK * Math.max(0, Math.max(rightLeg.xRot, leftLeg.xRot)) + cloakLow.getInitialPose().xRot;
        cloak.xRot = held ? 0 : cloak.getInitialPose().xRot + top;
        // Its bottom hangs straight down when the back is bent.
        cloakLow.xRot = Mth.clamp(bottom - top - body.xRot, -0.8f, 1.2f);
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

    /** For the armour of every mod. */
    static void register(RegisterClientExtensionsEvent event) {
        for (Item each : BuiltInRegistries.ITEM) {
            if (each instanceof ArmourItem item) {
                event.registerItem(new Worn(of(item, item.look, item.shape)), item);
            }
        }
    }

    private record Worn(ArmourModel model) implements IClientItemExtensions {
        /** Not {@code getHumanoidArmorModel}: it would hide the gloves of old, which are worn at the feet. */
        @Override
        public Model getGenericArmorModel(LivingEntity wearer, ItemStack stack, EquipmentSlot slot, HumanoidModel<?> original) {
            model.follow(original, wearer);
            return model;
        }
    }
}
