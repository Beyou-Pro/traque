package dev.wyverncraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.content.Supplies;
import dev.wyverncraft.equipment.Equipment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** What a hunter who uses the whetstone looks like: the weapon across the body, long strokes, a few sparks. */
@EventBusSubscriber(modid = Wyverncraft.ID, value = Dist.CLIENT)
final class Sharpening {
    // Of the animation: length of a stroke, when the stone reaches the end of the blade.
    private static final int STROKE_TICKS = 10, SPARKS_AT = 5;

    private Sharpening() {}

    @SubscribeEvent
    static void onRegisterExtensions(RegisterClientExtensionsEvent event) {
        event.registerItem(new IClientItemExtensions() {
            @Override
            public boolean applyForgeHandTransform(PoseStack pose, LocalPlayer player, HumanoidArm arm, ItemStack stone, float partialTick,
                                                   float equipping, float swinging) {
                if (!isSharpening(player) || player.getUseItem() != stone) {
                    return false;
                }
                // From its side of the screen to the blade, then up and down along it.
                float time = player.getTicksUsingItem() - 1 + partialTick, near = Math.min(1, time / 4);
                float stroke = -Mth.cos(time * Mth.TWO_PI / STROKE_TICKS);
                int side = arm == HumanoidArm.RIGHT ? 1 : -1;
                pose.translate(side * (0.56f - near * (0.72f + 0.05f * stroke)), -0.52f + near * (0.2f + 0.16f * stroke), -0.72f - near * 0.25f);
                pose.mulPose(Axis.ZP.rotationDegrees(side * near * 60));
                return true;
            }
        }, Supplies.WHETSTONE);
    }

    /** The equipped weapon leaves the back for the hand without the stone. */
    static boolean isSharpening(AbstractClientPlayer player) {
        return player.isUsingItem() && player.getUseItem().is(Supplies.WHETSTONE);
    }

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof AbstractClientPlayer player)) {
            return;
        }
        boolean active = isSharpening(player) && ClientCombat.isOnBack(player) && !Equipment.weapon(player).isEmpty();
        PlayerAnimations.sharpen(player, active, active && player.getUsedItemHand() == InteractionHand.MAIN_HAND);
        if (active && player.getTicksUsingItem() % STROKE_TICKS == SPARKS_AT && !isOwnView(player)) {
            sparks(player);
        }
    }

    private static boolean isOwnView(AbstractClientPlayer player) {
        var mc = Minecraft.getInstance();
        return player == mc.player && mc.options.getCameraType().isFirstPerson();
    }

    private static void sparks(AbstractClientPlayer player) {
        boolean stoneOnLeft = (player.getUsedItemHand() == InteractionHand.OFF_HAND) == (player.getMainArm() == HumanoidArm.RIGHT);
        double side = stoneOnLeft ? 0.35 : -0.35;
        Vec3 forward = Vec3.directionFromRotation(0, player.yBodyRot), left = new Vec3(forward.z, 0, -forward.x);
        Vec3 at = player.position().add(forward.scale(0.6)).add(left.scale(side)).add(0, 0.95, 0);
        var random = player.getRandom();
        for (int i = 0; i < 3; i++) {
            Vec3 speed = left.scale(side * (0.6 + random.nextDouble())).add(forward.scale(random.nextDouble() * 0.4));
            player.level().addParticle(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, speed.x, 0.1 + random.nextDouble() * 0.3, speed.z);
        }
    }
}
