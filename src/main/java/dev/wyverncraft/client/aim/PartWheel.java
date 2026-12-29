package dev.wyverncraft.client.aim;

import com.mojang.blaze3d.platform.InputConstants;
import dev.wyverncraft.damage.Names;
import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.beast.CreaturePart;
import dev.wyverncraft.beast.rules.WheelPart;
import dev.wyverncraft.client.rules.Wheel;
import dev.wyverncraft.combat.Aim;
import dev.wyverncraft.combat.Aims;
import dev.wyverncraft.damage.Weapons;
import dev.wyverncraft.damage.Zones;
import dev.wyverncraft.damage.rules.HitZones;
import dev.wyverncraft.equipment.Equipment;
import net.minecraft.Util;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.CalculatePlayerTurnEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The wheel of the parts of a creature. Its key is held, the mouse chooses instead of turning the view, and letting go aims at the part. It is
 * no screen: the hunter still walks, strikes and rolls.
 */
@EventBusSubscriber(modid = Wyverncraft.ID, value = Dist.CLIENT)
public final class PartWheel {
    public static final KeyMapping KEY = new KeyMapping("key.wyverncraft.aim", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, "key.categories.wyverncraft");

    /** Milliseconds. A shorter press that chose nothing stops aiming. */
    private static final int SHORT_PRESS = 250, FADE_IN = 90;
    /** What the sensitivity has to be for the game not to turn at all, see {@code MouseHandler.turnPlayer}. */
    private static final double NO_TURN = -(double) 0.2F / 0.6F;

    private static final int BACK = 0x10161D, CHOSEN = 0xF5BD4F, LINE = 0xF2EEE4, TEXT = 0xF4F1EA, ON_CHOSEN = 0x1C1710;
    private static final int WOUNDED = 0xFF4A3C, TENDER = 0xFFB066, HARD = 0xAEB4BC, DONE = 0x8E949C;
    private static final int LINE_HEIGHT = 10;
    /** Of the radius: the middle part ends, a gap, the sectors begin. */
    private static final float MIDDLE = 0.37f, RING = 0.41f;
    /** From this radius on, at the smallest scale of a large window, there is room for letters twice as large. */
    private static final float LARGE = 150;

    private static Wheel wheel;
    private static LivingEntity creature;
    private static List<WheelPart> parts = List.of();
    private static long openedAt;
    /** The last part chosen on each kind of creature. */
    private static final Map<EntityType<?>, Integer> LAST = new HashMap<>();

    private PartWheel() {}

    public static boolean isOpen() {
        return wheel != null;
    }

