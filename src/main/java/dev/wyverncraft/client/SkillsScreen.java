package dev.wyverncraft.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.armour.Armour;
import dev.wyverncraft.armour.Skills;
import dev.wyverncraft.armour.rules.Condition;
import dev.wyverncraft.armour.rules.Worn;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * The active skills: their level, what it does, whether that counts now, and the items it comes from. A key opens it, and so does a
 * button of the inventory. It fits in the smallest window of the game, 320 by 240.
 */
@EventBusSubscriber(modid = Wyverncraft.ID, value = Dist.CLIENT)
public final class SkillsScreen extends Screen {
    static final KeyMapping KEY = new KeyMapping("key.wyverncraft.skills", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_K, "key.categories.wyverncraft");

    private static final int WIDTH = 260, HEIGHT = 220, BORDER = 6, TOP = 22, BOTTOM = HEIGHT - 30;
    private static final int LINE = 10, GAP = 5, ICON = 9, INDENT = 16, SCROLL_STEP = 20;
    private static final int INNER = WIDTH - 2 * BORDER;

    /** Null when it was opened from the game itself. */
    @Nullable
    private final Screen parent;
    private List<Line> lines = List.of();
    private int left, top, scroll;

    /** @param icon of the skill that begins here, or null */
    private record Line(@Nullable String icon, FormattedCharSequence text, int color, Component level) {}

