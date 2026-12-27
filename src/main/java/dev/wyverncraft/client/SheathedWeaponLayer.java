package dev.wyverncraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.wyverncraft.equipment.Equipment;
import dev.wyverncraft.equipment.Place;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import org.joml.Quaternionf;

/** Shows the equipped weapon across the back while it is sheathed, whatever is in the hands. */
public final class SheathedWeaponLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    // Shared with tools/make_animations.py, so that drawing starts exactly where the weapon hangs.
    private static final float X = 0.5F / 16, Y = 6.5F / 16, Z = 4.6F / 16;
    private static final Quaternionf TILT = Axis.ZP.rotationDegrees(-34);
    /** Over the other shoulder, the edge still outwards. */
    private static final Quaternionf LEFT_HANDED_TILT = Axis.ZP.rotationDegrees(34).mul(Axis.YP.rotationDegrees(180));
    private static final float MODEL_CENTRE = (8 - 2.2F) / 16;
    private static final float ARMOUR_GAP = 1F / 16, ELYTRA_GAP = 4F / 16;

    private SheathedWeaponLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    /** Call once from the client mod constructor. */
    static void install(IEventBus modBus) {
        modBus.addListener((EntityRenderersEvent.AddLayers event) -> {
            for (var skin : event.getSkins()) {
                if (event.getSkin(skin) instanceof PlayerRenderer renderer) {
                    renderer.addLayer(new SheathedWeaponLayer(renderer));
                }
            }
        });
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float limbSwing,
                       float limbSwingAmount, float partialTick, float age, float headYaw, float headPitch) {
        if (player.isInvisible() || !ShownHands.isWeaponOnBack(player)) {
            return;
        }
        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
        boolean bare = chest.isEmpty() && Equipment.of(player).get(Place.CHEST).isEmpty();
        float gap = bare ? 0 : chest.is(Items.ELYTRA) ? ELYTRA_GAP : ARMOUR_GAP;
        pose.pushPose();
        getParentModel().body.translateAndRotate(pose);
        if (player.getMainArm() == HumanoidArm.RIGHT) {
            pose.translate(X, Y, Z + gap);
            pose.mulPose(TILT);
        } else {
            pose.translate(-X, Y, Z + gap);
            pose.mulPose(LEFT_HANDED_TILT);
        }
        pose.translate(0, MODEL_CENTRE, 0);
        Minecraft.getInstance().getItemRenderer().renderStatic(Equipment.weapon(player), ItemDisplayContext.NONE, light,
                OverlayTexture.NO_OVERLAY, pose, buffers, player.level(), player.getId());
        pose.popPose();
    }
}
