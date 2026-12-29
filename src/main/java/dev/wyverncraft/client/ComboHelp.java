package dev.wyverncraft.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.wyverncraft.api.WeaponFamilies;
import dev.wyverncraft.combat.Combat;
import dev.wyverncraft.combat.Swings;
import dev.wyverncraft.combat.rules.CombatState;
import dev.wyverncraft.combat.rules.ComboStep;
import dev.wyverncraft.combat.rules.Stance;
import dev.wyverncraft.equipment.Equipment;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/** In the bottom right corner, the current move and what each button does next, for any family of weapons. */
final class ComboHelp {
    static final KeyMapping KEY = new KeyMapping("key.wyverncraft.combo_help", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_J, "key.categories.wyverncraft");

    private static final int MARGIN = 6, PADDING = 5, LINE = 11, GAP = 8;
    /** Half of the hotbar with the attack indicator beside it, and the height of all that is above it. */
    private static final int HOTBAR = 91 + 24, ABOVE_HOTBAR = 54;
    /** Without this much room beside the hotbar it always stays above, rather than go up and down with what it says. */
    private static final int ROOM = 240;
    /** The subtitles of the game take the same corner. */
    private static final int ABOVE_SUBTITLES = 80;
    private static final int KEY_COLOUR = 0xFFE0B040, KEY_LATER = 0xFF8F7638;

    private ComboHelp() {}

    private record Line(Component key, Component move, boolean ready) {}

    static void tick() {
        if (ClientCombat.consumeAll(KEY)) {
            EffectsConfig.toggleComboHelp();
            Minecraft.getInstance().gui.setOverlayMessage(
                    Component.translatable(EffectsConfig.helpsWithCombos() ? "combo.wyverncraft.shown" : "combo.wyverncraft.hidden"), false);
        }
    }

    static void render(GuiGraphics graphics, DeltaTracker delta) {
        var mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || mc.player.isSpectator() || !EffectsConfig.helpsWithCombos()) {
            return;
        }
        var family = WeaponFamilies.of(Equipment.weapon(mc.player));
        List<ComboStep> steps = family == null ? List.of() : Swings.next(mc.player, ClientSwings.isMoving(mc.player));
        if (steps.isEmpty()) {
            return;
        }
        ResourceLocation id = WeaponFamilies.REGISTRY.getKey(family);
        List<Line> lines = new ArrayList<>();
        steps.forEach(step -> lines.add(new Line(press(step), result(id, step), step.ready())));
        Component title = title(id, Combat.get(mc.player));

        var font = mc.font;
        int keys = lines.stream().mapToInt(line -> font.width(line.key)).max().orElse(0);
        int moves = lines.stream().mapToInt(line -> font.width(line.move)).max().orElse(0);
        int width = Math.max(font.width(title), keys + GAP + moves) + 2 * PADDING, height = (lines.size() + 1) * LINE + 2 * PADDING - 1;
        int x = graphics.guiWidth() - MARGIN - width;
        int kept = mc.options.showSubtitles().get() ? ABOVE_SUBTITLES : Math.min(x, graphics.guiWidth() - ROOM) < graphics.guiWidth() / 2 + HOTBAR ? ABOVE_HOTBAR : MARGIN;
        int y = graphics.guiHeight() - kept - height;
        Panel.light(graphics, x, y, width, height);
        graphics.drawString(font, title, x + PADDING, y + PADDING, Panel.HEADING);
        for (Line line : lines) {
            y += LINE;
            graphics.drawString(font, line.key, x + PADDING, y + PADDING, line.ready ? KEY_COLOUR : KEY_LATER);
            graphics.drawString(font, line.move, x + PADDING + keys + GAP, y + PADDING, line.ready ? Panel.TEXT : Panel.FAINT);
        }
    }

    /** Where the hunter is. */
    private static Component title(ResourceLocation family, CombatState state) {
        return state.move().isEmpty() ? Component.translatable(state.stance() == Stance.GUARDING ? "combo.wyverncraft.guard" : "combo.wyverncraft.start")
                : level(name(family, state.move()), state.isCharging() ? state.chargeLevel() : state.charge());
    }

    private static Component press(ComboStep step) {
        var options = Minecraft.getInstance().options;
        Component key = switch (step.button()) {
            case PRIMARY -> options.keyAttack.getTranslatedKeyMessage();
            case SECONDARY -> options.keyUse.getTranslatedKeyMessage();
            case BOTH -> Component.empty().append(options.keyAttack.getTranslatedKeyMessage()).append(" + ").append(options.keyUse.getTranslatedKeyMessage());
            case FOCUS -> ClientCombat.FOCUS_KEY.getTranslatedKeyMessage();
            case SLIDE -> options.keySprint.getTranslatedKeyMessage();
            default -> ClientCombat.GUARD_KEY.getTranslatedKeyMessage();
        };
        return switch (step.way()) {
            case PRESS -> key;
            case HOLD -> Component.translatable("combo.wyverncraft.hold", key);
            case KEEP -> Component.translatable("combo.wyverncraft.keep", key);
            case RELEASE -> Component.translatable("combo.wyverncraft.release", key);
        };
    }

    private static Component result(ResourceLocation family, ComboStep step) {
        CombatState leads = step.leads();
        return leads.stance() == Stance.GUARDING ? Component.translatable("combo.wyverncraft.guard")
                : step.isPower() ? name(family, "power") : level(name(family, leads.move()), leads.charge());
    }

    private static Component level(Component name, int level) {
        return level == 0 ? name : Component.translatable("combo.wyverncraft.level", name, level);
    }

    /** An addon that gives no name still gets words: {@code big_swing} is "Big swing". */
    private static Component name(ResourceLocation family, String move) {
        String words = move.replace('_', ' ');
        return Component.translatableWithFallback("move." + family.getNamespace() + "." + family.getPath() + "." + move,
                Character.toUpperCase(words.charAt(0)) + words.substring(1));
    }
}
