package dev.wyverncraft.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.wyverncraft.client.camera.HuntingCamera;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** The event of NeoForge only changes how far behind the camera stands, neither its side nor its height. */
@Mixin(Camera.class)
abstract class CameraMixin {
    @Shadow
    protected abstract void setPosition(Vec3 position);

    /** The first step is the one of the third person, the other one is for a bed. */
    @WrapOperation(method = "setup", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;move(FFF)V", ordinal = 0))
    private void wyverncraft$standBehind(Camera camera, float zoom, float up, float side, Operation<Void> original) {
        Vec3 place = HuntingCamera.place(camera, camera.getEntity() instanceof LivingEntity living ? living.getScale() : 1);
        if (place == null) {
            original.call(camera, zoom, up, side);
        } else {
            setPosition(place);
        }
    }
}
