package dev.wyverncraft.client;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.armour.ArmourItem;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * One piece of our armour, posed and drawn by the game as it does its own, on whoever wears it. All sets share the boxes of
 * tools/make_armour.py and only differ by their texture.
 */
final class ArmourModel extends HumanoidModel<LivingEntity> {
    static final List<String> PARTS = List.of("head", "hat", "body", "right_arm", "left_arm", "right_leg", "left_leg");

    private ArmourModel(ModelPart root) {
        super(root);
    }

    /** The bones {@code <shape>_<part>}, and nothing on the other parts of the body. */
    static ArmourModel of(String shape) {
        ModelPart boxes = Geometry.read("armour").bakeRoot();
        Map<String, ModelPart> parts = new HashMap<>();
        for (String part : PARTS) {
            String bone = shape + "_" + part;
            parts.put(part, boxes.hasChild(bone) ? boxes.getChild(bone) : new ModelPart(List.of(), Map.of()));
        }
        return new ArmourModel(new ModelPart(List.of(), parts));
    }

    static void register(RegisterClientExtensionsEvent event) {
        for (var piece : Wyverncraft.ARMOUR) {
            if (piece.get() instanceof ArmourItem item) {
                event.registerItem(new Worn(of(item.shape)), item);
            }
        }
    }

    private record Worn(ArmourModel model) implements IClientItemExtensions {
        /** Not {@code getHumanoidArmorModel}: it would hide the gloves of old, which are worn at the feet. */
        @Override
        @SuppressWarnings("unchecked")
        public Model getGenericArmorModel(LivingEntity wearer, ItemStack stack, EquipmentSlot slot, HumanoidModel<?> original) {
            ((HumanoidModel<LivingEntity>) original).copyPropertiesTo(model);
            return model;
        }
    }
}
