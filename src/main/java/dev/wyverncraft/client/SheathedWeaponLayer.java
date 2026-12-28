package dev.wyverncraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.wyverncraft.equipment.Equipment;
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

/** Shows the equipped weapon across the back while it is sheathed, whatever is in the hands. */
public final class SheathedWeaponLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private static final float ARMOUR_GAP = 1F / 16, CLOAK_GAP = 2F / 16, ELYTRA_GAP = 4F / 16;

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
        float gap = chest.isEmpty() ? 0 : chest.is(Items.ELYTRA) ? ELYTRA_GAP : ArmourModel.hasCloak(chest) ? CLOAK_GAP : ARMOUR_GAP;
        pose.pushPose();
        getParentModel().body.translateAndRotate(pose);
        var place = WeaponLooks.onBack(player);
        if (player.getMainArm() == HumanoidArm.RIGHT) {
            pose.translate(place.right() / 16, place.down() / 16, place.away() / 16 + gap);
            pose.mulPose(Axis.ZP.rotationDegrees(-place.tilt()));
        } else {
            // Over the other shoulder, the edge still outwards.
            pose.translate(-place.right() / 16, place.down() / 16, place.away() / 16 + gap);
            pose.mulPose(Axis.ZP.rotationDegrees(place.tilt()).mul(Axis.YP.rotationDegrees(180)));
        }
        // A model stands on its middle, at 8 pixels.
        pose.translate(0, (8 - place.middle()) / 16, 0);
        Minecraft.getInstance().getItemRenderer().renderStatic(Equipment.weapon(player), ItemDisplayContext.NONE, light,
                OverlayTexture.NO_OVERLAY, pose, buffers, player.level(), player.getId());
        pose.popPose();
    }
}
