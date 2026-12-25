package dev.traque.client.dummy;

import dev.traque.beast.rules.BodyPart;
import dev.traque.dummy.DamageShown;
import dev.traque.dummy.HitSeries;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import java.util.ArrayDeque;

/** Damage written in the air above a dummy. Each number rises and fades, the oldest ones leave first. */
public final class DamageNumbers {
    private static final int MAX = 32;
    private static final int LIFE_TICKS = 25, FADE_TICKS = 10;
    private static final float RISE_PER_TICK = 0.04f;

    /** The part that was hit is read from the look of the number. */
    private enum Look {
        NORMAL(0.035f, 0xFFE08A, 0x3A2412), WEAK(0.046f, 0xFF8A1F, 0x4A1404), HARD(0.027f, 0xB4B8BE, 0x2A2C30);

        final float scale;
        final int color, outline;

        Look(float scale, int color, int outline) {
            this.scale = scale;
            this.color = color;
            this.outline = outline;
        }

        static Look of(BodyPart part) {
            return part.isWeak() ? WEAK : part.isHard() ? HARD : NORMAL;
        }
    }

    private static final class Number {
        final FormattedCharSequence text;
        final Vec3 from;
        final Look look;
        int age;

        Number(FormattedCharSequence text, Vec3 from, Look look) {
            this.text = text;
            this.from = from;
            this.look = look;
        }
    }

    private static final ArrayDeque<Number> NUMBERS = new ArrayDeque<>();
    private static ClientLevel shownIn;

    private DamageNumbers() {}

    /** Runs on the client thread. */
    public static void show(DamageShown message) {
        ClientLevel level = Minecraft.getInstance().level;
        Entity dummy = level == null ? null : level.getEntity(message.dummyId());
        if (dummy == null) {
            return;
        }
        if (NUMBERS.size() >= MAX) {
            NUMBERS.removeFirst();
        }
        var random = level.random;
        NUMBERS.addLast(new Number(Component.literal(HitSeries.format(message.damage())).getVisualOrderText(), dummy.position().add(
                (random.nextDouble() - 0.5) * 0.8, dummy.getBbHeight() + 0.2, (random.nextDouble() - 0.5) * 0.8),
                Look.of(message.part())));
        shownIn = level;
    }

    static void onTick(ClientTickEvent.Post event) {
        if (NUMBERS.isEmpty()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != shownIn) {
            NUMBERS.clear();
            shownIn = null;
        } else if (!mc.isPaused()) {
            NUMBERS.forEach(number -> number.age++);
            // They all live as long, so the oldest are always first.
            while (!NUMBERS.isEmpty() && NUMBERS.getFirst().age >= LIFE_TICKS) {
                NUMBERS.removeFirst();
            }
        }
    }

    static void onRender(RenderLevelStageEvent event) {
        if (NUMBERS.isEmpty() || event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        var pose = event.getPoseStack();
        var camera = event.getCamera();
        var buffers = mc.renderBuffers().bufferSource();
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        for (Number number : NUMBERS) {
            float age = number.age + partialTick;
            int alpha = (int) (255 * Math.min(1, (LIFE_TICKS - age) / FADE_TICKS));
            // The font draws an almost transparent text as opaque.
            if (alpha < 8) {
                continue;
            }
            Vec3 at = number.from.subtract(camera.getPosition());
            pose.pushPose();
            pose.translate(at.x, at.y + age * RISE_PER_TICK, at.z);
            pose.mulPose(camera.rotation());
            pose.scale(number.look.scale, -number.look.scale, number.look.scale);
            mc.font.drawInBatch8xOutline(number.text, -mc.font.width(number.text) / 2f, 0, alpha << 24 | number.look.color,
                    alpha << 24 | number.look.outline, pose.last().pose(), buffers, LightTexture.FULL_BRIGHT);
            pose.popPose();
        }
        buffers.endBatch();
    }
}
