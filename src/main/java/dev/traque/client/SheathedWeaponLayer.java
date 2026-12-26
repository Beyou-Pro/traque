package dev.traque.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.traque.Traque;
import dev.traque.damage.Weapons;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import org.joml.Quaternionf;

import java.util.List;
import java.util.function.Predicate;

/** Shows the weapon across the back while it is sheathed. The item model hides it from the hands meanwhile. */
public final class SheathedWeaponLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    // Shared with tools/make_animations.py, so that drawing starts exactly where the weapon hangs.
    private static final float X = 0.5F / 16, Y = 6.5F / 16, Z = 4.6F / 16;
    private static final Quaternionf TILT = Axis.ZP.rotationDegrees(-34);
    private static final float MODEL_CENTRE = (8 - 2.2F) / 16;
    private static final float ARMOUR_GAP = 1F / 16, ELYTRA_GAP = 4F / 16;

    private final Predicate<AbstractClientPlayer> isSheathed;

    private SheathedWeaponLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent,
                                Predicate<AbstractClientPlayer> isSheathed) {
        super(parent);
        this.isSheathed = isSheathed;
    }

    /**
     * Call once from the client mod constructor.
     *
     * @param weapons ours, whose models know how to leave the hands
     */
    public static void install(IEventBus modBus, Predicate<AbstractClientPlayer> isSheathed, List<? extends ItemLike> weapons) {
        modBus.addListener((EntityRenderersEvent.AddLayers event) -> {
            for (var skin : event.getSkins()) {
                if (event.getSkin(skin) instanceof PlayerRenderer renderer) {
                    renderer.addLayer(new SheathedWeaponLayer(renderer, isSheathed));
                }
            }
        });
        modBus.addListener((FMLClientSetupEvent event) -> event.enqueueWork(() -> weapons.forEach(weapon ->
                ItemProperties.register(weapon.asItem(), Traque.id("on_back"), (stack, level, holder, seed) ->
                        holder instanceof AbstractClientPlayer player && player.getMainHandItem() == stack
                                && isSheathed.test(player) ? 1 : 0))));
        modBus.addListener((RegisterClientExtensionsEvent event) -> event.registerItem(new IClientItemExtensions() {
            @Override
            public HumanoidModel.ArmPose getArmPose(LivingEntity holder, InteractionHand hand, ItemStack stack) {
                // An empty hand must not look as if it held something.
                return hand == InteractionHand.MAIN_HAND && holder instanceof AbstractClientPlayer player
                        && isSheathed.test(player) ? HumanoidModel.ArmPose.EMPTY : null;
            }
        }, weapons.stream().map(ItemLike::asItem).toArray(Item[]::new)));
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float limbSwing,
                       float limbSwingAmount, float partialTick, float age, float headYaw, float headPitch) {
        ItemStack stack = player.getMainHandItem();
        if (!Weapons.isGreatsword(stack) || player.isInvisible() || !isSheathed.test(player)) {
            return;
        }
        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
        float gap = chest.isEmpty() ? 0 : chest.is(Items.ELYTRA) ? ELYTRA_GAP : ARMOUR_GAP;
        pose.pushPose();
        getParentModel().body.translateAndRotate(pose);
        pose.translate(X, Y, Z + gap);
        pose.mulPose(TILT);
        pose.translate(0, MODEL_CENTRE, 0);
        // No holder is passed, so the model stays the visible one.
        Minecraft.getInstance().getItemRenderer().renderStatic(stack, ItemDisplayContext.NONE, light,
                OverlayTexture.NO_OVERLAY, pose, buffers, player.level(), player.getId());
        pose.popPose();
    }
}
