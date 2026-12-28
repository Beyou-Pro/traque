package dev.wyverncraft.client.bestiary;

import dev.wyverncraft.beast.rules.BeastSize;
import dev.wyverncraft.bestiary.Bestiary;
import dev.wyverncraft.bestiary.rules.Weakness;
import dev.wyverncraft.client.Panel;
import dev.wyverncraft.client.bestiary.BestiaryArt.Mark;
import dev.wyverncraft.damage.Names;
import dev.wyverncraft.damage.rules.Element;
import dev.wyverncraft.damage.rules.HitZones;
import dev.wyverncraft.damage.rules.PhysicalType;
import dev.wyverncraft.hunt.HunterPoints;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.List;

/**
 * The open bestiary. First its contents, where what was never observed is only a shadow, then four pages for each species that was: the beast and
 * its numbers, what it fears and its parts, then its {@link FieldNotes}. The game goes on behind. It fits in the smallest window, 320 by 240.
 */
public final class BestiaryScreen extends Screen {
    /** Between the borders of a page. */
    static final int PAGE = 130, LEFT_PAGE = 16, RIGHT_PAGE = 162, PAGE_TOP = 17, FOOT = 178;
    private static final int TILES = 6, TILE_WIDTH = 63, TILE_HEIGHT = 50, TILE_GAP = 4;
    /** For each species, two pages at a time. */
    private static final int SPREADS = 2;
    private static final int FRAME_TOP = 34, STATS_TOP = 131;
    static final int STAT = 12;
    private static final int ELEMENTS_TOP = 32, ELEMENT = PAGE / Element.values().length, PIP = 5;
    private static final int PARTS_TOP = 57, ROWS_TOP = 71, ROW = 12, ROWS = (FOOT - ROWS_TOP) / ROW, TYPE = 15;
    private static final int MOST_STARS = 5;
    private static final float DEGREES_PER_TICK = 0.8f, DEGREES_PER_PIXEL = 1.5f, FIRST_TURN = -35;

    /** The species it was left at, or null for its contents. Kept until the game stops. */
    @Nullable
    private static EntityType<?> open;
    /** Its last two pages rather than the first ones. */
    private static boolean notes;

    private final FieldNotes fieldNotes = new FieldNotes();
    private List<Subject> subjects = List.of();
    private int left, top, contents, scroll;
    private float turn = FIRST_TURN;
    /** The reader turns the beast by hand. It no longer turns by itself then. */
    private boolean dragging, turned;

    private BestiaryScreen() {
        super(Component.translatable("item.wyverncraft.bestiary"));
    }

    public static void open() {
        Minecraft.getInstance().setScreen(new BestiaryScreen());
    }

    @Override
    protected void init() {
        left = (width - BestiaryArt.BOOK_WIDTH) / 2;
        top = (height - BestiaryArt.BOOK_HEIGHT) / 2;
        subjects = Subject.all(minecraft.level);
        fill();
    }

    /** The buttons of the pages that are open. */
    private void fill() {
        clearWidgets();
        if (shown() == null) {
            int from = contents * TILES;
            for (int i = from; i < Math.min(subjects.size(), from + TILES); i++) {
                int column = (i - from) % 2, row = (i - from) / 2;
                addRenderableWidget(new Tile(subjects.get(i), left + RIGHT_PAGE + column * (TILE_WIDTH + TILE_GAP), top + PAGE_TOP + row * (TILE_HEIGHT + TILE_GAP)));
            }
        } else {
            Component back = Component.translatable("bestiary.wyverncraft.contents");
            int wide = font.width(back) + 6;
            addRenderableWidget(new Turn(back, left + LEFT_PAGE + (PAGE - wide) / 2, wide, 0));
        }
        if (page() > 0) {
            addRenderableWidget(new Turn(Component.translatable("spectatorMenu.previous_page"), left + LEFT_PAGE, 12, -1));
        }
        if (page() < pages() - 1) {
            addRenderableWidget(new Turn(Component.translatable("spectatorMenu.next_page"), left + RIGHT_PAGE + PAGE - 12, 12, 1));
        }
    }