    private SkillsScreen(@Nullable Screen parent) {
        super(Component.translatable("skills.wyverncraft.title"));
        this.parent = parent;
    }

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        while (KEY.consumeClick()) {
            if (mc.player != null && mc.screen == null) {
                mc.setScreen(new SkillsScreen(null));
            }
        }
    }

    @SubscribeEvent
    static void onOpen(ScreenEvent.Init.Post event) {
        if (event.getScreen() instanceof InventoryScreen inventory) {
            // Beside the recipe book.
            event.addListener(new Opener(inventory, 126, 61));
        } else if (event.getScreen() instanceof CreativeModeInventoryScreen creative) {
            event.addListener(new Opener(creative, 169, 18));
        }
    }

    /** The recipe book moves the inventory, and the creative screen has other tabs. */
    @SubscribeEvent
    static void beforeRender(ScreenEvent.Render.Pre event) {
        for (var child : event.getScreen().children()) {
            if (child instanceof Opener opener) {
                opener.follow();
            }
        }
    }

    private static final class Opener extends AbstractWidget {
        private static final String ICON_OF = "wyverncraft:attack";
        private final AbstractContainerScreen<?> screen;
        private final int x, y;

        private Opener(AbstractContainerScreen<?> screen, int x, int y) {
            super(0, 0, 20, 18, Component.translatable("skills.wyverncraft.open"));
            this.screen = screen;
            this.x = x;
            this.y = y;
            setTooltip(Tooltip.create(getMessage()));
            follow();
        }

        private void follow() {
            setPosition(screen.getGuiLeft() + x, screen.getGuiTop() + y);
            visible = !(screen instanceof CreativeModeInventoryScreen creative) || creative.isInventoryOpen();
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            graphics.fill(getX(), getY(), getX() + width, getY() + height, isHoveredOrFocused() ? 0xFFFFFFFF : Panel.EDGE);
            graphics.fill(getX() + 1, getY() + 1, getX() + width - 1, getY() + height - 1, Panel.WELL);
            SkillsScreen.icon(graphics, ICON_OF, getX() + 5, getY() + 4);
        }

        @Override
        public void onClick(double mouseX, double mouseY) {
            Minecraft.getInstance().setScreen(new SkillsScreen(screen));
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }
    }

    static void icon(GuiGraphics graphics, String skill, int x, int y) {
        graphics.blit(SkillText.icon(skill), x, y, 0, 0, ICON, ICON, ICON, ICON);
    }

    @Override
    protected void init() {
        left = (width - WIDTH) / 2;
        top = (height - HEIGHT) / 2;
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> onClose()).bounds(left + WIDTH / 2 - 50, top + HEIGHT - 25, 100, 20).build());
        tick();
    }

    /** Made again on each tick: a fight goes on behind this. */
    @Override
    public void tick() {
        var player = minecraft.player;
        Worn worn = Armour.worn(player);
        var known = Armour.catalogue(player.registryAccess());
        Map<String, MutableComponent> origins = new TreeMap<>();
        Map<String, Integer> given = new TreeMap<>();
        Armour.equipped(player).forEach(item -> add(origins, given, item.stack().getHoverName(), Worn.levels(item.source(), known)));
        worn.sets().forEach((id, count) -> add(origins, given, Component.translatable("tooltip.wyverncraft.set", Armour.setName(id), count),
                Worn.setLevels(id, count, known)));
        worn.groups().forEach((id, count) -> add(origins, given, Component.translatable("tooltip.wyverncraft.set", Armour.groupName(id), count),
                Worn.groupLevels(id, count, known)));
        var now = Skills.now(player);
        List<Line> all = new ArrayList<>();
        worn.skills().forEach((id, level) -> {
            var skill = known.skill(id);
            int lost = given.get(id) - level;
            all.add(new Line(id, Armour.skillName(id).getVisualOrderText(), Panel.HEADING, lost > 0
                    ? Component.translatable("skills.wyverncraft.lost", level, skill.maxLevel(), lost) : Component.literal(level + "/" + skill.maxLevel())));
            SkillText.lines(skill.level(level)).forEach((condition, text) ->
                    split(all, text, condition == Condition.ALWAYS ? Panel.TEXT : now.contains(condition) ? Panel.GOOD : Panel.FAINT));
            split(all, origins.get(id), 0x6F8FA0);
        });
        if (all.isEmpty()) {
            split(all, Component.translatable("skills.wyverncraft.none"), Panel.FAINT);
        }
        lines = all;
        scroll = Mth.clamp(scroll, 0, Math.max(0, height(lines) - (BOTTOM - TOP)));
    }

    private static void add(Map<String, MutableComponent> origins, Map<String, Integer> given, Component name, Map<String, Integer> levels) {
        levels.forEach((id, level) -> {
            given.merge(id, level, Integer::sum);
            var origin = Component.translatable("skills.wyverncraft.from", name, level);
            origins.merge(id, origin, (before, more) -> before.append(", ").append(more));
        });
    }

    private void split(List<Line> all, Component text, int color) {
        font.split(text, INNER - INDENT - 6).forEach(part -> all.add(new Line(null, part, color, CommonComponents.EMPTY)));
    }

    /** With some air above each skill. */
    private static int height(List<Line> lines) {
        return 2 + lines.size() * LINE + GAP * (int) lines.stream().filter(line -> line.icon() != null).count();
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(graphics, mouseX, mouseY, partialTick);
        Panel.frame(graphics, left, top, WIDTH, HEIGHT);
        graphics.drawString(font, title, left + BORDER + 2, top + 8, Panel.HEADING);
        int x = left + BORDER, from = top + TOP, to = top + BOTTOM, y = from - scroll;
        graphics.fill(x, from, x + INNER, to, Panel.WELL);
        graphics.enableScissor(x, from, x + INNER, to);
        for (Line line : lines) {
            if (line.icon() != null) {
                y += GAP;
                icon(graphics, line.icon(), x + 4, y);
                graphics.drawString(font, line.level(), x + INNER - 6 - font.width(line.level()), y + 1, Panel.TEXT);
            }
            graphics.drawString(font, line.text(), x + (lines.getFirst().icon() == null ? 4 : INDENT), y + 1, line.color());
            y += LINE;
        }
        graphics.disableScissor();
        Panel.bar(graphics, x + INNER, from, to, scroll, height(lines));
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        scroll = Mth.clamp(scroll - (int) (scrollY * SCROLL_STEP), 0, Math.max(0, height(lines) - (BOTTOM - TOP)));
        return true;
    }

    /** The keys that open it close it too. */
    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (KEY.matches(key, scan) || minecraft.options.keyInventory.matches(key, scan)) {
            onClose();
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
