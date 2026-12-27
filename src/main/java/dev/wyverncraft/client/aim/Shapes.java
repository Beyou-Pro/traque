package dev.wyverncraft.client.aim;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;

/** Round things for the interface, which only knows rectangles. Angles in degrees, clockwise from the top. */
final class Shapes {
    private static final float STEP = 4;

    private Shapes() {}

    static void disc(GuiGraphics graphics, float x, float y, float radius, int color) {
        ring(graphics, x, y, 0, radius, 0, 360, color);
    }

    static void ring(GuiGraphics graphics, float x, float y, float inner, float outer, float from, float to, int color) {
        int steps = Math.max(1, Mth.ceil((to - from) / STEP));
        for (int i = 0; i < steps; i++) {
            float before = Mth.lerp((float) i / steps, from, to) * Mth.DEG_TO_RAD, after = Mth.lerp((i + 1f) / steps, from, to) * Mth.DEG_TO_RAD;
            float sin = (float) Math.sin(before), cos = (float) Math.cos(before), nextSin = (float) Math.sin(after), nextCos = (float) Math.cos(after);
            quad(graphics, color, x + sin * outer, y - cos * outer, x + sin * inner, y - cos * inner,
                    x + nextSin * inner, y - nextCos * inner, x + nextSin * outer, y - nextCos * outer);
        }
    }

    /** A line of this width from one circle to another. */
    static void ray(GuiGraphics graphics, float x, float y, float inner, float outer, float angle, float halfWidth, int color) {
        float sin = (float) Math.sin(angle * Mth.DEG_TO_RAD), cos = (float) Math.cos(angle * Mth.DEG_TO_RAD);
        float sideX = cos * halfWidth, sideY = sin * halfWidth;
        quad(graphics, color, x + sin * outer - sideX, y - cos * outer - sideY, x + sin * inner - sideX, y - cos * inner - sideY,
                x + sin * inner + sideX, y - cos * inner + sideY, x + sin * outer + sideX, y - cos * outer + sideY);
    }

    static void rectangle(GuiGraphics graphics, float left, float top, float right, float bottom, int color) {
        quad(graphics, color, left, top, left, bottom, right, bottom, right, top);
    }

    /** Counterclockwise on the screen, the only side that is drawn. */
    static void quad(GuiGraphics graphics, int color, float... at) {
        var buffer = graphics.bufferSource().getBuffer(RenderType.gui());
        var matrix = graphics.pose().last().pose();
        for (int i = 0; i < 8; i += 2) {
            buffer.addVertex(matrix, at[i], at[i + 1], 0).setColor(color);
        }
    }
}
