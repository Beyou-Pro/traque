package dev.traque.client.dummy;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.traque.client.ElementColors;
import dev.traque.damage.rules.HitZones;
import dev.traque.dummy.DamageShown;
import dev.traque.dummy.HitSeries;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FastColor;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import java.util.ArrayDeque;

/**
 * Damage written in the air above a dummy. Each number rises and fades, the oldest ones leave first. A new one pushes
 * those it would cover upwards.
 */
public final class DamageNumbers {
    private static final int MAX = 32;
    private static final int LIFE_TICKS = 25, FADE_TICKS = 10;
    private static final float RISE_PER_TICK = 0.04f;
    /** Height of a line of text, in pixels of the font, with a little air. */
    private static final float LINE = 11;

    /** Read from the zone that was hit. */
    private enum Look {
        NORMAL(0.035f, 0xFFE08A, 0x3A2412), WEAK(0.046f, 0xFF8A1F, 0x4A1404), HARD(0.027f, 0xB4B8BE, 0x2A2C30);

        final float scale;
        final int color, outline;

        Look(float scale, int color, int outline) {
            this.scale = scale;
            this.color = color;
            this.outline = outline;
        }

        static Look of(float zone) {
            return zone >= HitZones.WEAK_FROM ? WEAK : zone < HitZones.HARD_BELOW ? HARD : NORMAL;
        }
    }

    // Elements: a second number at the right of the first one.
    private static final float ELEMENT_SCALE = 0.72f, ELEMENT_GAP = 4;

    private static final class Number {
        final int dummyId;
        final Vec3 from;
        final FormattedCharSequence physical, elemental;
        final int color, outline, elementColor;
        final float scale;
        /** Blocks above its natural place, to leave room for the next ones. */
        float push, pushBefore;
        int age;

        Number(DamageShown message, Vec3 from) {
            Look look = Look.of(message.zone());
            dummyId = message.dummyId();
            this.from = from;
            physical = text(message.physical());
            color = look.color;
            outline = look.outline;
            scale = look.scale;
            boolean hasElement = message.element() != null && message.elemental() > 0;
            elemental = hasElement ? text(message.elemental()) : null;
            elementColor = hasElement ? ElementColors.of(message.element()) : 0;
        }

        private static FormattedCharSequence text(float damage) {
            return Component.literal(HitSeries.format(damage)).getVisualOrderText();
        }

        float height() {
            return scale * LINE;
        }

        void tick() {
            age++;
            pushBefore = push;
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
        Number added = new Number(message, dummy.position().add(0, dummy.getBbHeight() + 0.4, 0));
        makeRoom(added);
        NUMBERS.addLast(added);
        shownIn = level;
    }

    /** From the newest number to the oldest one, each stays above the one that came after it. */
    private static void makeRoom(Number added) {
        float free = added.height() / 2;
        for (var numbers = NUMBERS.descendingIterator(); numbers.hasNext(); ) {
            Number number = numbers.next();
            if (number.dummyId == added.dummyId) {
                float half = number.height() / 2;
                number.push = Math.max(number.push, free + half - number.age * RISE_PER_TICK);
                free = number.age * RISE_PER_TICK + number.push + half;
            }
        }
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
            NUMBERS.forEach(Number::tick);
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
            pose.translate(at.x, at.y + age * RISE_PER_TICK + Mth.lerp(partialTick, number.pushBefore, number.push), at.z);
            pose.mulPose(camera.rotation());
            pose.scale(number.scale, -number.scale, number.scale);
            draw(number, mc.font, pose, buffers, alpha << 24);
            pose.popPose();
        }
        buffers.endBatch();
    }

    /** The physical number is in the middle, so that it does not move when there is an elemental one. */
    private static void draw(Number number, Font font, PoseStack pose, MultiBufferSource buffers, int alpha) {
        float width = font.width(number.physical);
        font.drawInBatch8xOutline(number.physical, -width / 2, -4, alpha | number.color, alpha | number.outline, pose.last().pose(),
                buffers, LightTexture.FULL_BRIGHT);
        if (number.elemental != null) {
            // Both stand on the same line.
            pose.translate(width / 2 + ELEMENT_GAP, 3, 0);
            pose.scale(ELEMENT_SCALE, ELEMENT_SCALE, ELEMENT_SCALE);
            font.drawInBatch8xOutline(number.elemental, 0, -7, alpha | number.elementColor,
                    alpha | FastColor.ARGB32.lerp(0.8f, number.elementColor, 0) & 0xFFFFFF, pose.last().pose(), buffers, LightTexture.FULL_BRIGHT);
        }
    }
}
