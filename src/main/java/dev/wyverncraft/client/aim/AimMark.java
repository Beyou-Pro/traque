package dev.wyverncraft.client.aim;

import dev.wyverncraft.beast.CreaturePart;
import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.client.ClientSwings;
import dev.wyverncraft.client.camera.CameraScreen;
import dev.wyverncraft.client.camera.HuntingCamera;
import dev.wyverncraft.client.rules.Ease;
import dev.wyverncraft.combat.Aims;
import net.minecraft.Util;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** The yellow frame on the part aimed at, its name in the corner, and the point that the eyes look at in third person. */
public final class AimMark {
    private static final int FRAME = 0xF5BD4F, WOUNDED = 0xFF3B2F, SHADOW = 0x20160A, BACK = 0xD010161D, TEXT = 0xFFF4F1EA;
    /** Half of its size in pixels: this at 5 blocks, a little less far away. */
    private static final float NEAR = 13, FAR = 8, USUAL_HEIGHT = 450;
    private static final float HIDDEN = 0.35f;
    private static final int BOTH_ROWS_OF_EFFECTS = 52, ONE_ROW_OF_EFFECTS = 27;

    private static float seen = 1;
    private static long lastFrame;

    private AimMark() {}

    public static void render(GuiGraphics graphics, DeltaTracker delta) {
        var mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || mc.player.isSpectator()) {
            return;
        }
        point(graphics, mc);
        Aims.Target target = Aims.of(mc.player);
        long now = Util.getMillis();
        double seconds = Math.min(0.2, (now - lastFrame) / 1000.0);
        lastFrame = now;
        if (target == null) {
            return;
        }
        // The settings are in the same corner.
        if (!(mc.screen instanceof CameraScreen)) {
            label(graphics, mc, Component.translatable("hud.wyverncraft.aimed_part"), PartWheel.name(target.creature().getType(), target.part().name()));
        }
        Vec3 at = ClientAims.middle(target.boxes().getFirst(), delta.getGameTimeDeltaPartialTick(false));
        Vec3 camera = mc.gameRenderer.getMainCamera().getPosition();
        seen = (float) Ease.towards(seen, ClientAims.isHidden(camera, at) ? HIDDEN : 1, 0.06, seconds);
        ScreenPoint point = ScreenPoint.of(at);
        if (point != null) {
            // As large in a window with tiny pixels.
            float size = Mth.clamp(graphics.guiHeight() / USUAL_HEIGHT, 1, 2);
            frame(graphics, point, Mth.clampedLerp(NEAR, FAR, (float) (camera.distanceTo(at) - 5) / 20) * size, size,
                    target.creature() instanceof CreaturePart.Owner owner && owner.isWounded(target.part()) ? WOUNDED : FRAME, (int) (255 * seen));
        }
    }

    /** Four corners and a point, small enough to leave the monster in sight. */
    private static void frame(GuiGraphics graphics, ScreenPoint at, float half, float size, int rgb, int alpha) {
        for (int pass = 0; pass < 2; pass++) {
            float more = pass == 0 ? 0.6f * size : 0, thick = 1.6f * size, arm = half * 0.6f;
            int color = (pass == 0 ? alpha * 2 / 3 : alpha) << 24 | (pass == 0 ? SHADOW : rgb);
            for (int i = 0; i < 4; i++) {
                int right = (i & 1) * 2 - 1, down = (i >> 1) * 2 - 1;
                float x = at.x() + right * half, y = at.y() + down * half;
                box(graphics, x, y, x - right * arm, y - down * thick, more, color);
                box(graphics, x, y - down * thick, x - right * thick, y - down * arm, more, color);
            }
            float point = 2.2f * size + more;
            Shapes.quad(graphics, color, at.x(), at.y() - point, at.x() - point, at.y(), at.x(), at.y() + point, at.x() + point, at.y());
        }
    }

    private static void box(GuiGraphics graphics, float x, float y, float otherX, float otherY, float more, int color) {
        Shapes.rectangle(graphics, Math.min(x, otherX) - more, Math.min(y, otherY) - more, Math.max(x, otherX) + more, Math.max(y, otherY) + more, color);
    }

    private static void label(GuiGraphics graphics, Minecraft mc, Component what, Component part) {
        int width = mc.font.width(what) + mc.font.width(" ") + mc.font.width(part), right = graphics.guiWidth() - 8;
        int left = right - width - 12, top = 8 + effects(mc);
        graphics.fill(left, top, right, top + 17, BACK);
        graphics.drawString(mc.font, what, left + 6, top + 5, TEXT, false);
        graphics.drawString(mc.font, part, right - 6 - mc.font.width(part), top + 5, 0xFF000000 | FRAME, false);
    }

    /** The game shows the potion effects in the same corner. */
    private static int effects(Minecraft mc) {
        int rows = 0;
        for (MobEffectInstance effect : mc.player.getActiveEffects()) {
            if (effect.showIcon()) {
                rows = Math.max(rows, effect.getEffect().value().isBeneficial() ? ONE_ROW_OF_EFFECTS : BOTH_ROWS_OF_EFFECTS);
            }
        }
        return rows;
    }

    /**
     * The game has no crosshair in third person, and what the eyes look at is not in the middle of the screen any more. With the weapon out
     * only what the use key would open matters.
     */
    private static void point(GuiGraphics graphics, Minecraft mc) {
        if (!HuntingCamera.isBehind() || mc.hitResult == null || mc.screen != null || PartWheel.isOpen()
                || ClientSwings.isWeaponOut(mc.player) && !ClientSwings.isAimingAtUsableBlock(mc)) {
            return;
        }
        ScreenPoint at = ScreenPoint.of(mc.hitResult.getLocation());
        if (at != null) {
            int alpha = mc.hitResult.getType() == HitResult.Type.MISS ? 0x50 : 0xE0;
            Shapes.disc(graphics, at.x(), at.y(), 2.1f, alpha * 2 / 3 << 24);
            Shapes.disc(graphics, at.x(), at.y(), 1.3f, alpha << 24 | 0xFFFFFF);
        }
    }
}