    private static void click(float pitch) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.LEVER_CLICK, pitch, 0.4f));
    }

    // Choosing

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        boolean pressed = false;
        while (KEY.consumeClick()) {
            pressed = true;
        }
        LocalPlayer player = mc.player;
        if (player == null || mc.screen != null || !player.isAlive() || player.isSpectator()) {
            wheel = null;
            return;
        }
        if (wheel == null && pressed) {
            open(player);
        }
        if (wheel == null) {
            return;
        }
        if (!creature.isAlive() || creature.isRemoved() || creature.level() != player.level()) {
            wheel = null;
        } else if (!KEY.isDown()) {
            close(player);
        }
    }

    private static void open(LocalPlayer player) {
        creature = ClientAims.prey(player);
        if (creature == null) {
            Minecraft.getInstance().gui.setOverlayMessage(Component.translatable("hud.wyverncraft.nothing_to_aim_at"), false);
            click(0.6f);
            return;
        }
        parts = ((CreaturePart.Owner) creature).wheel();
        Aim aim = Aims.get(player);
        int chosen = aim.creatureId() == creature.getId() ? aim.part() : LAST.getOrDefault(creature.getType(), 0);
        wheel = new Wheel(parts, Math.min(chosen, parts.size() - 1));
        openedAt = Util.getMillis();
    }

    private static void close(LocalPlayer player) {
        if (wheel.hasMoved() || Util.getMillis() - openedAt >= SHORT_PRESS) {
            LAST.put(creature.getType(), wheel.chosen());
            ClientAims.choose(player, new Aim(creature.getId(), wheel.chosen()));
            click(1.6f);
        } else if (Aims.get(player).equals(Aim.NONE)) {
            Minecraft.getInstance().gui.setOverlayMessage(Component.translatable("hud.wyverncraft.hold_to_aim", KEY.getTranslatedKeyMessage()), false);
        } else {
            ClientAims.choose(player, Aim.NONE);
            click(1);
        }
        wheel = null;
    }

    /** The mouse belongs to the wheel. The game still thinks that it turned the view, by nothing. */
    @SubscribeEvent
    static void onTurn(CalculatePlayerTurnEvent event) {
        if (wheel != null) {
            var mouse = Minecraft.getInstance().mouseHandler;
            double pace = pace(event.getMouseSensitivity());
            int before = wheel.chosen();
            wheel.move(mouse.getXVelocity() * pace, mouse.getYVelocity() * pace);
            if (wheel.chosen() != before) {
                click(1.8f);
            }
            stopTurning(event);
        }
    }

    /** What the game multiplies the movement of the mouse by, 1 at the ordinary sensitivity. */
    public static double pace(double sensitivity) {
        double pace = sensitivity * 0.6 + 0.2;
        return pace * pace * pace * 8;
    }

    public static void stopTurning(CalculatePlayerTurnEvent event) {
        event.setMouseSensitivity(NO_TURN);
        event.setCinematicCameraEnabled(false);
    }

    @SubscribeEvent
    static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        wheel = null;
        creature = null;
    }

    // Drawing

    public static void render(GuiGraphics graphics, DeltaTracker delta) {
        var mc = Minecraft.getInstance();
        if (wheel == null || mc.player == null || mc.options.hideGui) {
            return;
        }
        float seen = Mth.clamp((Util.getMillis() - openedAt) / (float) FADE_IN, 0, 1);
        int alpha = (int) (seen * 255);
        if (alpha < 8) {
            return;
        }
        int width = graphics.guiWidth(), height = graphics.guiHeight();
        // On the left of the hunter, who is close to the middle, and never higher than the window.
        float radius = Math.min(Math.max(82, height * 0.2f), Math.min(height * 0.31f, (width / 2f - 20) / 2));
        float x = Math.max(radius + 6, width * 0.205f), y = height * 0.53f;
        for (int i = 0; i < parts.size(); i++) {
            draw(graphics, mc.font, i, x, y, radius, alpha);
        }
        // Where the mouse is, at most between the words and the edge.
        float far = radius * 0.94f, dotX = x + (float) wheel.x() * far, dotY = y + (float) wheel.y() * far;
        if (wheel.hasMoved()) {
            Shapes.disc(graphics, dotX, dotY, 2.6f, color(0, alpha));
            Shapes.disc(graphics, dotX, dotY, 1.8f, color(0xFFFFFF, alpha));
        }
        hint(graphics, mc.font, width, height, alpha);
    }

    private static int color(int rgb, int alpha) {
        return alpha << 24 | rgb;
    }

    private static void draw(GuiGraphics graphics, Font font, int index, float x, float y, float radius, int alpha) {
        WheelPart part = parts.get(index);
        boolean chosen = wheel.chosen() == index, middle = part.angle() == WheelPart.CENTRE;
        int back = chosen ? color(CHOSEN, alpha * 15 / 16) : color(BACK, alpha * 13 / 16), line = color(LINE, alpha * 15 / 16);
        float textX = x, textY = y, room = 2 * radius * MIDDLE - 4;
        if (middle) {
            float inner = radius * MIDDLE;
            Shapes.disc(graphics, x, y, inner, back);
            Shapes.ring(graphics, x, y, inner - 0.6f, inner + 0.6f, 0, 360, line);
        } else {
            double[] sector = Wheel.sector(parts, index);
            float from = (float) sector[0], to = (float) sector[1], inner = radius * RING;
            Shapes.ring(graphics, x, y, inner, radius, from, to, back);
            Shapes.ring(graphics, x, y, inner - 0.6f, inner + 0.6f, from, to, line);
            Shapes.ring(graphics, x, y, radius - 0.6f, radius + 0.6f, from, to, line);
            // Its neighbour draws the other side. The lines come before every text.
            Shapes.ray(graphics, x, y, inner, radius, from, 0.6f, line);
            float at = (inner + radius) / 2, angle = part.angle() * Mth.DEG_TO_RAD;
            textX += Mth.sin(angle) * at;
            textY -= Mth.cos(angle) * at;
            // As wide as the ring on the sides, wider above and under the middle.
            float aside = Math.abs(Mth.sin(angle));
            room = Mth.lerp(aside, (float) (2 * at * Math.sin(Math.min(90, to - from) / 2 * Mth.DEG_TO_RAD)) - 10, radius - inner - 3);
        }
        text(graphics, font, part, textX, textY, room, radius >= LARGE ? 2 : 1, chosen, alpha);
    }

    private static void text(GuiGraphics graphics, Font font, WheelPart part, float x, float y, float room, int size, boolean chosen, int alpha) {
        Component name = name(creature.getType(), part.name()), state = state(part);
        List<FormattedCharSequence> lines = new ArrayList<>();
        // One word a line rather than small letters.
        if (font.width(name) * size <= room - 4) {
            lines.add(name.getVisualOrderText());
        } else {
            for (String word : name.getString().split(" ")) {
                lines.add(Component.literal(word).getVisualOrderText());
            }
        }
        lines.add(state.getVisualOrderText());
        float widest = lines.stream().mapToInt(font::width).max().orElse(1), scale = Math.min(size, (room + 4) / widest);
        var pose = graphics.pose();
        pose.pushPose();
        pose.translate(Math.round(x), Math.round(y - lines.size() * LINE_HEIGHT * scale / 2), 0);
        pose.scale(scale, scale, 1);
        for (int i = 0; i < lines.size(); i++) {
            boolean last = i == lines.size() - 1;
            int color = chosen ? ON_CHOSEN : last ? stateColor(part) : TEXT;
            graphics.drawString(font, lines.get(i), -font.width(lines.get(i)) / 2, i * LINE_HEIGHT + (last ? 2 : 0), color(color, alpha), false);
        }
        pose.popPose();
    }

    /** In the words of the mod of the creature, or in ours for what every beast has: a head, a tail. */
    public static Component name(EntityType<?> species, String part) {
        return Names.part(species, part);
    }

    /** An open wound first, then broken or cut, then what can be cut, then how much it lets the weapon of the player through. */
    private static Component state(WheelPart part) {
        boolean cut = part.fate() == WheelPart.Fate.SEVERED, broken = isBroken(part);
        String state = isWounded(part) ? "wounded" : broken ? cut ? "severed" : "broken" : cut ? "can_be_severed" : zone(part) >= HitZones.WEAK_FROM ? "tender" : isHard(part) ? "hard" : "medium";
        return Component.translatable("hud.wyverncraft.part_" + state);
    }

    private static int stateColor(WheelPart part) {
        return isWounded(part) ? WOUNDED : isBroken(part) ? DONE : zone(part) >= HitZones.WEAK_FROM ? TENDER : isHard(part) ? HARD : TEXT;
    }

    private static boolean isWounded(WheelPart part) {
        return ((CreaturePart.Owner) creature).isWounded(part);
    }

    private static boolean isBroken(WheelPart part) {
        return ((CreaturePart.Owner) creature).isBroken(part);
    }

    private static boolean isHard(WheelPart part) {
        return zone(part) <= HitZones.HARD_BELOW;
    }

    private static float zone(WheelPart part) {
        return Zones.of(creature, part.kind()).of(Weapons.stats(Equipment.weapon(Minecraft.getInstance().player)).type());
    }

    /** At the bottom, over the hotbar: nobody changes items meanwhile. On several lines in a small window. */
    private static void hint(GuiGraphics graphics, Font font, int width, int height, int alpha) {
        List<Component> all = List.of(Component.translatable("hud.wyverncraft.wheel_hold"), Component.translatable("hud.wyverncraft.wheel_release"),
                Component.translatable("hud.wyverncraft.wheel_tap"));
        int most = width - 40;
        List<Component> lines = new ArrayList<>();
        for (Component part : all) {
            Component longer = lines.isEmpty() ? part : Component.empty().append(lines.getLast()).append("  |  ").append(part);
            if (lines.isEmpty() || font.width(longer) > most) {
                lines.add(part);
            } else {
                lines.set(lines.size() - 1, longer);
            }
        }
        Component key = KEY.getTranslatedKeyMessage();
        int box = Math.max(11, font.width(key) + 6), text = lines.stream().mapToInt(font::width).max().orElse(0);
        int all2 = box + 6 + text, left = (width - all2) / 2, high = lines.size() * LINE_HEIGHT + 2, top = height - high - 8;
        graphics.fill(left - 7, top - 5, left + all2 + 7, top + high + 3, color(BACK, alpha * 13 / 16));
        int middle = top + (high - 13) / 2;
        graphics.fill(left, middle, left + box, middle + 12, color(LINE, alpha));
        graphics.drawString(font, key, left + (box - font.width(key)) / 2 + 1, middle + 2, color(ON_CHOSEN, alpha), false);
        for (int i = 0; i < lines.size(); i++) {
            graphics.drawString(font, lines.get(i), left + box + 6, top + 1 + i * LINE_HEIGHT, color(TEXT, alpha), false);
        }
    }
}
