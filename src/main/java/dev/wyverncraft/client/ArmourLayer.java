package dev.wyverncraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.wyverncraft.armour.ArmourItem;
import dev.wyverncraft.equipment.Equipment;
import dev.wyverncraft.equipment.Place;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

import java.util.List;
import java.util.Map;

/**
 * The armour of our own slots, on the body. All sets share the boxes of tools/make_armour.py and only differ by their texture.
 * It lies a little further out than the armour of the game, which stays visible where ours is open.
 */
final class ArmourLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    /** The parts of the body that each piece covers. The boxes of a piece are in the bone {@code <piece>_<part>}. */
    static final Map<Place, List<String>> COVERED = Map.of(
            Place.HELMET, List.of("head"),
            Place.CHEST, List.of("body", "right_arm", "left_arm"),
            Place.GLOVES, List.of("right_arm", "left_arm"),
            Place.BELT, List.of("body"),
            Place.LEGGINGS, List.of("right_leg", "left_leg"));

    private final ModelPart boxes = boxes();

    private ArmourLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    static ModelPart boxes() {
        return Geometry.read("armour").bakeRoot();
    }

    static String bone(Place place, String part) {
        return place.key + "_" + part;
    }

    /** Call once from the client mod constructor. */
    static void install(IEventBus modBus) {
        modBus.addListener((EntityRenderersEvent.AddLayers event) -> {
            for (var skin : event.getSkins()) {
                if (event.getSkin(skin) instanceof PlayerRenderer renderer) {
                    renderer.addLayer(new ArmourLayer(renderer));
                }
            }
        });
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float limbSwing,
                       float limbSwingAmount, float partialTick, float age, float headYaw, float headPitch) {
        var equipment = Equipment.of(player);
        COVERED.forEach((place, parts) -> {
            var stack = equipment.get(place);
            if (!(stack.getItem() instanceof ArmourItem item)) {
                return;
            }
            var texture = RenderType.armorCutoutNoCull(item.texture);
            for (String part : parts) {
                ModelPart bone = boxes.getChild(bone(place, part));
                bone.copyFrom(limb(part));
                bone.render(pose, buffers.getBuffer(texture), light, OverlayTexture.NO_OVERLAY);
                if (stack.hasFoil()) {
                    bone.render(pose, buffers.getBuffer(RenderType.armorEntityGlint()), light, OverlayTexture.NO_OVERLAY);
                }
            }
        });
    }

    private ModelPart limb(String part) {
        var body = getParentModel();
        return switch (part) {
            case "head" -> body.head;
            case "body" -> body.body;
            case "right_arm" -> body.rightArm;
            case "left_arm" -> body.leftArm;
            case "right_leg" -> body.rightLeg;
            case "left_leg" -> body.leftLeg;
            default -> throw new IllegalArgumentException(part);
        };
    }
}
