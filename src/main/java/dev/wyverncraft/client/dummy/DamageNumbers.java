package dev.wyverncraft.client.dummy;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.damage.ElementColors;
import dev.wyverncraft.damage.rules.Critical;
import dev.wyverncraft.damage.rules.HitZones;
import dev.wyverncraft.dummy.DamageShown;
import dev.wyverncraft.dummy.HitSeries;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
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

    // Critical and feeble hits. The marks match tools/make_damage_marks.py.
    private static final RenderType MARKS = RenderType.text(Wyverncraft.id("textures/entity/damage_marks.png"));
    private static final float MARKS_WIDTH = 64, MARKS_HEIGHT = 32;
    private static final int BURST_WIDTH = 52, BURST_HEIGHT = 28, CHEVRONS_LEFT = 54, CHEVRONS_WIDTH = 9, CHEVRONS_HEIGHT = 11;
    private static final float CRITICAL_SCALE = 1.25f, FEEBLE_SCALE = 0.8f;
    private static final int POP_TICKS = 5;
    private static final int DULL = 0x8C8E92;

    private static final class Number {
        final int dummyId;
        final Vec3 from;
        final FormattedCharSequence physical, elemental;
        final int color, outline, elementColor;
        final Critical critical;
        final float scale;
        /** Blocks above its natural place, to leave room for the next ones. */
        float push, pushBefore;
        int age;

        Number(DamageShown message, Vec3 from) {
            Look look = Look.of(message.zone());
            dummyId = message.dummyId();
            this.from = from;
            physical = text(message.physical());
            critical = message.critical();
            color = critical == Critical.FEEBLE ? FastColor.ARGB32.lerp(0.6f, look.color, DULL) : look.color;
            outline = look.outline;
            scale = look.scale * (critical == Critical.CRITICAL ? CRITICAL_SCALE : critical == Critical.FEEBLE ? FEEBLE_SCALE : 1);
            boolean hasElement = message.element() != null && message.elemental() > 0;
            elemental = hasElement ? text(message.elemental()) : null;
            elementColor = hasElement ? ElementColors.of(message.element()) : 0;
        }

        private static FormattedCharSequence text(float damage) {
            return Component.literal(HitSeries.format(damage)).getVisualOrderText();
        }

        /** A critical number is surrounded by its burst. */
        float height() {
            return scale * LINE * (critical == Critical.CRITICAL ? 1.6f : 1);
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
            float scale = number.scale * pop(number.critical, age);
            pose.pushPose();
            pose.translate(at.x, at.y + age * RISE_PER_TICK + Mth.lerp(partialTick, number.pushBefore, number.push), at.z);
            pose.mulPose(camera.rotation());
            pose.scale(scale, -scale, scale);
            draw(number, mc.font, pose, buffers, alpha << 24);
            pose.popPose();
        }
        buffers.endBatch();
    }

    /** The physical number is in the middle, so that it does not move when there is an elemental one. */
    private static void draw(Number number, Font font, PoseStack pose, MultiBufferSource buffers, int alpha) {
        float width = font.width(number.physical);
        mark(number.critical, width, pose, buffers, alpha);
        font.drawInBatch8xOutline(number.physical, -width / 2, -4, alpha | number.color, alpha | number.outline, pose.last().pose(),
                buffers, LightTexture.FULL_BRIGHT);
        if (number.elemental != null) {
            float gap = number.critical == Critical.CRITICAL ? burstWidth(width) / 2 - width / 2 : ELEMENT_GAP;
            // Both stand on the same line.
            pose.translate(width / 2 + gap, 3, 0);
            pose.scale(ELEMENT_SCALE, ELEMENT_SCALE, ELEMENT_SCALE);
            font.drawInBatch8xOutline(number.elemental, 0, -7, alpha | number.elementColor,
                    alpha | FastColor.ARGB32.lerp(0.8f, number.elementColor, 0) & 0xFFFFFF, pose.last().pose(), buffers, LightTexture.FULL_BRIGHT);
        }
    }

    /** A critical number lands bigger than it stays. */
    private static float pop(Critical critical, float age) {
        float left = critical == Critical.CRITICAL ? Math.max(0, 1 - age / POP_TICKS) : 0;
        return 1 + 0.5f * left * left;
    }

    private static float burstWidth(float textWidth) {
        return textWidth + 26;
    }

    private static void mark(Critical critical, float width, PoseStack pose, MultiBufferSource buffers, int alpha) {
        switch (critical) {
            case CRITICAL -> sprite(pose, buffers, -burstWidth(width) / 2, -13, burstWidth(width), 26, 0, BURST_WIDTH, BURST_HEIGHT, alpha);
            case FEEBLE -> sprite(pose, buffers, -width / 2 - CHEVRONS_WIDTH - 3, -5, CHEVRONS_WIDTH, CHEVRONS_HEIGHT, CHEVRONS_LEFT,
                    CHEVRONS_WIDTH, CHEVRONS_HEIGHT, alpha);
            case NONE -> {}
        }
    }

    /** @param u left of the zone in the texture, which starts at its top */
    private static void sprite(PoseStack pose, MultiBufferSource buffers, float x, float y, float width, float height, float u,
                               float uWidth, float vHeight, int alpha) {
        var buffer = buffers.getBuffer(MARKS);
        var matrix = pose.last().pose();
        float left = u / MARKS_WIDTH, right = (u + uWidth) / MARKS_WIDTH, bottom = vHeight / MARKS_HEIGHT;
        int white = alpha | 0xFFFFFF;
        // Just behind the text.
        buffer.addVertex(matrix, x, y, -0.5f).setColor(white).setUv(left, 0).setLight(LightTexture.FULL_BRIGHT);
        buffer.addVertex(matrix, x, y + height, -0.5f).setColor(white).setUv(left, bottom).setLight(LightTexture.FULL_BRIGHT);
        buffer.addVertex(matrix, x + width, y + height, -0.5f).setColor(white).setUv(right, bottom).setLight(LightTexture.FULL_BRIGHT);
        buffer.addVertex(matrix, x + width, y, -0.5f).setColor(white).setUv(right, 0).setLight(LightTexture.FULL_BRIGHT);
    }
}
