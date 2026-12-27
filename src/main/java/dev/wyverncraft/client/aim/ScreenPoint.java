package dev.wyverncraft.client.aim;

import dev.wyverncraft.Wyverncraft;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector4f;

/** Where a point of the world is on the screen, in pixels of the interface. */
@EventBusSubscriber(modid = Wyverncraft.ID, value = Dist.CLIENT)
public record ScreenPoint(float x, float y) {
    /** Of the last world drawn. The interface comes right after it. */
    private static final Matrix4f SEEN = new Matrix4f();
    private static Vec3 camera = Vec3.ZERO;

    @SubscribeEvent
    static void onStage(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_LEVEL) {
            event.getProjectionMatrix().mul(event.getModelViewMatrix(), SEEN);
            camera = event.getCamera().getPosition();
        }
    }

    /** Null for what is behind the camera or out of the screen. */
    @Nullable
    public static ScreenPoint of(Vec3 at) {
        Vec3 from = at.subtract(camera);
        Vector4f point = SEEN.transform(new Vector4f((float) from.x, (float) from.y, (float) from.z, 1));
        if (point.w <= 0.05f || Math.abs(point.x) > point.w || Math.abs(point.y) > point.w) {
            return null;
        }
        var window = Minecraft.getInstance().getWindow();
        return new ScreenPoint((point.x / point.w + 1) / 2 * window.getGuiScaledWidth(), (1 - point.y / point.w) / 2 * window.getGuiScaledHeight());
    }
}
