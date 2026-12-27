package dev.wyverncraft.client.camera;

import com.mojang.blaze3d.platform.InputConstants;
import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.client.Panel;
import dev.wyverncraft.client.rules.CameraSettings;
import dev.wyverncraft.damage.Names;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.Locale;
import java.util.function.DoubleFunction;
import java.util.function.Supplier;
import java.util.function.ToDoubleFunction;
import java.util.function.UnaryOperator;

/**
 * The settings of the camera, on the right of the window. The hunter stays in sight on its left, where each change shows at once. A key and
 * the list of mods open it. It fits in the smallest window of the game, 320 by 240.
 */
@EventBusSubscriber(modid = Wyverncraft.ID, value = Dist.CLIENT)
public final class CameraScreen extends Screen {
    public static final KeyMapping KEY = new KeyMapping("key.wyverncraft.camera", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_F6, "key.categories.wyverncraft");

    private static final int WIDTH = 184, HEIGHT = 226, BORDER = 6, INNER = WIDTH - 2 * BORDER, TOP = 20, ROW = 22;
    private static final int VALUE = 0xFFF5BD4F, LABEL = 0xFF000000 | Panel.TEXT, RAIL = 0xFF4A4038;
    private static final double DISTANCE_STEP = 0.5, HEIGHT_STEP = 0.1, SIDE_STEP = 0.1;

    @Nullable
    private final Screen parent;
    private int left, top;