    // Which pages are open

    private List<Subject> known() {
        return subjects.stream().filter(subject -> subject.known).toList();
    }

    /** Null when the contents are open. */
    @Nullable
    private Subject shown() {
        return known().stream().filter(subject -> subject.species == open).findFirst().orElse(null);
    }

    private int contentPages() {
        return Math.max(1, Mth.positiveCeilDiv(subjects.size(), TILES));
    }

    private int pages() {
        return contentPages() + SPREADS * known().size();
    }

    private int page() {
        Subject shown = shown();
        return shown == null ? contents : contentPages() + SPREADS * known().indexOf(shown) + (notes ? 1 : 0);
    }

    private void show(int page) {
        int to = Mth.clamp(page, 0, pages() - 1);
        if (to == page()) {
            return;
        }
        if (to < contentPages()) {
            contents = to;
            open(null, false);
        } else {
            int spread = to - contentPages();
            open(known().get(spread / SPREADS), spread % SPREADS > 0);
        }
    }

    private void open(@Nullable Subject subject, boolean itsNotes) {
        open = subject == null ? null : subject.species;
        notes = itsNotes;
        turn = FIRST_TURN;
        turned = dragging = false;
        scroll = 0;
        fieldNotes.fromTheTop();
        fill();
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1));
    }

    /** Its sound is that of the page. */
    private abstract static class PageButton extends AbstractButton {
        private PageButton(int x, int y, int width, int height, Component message) {
            super(x, y, width, height, message);
        }

        @Override
        public void playDownSound(SoundManager sounds) {}

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }
    }

    /** At the foot of a page: an arrow, or the way back to the contents. */
    private final class Turn extends PageButton {
        private final int by;

        /** @param by how many pages, or 0 for the contents */
        private Turn(Component message, int x, int width, int by) {
            super(x, top + FOOT, width, 11, message);
            this.by = by;
        }

        @Override
        public void onPress() {
            show(by == 0 ? 0 : page() + by);
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            int color = isHoveredOrFocused() ? BestiaryArt.HEADING : BestiaryArt.FAINT;
            if (by == 0) {
                graphics.drawString(font, getMessage(), getX() + 3, getY() + 2, color, false);
                return;
            }
            for (int i = 0; i < 5; i++) {
                int x = by < 0 ? getX() + 2 + i : getX() + 9 - i;
                graphics.fill(x, getY() + 5 - i, x + 1, getY() + 6 + i, color);
            }
        }
    }

    /** A species in the contents. */
    private final class Tile extends PageButton {
        private final Subject subject;

        private Tile(Subject subject, int x, int y) {
            super(x, y, TILE_WIDTH, TILE_HEIGHT, subject.known ? subject.species.getDescription() : Component.translatable("bestiary.wyverncraft.unknown"));
            this.subject = subject;
            active = subject.known;
        }

        @Override
        public void onPress() {
            open(subject, false);
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            int x = getX(), y = getY();
            graphics.fill(x, y, x + width, y + height, 0x18000000);
            if (active && isHoveredOrFocused()) {
                graphics.fill(x, y, x + width, y + height, BestiaryArt.LIT);
            }
            graphics.renderOutline(x, y, width, height, active && isHoveredOrFocused() ? BestiaryArt.HEADING : BestiaryArt.LINE);
            subject.draw(graphics, x + 1, y + 1, width - 2, height - 12, FIRST_TURN);
            String name = font.plainSubstrByWidth(getMessage().getString(), width - 4);
            graphics.drawString(font, name, x + (width - font.width(name)) / 2, y + height - 10, active ? BestiaryArt.INK : BestiaryArt.FAINT, false);
        }
    }

    @Override
    public void tick() {
        // Something has just changed: a hunt was won, an operator added a species.
        if (subjects.stream().anyMatch(subject -> subject.page != ClientBestiary.page(subject.species))) {
            init();
        }
        subjects.forEach(Subject::tick);
        if (!turned) {
            turn += DEGREES_PER_TICK;
        }
    }

    // What is written

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderTransparentBackground(graphics);
        BestiaryArt.book(graphics, left, top);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        Subject shown = shown();
        List<Component> help = new ArrayList<>();
        if (shown == null) {
            contents(graphics);
            for (var child : children()) {
                if (child instanceof Tile tile && !tile.active && inside(mouseX, mouseY, tile.getX(), tile.getY(), TILE_WIDTH, TILE_HEIGHT)) {
                    help.add(Component.translatable("bestiary.wyverncraft.unknown.help"));
                }
            }
        } else if (notes) {
            fieldNotes.draw(graphics, font, shown, left, top, mouseX, mouseY, help);
        } else {
            portrait(graphics, shown, partialTick);
            elements(graphics, shown, mouseX, mouseY, help);
            parts(graphics, shown, mouseX, mouseY, help);
        }
        if (!help.isEmpty()) {
            graphics.renderComponentTooltip(font, help, mouseX, mouseY);
        }
    }

    static boolean inside(int mouseX, int mouseY, int x, int y, int width, int height) {
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
    }

    private void contents(GuiGraphics graphics) {
        int x = left + LEFT_PAGE, middle = x + PAGE / 2, y = top + PAGE_TOP + 6;
        BestiaryArt.title(graphics, font, title, middle, y, PAGE);
        graphics.fill(x + 20, y + 17, x + PAGE - 20, y + 18, BestiaryArt.LINE);
        var pose = graphics.pose();
        pose.pushPose();
        pose.translate(middle - 24, y + 24, 0);
        pose.scale(3, 3, 1);
        graphics.renderItem(Bestiary.BINOCULARS.toStack(), 0, 0);
        pose.popPose();
        y += 80;
        for (var line : font.split(Component.translatable("bestiary.wyverncraft.how"), PAGE - 8)) {
            graphics.drawString(font, line, middle - font.width(line) / 2, y, BestiaryArt.INK, false);
            y += font.lineHeight + 1;
        }
        Component count = Component.translatable("bestiary.wyverncraft.count", known().size(), subjects.size());
        graphics.drawString(font, count, middle - font.width(count) / 2, top + FOOT - 10, BestiaryArt.HEADING, false);
    }

    private void portrait(GuiGraphics graphics, Subject shown, float partialTick) {
        int x = left + LEFT_PAGE;
        BestiaryArt.title(graphics, font, shown.species.getDescription(), x + PAGE / 2, top + PAGE_TOP, PAGE);
        BestiaryArt.frame(graphics, x, top + FRAME_TOP);
        shown.draw(graphics, x + 3, top + FRAME_TOP + 3, BestiaryArt.FRAME_WIDTH - 6, BestiaryArt.FRAME_HEIGHT - 6,
                turned ? turn : turn + partialTick * DEGREES_PER_TICK);

        int y = top + STATS_TOP;
        stat(graphics, font, x, y, "health", String.valueOf(Math.round(shown.beast().getAttributeBaseValue(Attributes.MAX_HEALTH))));
        BeastSize size = shown.beast().species().size();
        stat(graphics, font, x, y + STAT, "height", Component.translatable("bestiary.wyverncraft.blocks", decimal(size.smallest()), decimal(size.largest())).getString());
        HunterPoints points = HunterPoints.of(shown.species);
        stat(graphics, font, x, y + 2 * STAT, "points", Component.translatable("bestiary.wyverncraft.then", points.first(), points.again()).getString());
        if (shown.stars > 0) {
            stat(graphics, font, x, y + 3 * STAT, "danger", "");
            int all = Math.max(MOST_STARS, shown.stars);
            for (int i = 0; i < all; i++) {
                BestiaryArt.mark(graphics, i < shown.stars ? Mark.STAR : Mark.NO_STAR, x + PAGE - (all - i) * (BestiaryArt.MARK + 1) + 1, y + 3 * STAT - 1);
            }
        }
    }

    /** At most one digit after the comma, that of the language of the reader. */
    static String decimal(double number) {
        return new DecimalFormat("0.#", DecimalFormatSymbols.getInstance(Minecraft.getInstance().getLanguageManager().getJavaLocale())).format(number);
    }

    /** Its name on the left of the page and its value on the right. */
    static void stat(GuiGraphics graphics, Font font, int x, int y, String name, String value) {
        graphics.drawString(font, Component.translatable("bestiary.wyverncraft." + name), x, y, BestiaryArt.FAINT, false);
        graphics.drawString(font, value, x + PAGE - font.width(value), y, BestiaryArt.INK, false);
        graphics.fill(x, y + 9, x + PAGE, y + 10, 0x30000000 | BestiaryArt.LINE & 0xFFFFFF);
    }

    private void elements(GuiGraphics graphics, Subject shown, int mouseX, int mouseY, List<Component> help) {
        int x = left + RIGHT_PAGE, y = top + ELEMENTS_TOP;
        BestiaryArt.heading(graphics, font, Component.translatable("bestiary.wyverncraft.weaknesses"), x, top + PAGE_TOP, PAGE);
        List<HitZones> zones = shown.zones();
        for (Element element : Element.values()) {
            int stars = Weakness.stars(zones, element);
            BestiaryArt.mark(graphics, Mark.of(element), x + (ELEMENT - BestiaryArt.MARK) / 2, y);
            if (stars == 0) {
                BestiaryArt.mark(graphics, Mark.NONE, x + (ELEMENT - BestiaryArt.MARK) / 2, y + 10);
            }
            for (int i = 0; stars > 0 && i < Weakness.MOST; i++) {
                int pip = x + (ELEMENT - Weakness.MOST * (PIP + 1) + 1) / 2 + i * (PIP + 1);
                graphics.fill(pip, y + 12, pip + PIP, y + 12 + PIP, BestiaryArt.FAINT);
                graphics.fill(pip + 1, y + 13, pip + PIP - 1, y + 11 + PIP, i < stars ? BestiaryArt.BAD : BestiaryArt.EMPTY);
            }
            if (inside(mouseX, mouseY, x, y - 2, ELEMENT, 22)) {
                help.add(Names.text(element));
                help.add(Component.translatable("bestiary.wyverncraft.weakness_" + stars).withStyle(ChatFormatting.GRAY));
            }
            x += ELEMENT;
        }
    }

    private void parts(GuiGraphics graphics, Subject shown, int mouseX, int mouseY, List<Component> help) {
        int x = left + RIGHT_PAGE, right = x + PAGE, y = top + PARTS_TOP;
        BestiaryArt.heading(graphics, font, Component.translatable("bestiary.wyverncraft.parts"), x, y, PAGE);
        PhysicalType[] types = PhysicalType.values();
        for (PhysicalType type : types) {
            int column = right - (types.length - type.ordinal()) * TYPE;
            BestiaryArt.mark(graphics, Mark.of(type), column + 4, y - 1);
            if (inside(mouseX, mouseY, column, y - 2, TYPE, 11)) {
                help.add(Component.translatable("bestiary.wyverncraft.type", Names.text(type)));
                help.add(Component.translatable("bestiary.wyverncraft.type.help").withStyle(ChatFormatting.GRAY));
            }
        }
        int lines = Math.min(ROWS, shown.rows.size());
        // The column in the middle is darker, to tell the numbers apart.
        graphics.fill(right - 2 * TYPE + 2, y + 11, right - TYPE + 2, top + ROWS_TOP + lines * ROW, 0x14000000);
        for (int i = 0; i < lines; i++) {
            Subject.Row row = shown.rows.get(scroll + i);
            int line = top + ROWS_TOP + i * ROW;
            if (inside(mouseX, mouseY, x, line, PAGE, ROW)) {
                graphics.fill(x, line, right, line + ROW - 1, BestiaryArt.LIT);
                details(row, help);
            }
            if (row.part().severed() != null) {
                BestiaryArt.mark(graphics, Mark.SEVERED, x, line + 1);
            } else if (row.part().strength() < Float.POSITIVE_INFINITY) {
                BestiaryArt.mark(graphics, Mark.BREAKS, x, line + 1);
            }
            graphics.drawString(font, font.plainSubstrByWidth(row.name().getString(), PAGE - 7 - types.length * TYPE), x + 10, line + 2, BestiaryArt.INK, false);
            for (PhysicalType type : types) {
                String value = String.valueOf(Math.round(row.zones().of(type)));
                int end = right - (types.length - 1 - type.ordinal()) * TYPE;
                graphics.drawString(font, value, end - font.width(value) + 1, line + 2, ink(row.zones().of(type)), false);
            }
        }
        Panel.bar(graphics, right + 3, top + ROWS_TOP, top + ROWS_TOP + ROWS * ROW, scroll * ROW, shown.rows.size() * ROW);
    }

    private static int ink(float zone) {
        return zone >= HitZones.WEAK_FROM ? BestiaryArt.GOOD : zone < HitZones.HARD_BELOW ? BestiaryArt.BAD : BestiaryArt.INK;
    }

    private static void details(Subject.Row row, List<Component> help) {
        help.add(row.name());
        boolean breaks = row.part().strength() < Float.POSITIVE_INFINITY;
        help.add(Component.translatable("bestiary.wyverncraft." + (row.part().severed() != null ? "can_be_severed" : breaks ? "can_break" : "solid"),
                Math.round(row.part().strength())).withStyle(ChatFormatting.GRAY));
        for (PhysicalType type : PhysicalType.values()) {
            float zone = row.zones().of(type);
            help.add(value(Component.translatable("bestiary.wyverncraft.type", Names.text(type)), zone,
                    zone >= HitZones.WEAK_FROM ? ChatFormatting.GREEN : zone < HitZones.HARD_BELOW ? ChatFormatting.RED : ChatFormatting.WHITE));
        }
        for (Element element : Element.values()) {
            help.add(value(Names.text(element), row.zones().of(element), ChatFormatting.WHITE));
        }
    }

    private static Component value(Component name, float zone, ChatFormatting color) {
        return Component.translatable("bestiary.wyverncraft.value", name, Component.literal(String.valueOf(Math.round(zone))).withStyle(color));
    }

    // What it answers to

    private boolean isOnPortrait(double mouseX, double mouseY) {
        return shown() != null && !notes && inside((int) mouseX, (int) mouseY, left + LEFT_PAGE, top + FRAME_TOP, BestiaryArt.FRAME_WIDTH, BestiaryArt.FRAME_HEIGHT);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        dragging = isOnPortrait(mouseX, mouseY);
        return super.mouseClicked(mouseX, mouseY, button) || dragging;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        dragging = false;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (dragging) {
            turned = true;
            turn -= (float) dragX * DEGREES_PER_PIXEL;
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    /** Over a list that is too long it moves it, or else it turns the pages. */
    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int by = -(int) Math.signum(scrollY);
        Subject shown = shown();
        if (shown != null && notes) {
            if (!fieldNotes.scrolled(shown, mouseX >= left + BestiaryArt.BOOK_WIDTH / 2.0, by)) {
                show(page() + by);
            }
            return true;
        }
        int more = shown == null ? 0 : shown.rows.size() - ROWS;
        if (more > 0 && inside((int) mouseX, (int) mouseY, left + RIGHT_PAGE, top + PARTS_TOP, PAGE, FOOT - PARTS_TOP)) {
            scroll = Mth.clamp(scroll + by, 0, more);
        } else {
            show(page() + by);
        }
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_RIGHT) {
            show(page() + (key == GLFW.GLFW_KEY_LEFT ? -1 : 1));
            return true;
        }
        if (minecraft.options.keyInventory.matches(key, scan)) {
            onClose();
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
