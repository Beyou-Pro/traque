package dev.traque.client.dummy;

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
    private static final float RISE_PER_TICK = 0.04f, SCALE = 0.035f;
    private static final int COLOR = 0xFFE08A, OUTLINE = 0x3A2412;

    private static final class Number {
        final FormattedCharSequence text;
        final Vec3 from;
        int age;

        Number(FormattedCharSequence text, Vec3 from) {
            this.text = text;
            this.from = from;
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
                (random.nextDouble() - 0.5) * 0.8, dummy.getBbHeight() + 0.2, (random.nextDouble() - 0.5) * 0.8)));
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
            pose.scale(SCALE, -SCALE, SCALE);
            mc.font.drawInBatch8xOutline(number.text, -mc.font.width(number.text) / 2f, 0, alpha << 24 | COLOR,
                    alpha << 24 | OUTLINE, pose.last().pose(), buffers, LightTexture.FULL_BRIGHT);
            pose.popPose();
        }
        buffers.endBatch();
    }
}