    /** @param parent null when it was opened from the game itself */
    public CameraScreen(@Nullable Screen parent) {
        super(Component.translatable("camera.wyverncraft.title"));
        this.parent = parent;
    }

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        while (KEY.consumeClick()) {
            if (mc.player != null && mc.screen == null) {
                mc.setScreen(new CameraScreen(null));
            }
        }
    }

    static Component text(Enum<?> value) {
        return Component.translatable("camera.wyverncraft." + value.getDeclaringClass().getSimpleName().toLowerCase(Locale.ROOT) + "." + Names.of(value));
    }

    // What it changes

    private static void change(UnaryOperator<CameraSettings> change) {
        CameraConfig.set(change.apply(CameraConfig.get()));
    }

    @Override
    protected void init() {
        left = width - WIDTH - Math.min(12, (width - WIDTH) / 12);
        top = (height - HEIGHT) / 2;
        int x = left + BORDER, y = top + TOP, third = (INNER - 4) / 3;
        for (var preset : CameraSettings.Preset.values()) {
            addRenderableWidget(new PresetButton(preset, x + preset.ordinal() * (third + 2), y, third));
        }
        y += 24;
        addRenderableWidget(new Slide(x, y, "distance", CameraSettings.CLOSEST, CameraSettings.FARTHEST, DISTANCE_STEP, CameraSettings::distance,
                CameraSettings::withDistance, value -> Component.translatable("camera.wyverncraft.blocks", number(value))));
        addRenderableWidget(new Slide(x, y += ROW, "height", 0, CameraSettings.HIGHEST, HEIGHT_STEP, CameraSettings::height,
                CameraSettings::withHeight, value -> Component.translatable("camera.wyverncraft.blocks", number(value))));
        // One notch before the narrowest: the one of the game.
        addRenderableWidget(new Slide(x, y += ROW, "field", CameraSettings.NARROWEST - 1, CameraSettings.WIDEST, 1,
                settings -> Math.max(settings.fieldOfView(), CameraSettings.NARROWEST - 1),
                (settings, value) -> settings.withFieldOfView(value < CameraSettings.NARROWEST ? CameraSettings.SAME_AS_GAME : (int) value),
                value -> value < CameraSettings.NARROWEST ? Component.translatable("camera.wyverncraft.same_as_game")
                        : Component.translatable("camera.wyverncraft.degrees", (int) value)));
        addRenderableWidget(new Slide(x, y += ROW, "side", -CameraSettings.WIDEST_SIDE, CameraSettings.WIDEST_SIDE, SIDE_STEP, CameraSettings::side,
                CameraSettings::withSide, CameraScreen::side));
        addRenderableWidget(new Pick(x, y += ROW, "active", () -> text(CameraConfig.get().active()),
                settings -> settings.withActive(next(settings.active(), CameraSettings.Active.values()))));
        addRenderableWidget(new Pick(x, y += ROW, "switches", () -> CameraConfig.get().switches() ? CommonComponents.GUI_YES : CommonComponents.GUI_NO,
                settings -> settings.withSwitches(!settings.switches())));
        addRenderableWidget(new Pick(x, y += ROW, "follow", () -> text(CameraConfig.get().follow()),
                settings -> settings.withFollow(next(settings.follow(), CameraSettings.Follow.values()))));
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> onClose()).bounds(left + WIDTH / 2 - 50, top + HEIGHT - 24, 100, 18).build());
        HuntingCamera.preview(true);
    }

    private static <E extends Enum<E>> E next(E value, E[] values) {
        return values[(value.ordinal() + 1) % values.length];
    }

    /** Which side, and how far. */
    static Component side(double value) {
        return value == 0 ? Component.translatable("camera.wyverncraft.side.centre")
                : Component.translatable("camera.wyverncraft.side." + (value < 0 ? "left" : "right"), number(Math.abs(value)));
    }

    private static String number(double value) {
        String text = String.format(Locale.ROOT, "%.1f", value);
        return text.endsWith(".0") ? text.substring(0, text.length() - 2) : text.replace('.', Component.translatable("camera.wyverncraft.comma").getString().charAt(0));
    }

    /** Called however it closes, even by a blow. */
    @Override
    public void removed() {
        CameraConfig.save();
        HuntingCamera.preview(false);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (KEY.matches(key, scan)) {
            onClose();
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    // How it looks

    /** Neither blur nor shade over the world: it is what the settings are about. */
    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if (minecraft.level == null) {
            super.renderBackground(graphics, mouseX, mouseY, partialTick);
        }
        Panel.light(graphics, left, top, WIDTH, HEIGHT);
        graphics.drawString(font, title, left + BORDER + 2, top + 7, Panel.HEADING);
    }

    private static final class PresetButton extends AbstractButton {
        private final CameraSettings.Preset preset;

        private PresetButton(CameraSettings.Preset preset, int x, int y, int width) {
            super(x, y, width, 18, text(preset));
            this.preset = preset;
            setTooltip(Tooltip.create(Component.translatable("camera.wyverncraft.preset." + Names.of(preset) + ".tip")));
        }

        @Override
        public void onPress() {
            change(settings -> settings.with(preset));
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            boolean chosen = CameraConfig.get().is(preset);
            graphics.fill(getX(), getY(), getX() + width, getY() + height, chosen ? VALUE : Panel.WELL);
            graphics.renderOutline(getX(), getY(), width, height, isHoveredOrFocused() ? 0xFFFFFFFF : Panel.EDGE);
            var font = Minecraft.getInstance().font;
            graphics.drawString(font, getMessage(), getX() + (width - font.width(getMessage())) / 2, getY() + 5, chosen ? 0xFF1C1710 : LABEL, false);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }
    }

    private static void row(GuiGraphics graphics, int x, int y, Component label, Component value, boolean lit) {
        var font = Minecraft.getInstance().font;
        if (lit) {
            graphics.fill(x, y, x + INNER, y + ROW - 1, 0x30FFFFFF);
        }
        graphics.drawString(font, label, x + 3, y + 5, LABEL);
        graphics.drawString(font, value, x + INNER - 3 - font.width(value), y + 5, VALUE);
        graphics.fill(x + 3, y + ROW - 4, x + INNER - 3, y + ROW - 3, RAIL);
    }

    /** One of a few choices: each press goes to the next one. */
    private static final class Pick extends AbstractButton {
        private final Component label;
        private final Supplier<Component> value;
        private final UnaryOperator<CameraSettings> next;

        private Pick(int x, int y, String name, Supplier<Component> value, UnaryOperator<CameraSettings> next) {
            super(x, y, INNER, ROW, CommonComponents.EMPTY);
            this.label = Component.translatable("camera.wyverncraft." + name);
            this.value = value;
            this.next = next;
            setTooltip(Tooltip.create(Component.translatable("camera.wyverncraft." + name + ".tip")));
        }

        @Override
        public Component getMessage() {
            return CommonComponents.optionNameValue(label, value.get());
        }

        @Override
        public void onPress() {
            change(next);
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            row(graphics, getX(), getY(), label, value.get(), isHoveredOrFocused());
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }
    }

    private interface Setter {
        CameraSettings set(CameraSettings settings, double value);
    }

    private static final class Slide extends AbstractSliderButton {
        private final Component label;
        private final double from, to, step;
        private final ToDoubleFunction<CameraSettings> getter;
        private final Setter setter;
        private final DoubleFunction<Component> text;

        private Slide(int x, int y, String name, double from, double to, double step, ToDoubleFunction<CameraSettings> getter, Setter setter,
                      DoubleFunction<Component> text) {
            super(x, y, INNER, ROW, CommonComponents.EMPTY, 0);
            this.label = Component.translatable("camera.wyverncraft." + name);
            this.from = from;
            this.to = to;
            this.step = step;
            this.getter = getter;
            this.setter = setter;
            this.text = text;
        }

        private double chosen() {
            return Math.round((from + value * (to - from)) / step) * step;
        }

        @Override
        protected void updateMessage() {}

        @Override
        public Component getMessage() {
            // Asked by the constructor of the game before ours has run.
            return text == null ? CommonComponents.EMPTY : CommonComponents.optionNameValue(label, text.apply(getter.applyAsDouble(CameraConfig.get())));
        }

        @Override
        protected void applyValue() {
            change(settings -> setter.set(settings, chosen()));
        }

        /** By one notch: the game would move it by less than that. */
        @Override
        public boolean keyPressed(int key, int scan, int modifiers) {
            if (key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_RIGHT) {
                double now = getter.applyAsDouble(CameraConfig.get()) + (key == GLFW.GLFW_KEY_LEFT ? -step : step);
                change(settings -> setter.set(settings, Math.clamp(Math.round(now / step) * step, from, to)));
                return true;
            }
            return super.keyPressed(key, scan, modifiers);
        }

        @Override
        public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            double now = getter.applyAsDouble(CameraConfig.get());
            // A preset may have moved it.
            value = (now - from) / (to - from);
            row(graphics, getX(), getY(), label, text.apply(now), isHoveredOrFocused());
            int rail = INNER - 10, at = getX() + 3 + (int) (rail * value), y = getY() + ROW - 5;
            // From nothing, which is in the middle when it goes both ways.
            int zero = getX() + 3 + (int) (rail * Math.clamp(-from / (to - from), 0, 1)) + (from < 0 ? 2 : 0);
            graphics.fill(Math.min(zero, at + 2), y, Math.max(zero, at + 2), y + 2, Panel.EDGE);
            graphics.fill(at, y - 2, at + 4, y + 4, VALUE);
        }
    }
}
