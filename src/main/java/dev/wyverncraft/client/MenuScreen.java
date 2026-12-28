package dev.wyverncraft.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.api.client.HunterMenuEvent;
import dev.wyverncraft.api.client.HunterMenuEvent.Category;
import dev.wyverncraft.armour.Armour;
import dev.wyverncraft.armour.Skills;
import dev.wyverncraft.client.camera.CameraScreen;
import dev.wyverncraft.client.forge.WishlistScreen;
import dev.wyverncraft.client.hunt.ClientHunts;
import dev.wyverncraft.client.hunt.HuntScreen;
import dev.wyverncraft.combat.Combat;
import dev.wyverncraft.combat.rules.Stance;
import dev.wyverncraft.content.Greatswords;
import dev.wyverncraft.damage.Names;
import dev.wyverncraft.hunt.Board;
import dev.wyverncraft.hunt.rules.HunterRank;
import dev.wyverncraft.hunt.rules.Party;
import dev.wyverncraft.net.HuntBookChanged;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModLoader;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.stream.IntStream;

/**
 * Everything of the mod in one place: a few categories, their entries, and the card of the hunter. What an entry opens comes back here when it
 * closes. The game goes on, and stays in sight behind. It fits in the smallest window of the game, 320 by 240.
 */
@EventBusSubscriber(modid = Wyverncraft.ID, value = Dist.CLIENT)
public final class MenuScreen extends Screen {
    static final KeyMapping KEY = new KeyMapping("key.wyverncraft.menu", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_G, "key.categories.wyverncraft");

    private static final int LIST = 168, CARD = 126, GAP = 4, HEIGHT = 200, BORDER = 8;
    private static final int TAB = 26, ROWS_TOP = 58, ROW = 24, HELP = 34;
    private static final int TEXT = 0xFF000000 | Panel.TEXT, LIT = 0x30FFFFFF, DARK = 0xFF1C1710, GOLD = 0xFFE0B040;
    /** Lines on one page. */
    private static final int ROWS = (HEIGHT - HELP - ROWS_TOP) / ROW;

    private static final Map<Category, Supplier<? extends ItemLike>> ICONS = Map.of(Category.HUNT, Board.ITEM,
            Category.EQUIPMENT, Greatswords.HUNTERS_GREATSWORD, Category.SETTINGS, () -> Items.COMPARATOR);

    /**
     * A category with more lines than there is room for goes on with the next page.
     *
     * @param number "2/2", empty for a category that fits on one
     */
    private record Page(Category category, String number, List<HunterMenuEvent.Entry> entries) {}

    private static List<Page> pages = List.of();
    /** Kept until the game stops: the menu opens where it was left. */
    private static int page;
    private int left, top;
    /** The one under the mouse, or else the one that the keys reached. */
    @Nullable
    private Line chosen;

    private MenuScreen() {
        super(Component.translatable("menu.wyverncraft.title"));
    }

    @SubscribeEvent
    static void onSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            var filled = ModLoader.postEventWithReturn(new HunterMenuEvent());
            List<Page> all = new ArrayList<>();
            for (Category category : Category.values()) {
                var entries = filled.entries().stream().filter(entry -> entry.category() == category).toList();
                for (int from = 0; from < entries.size(); from += ROWS) {
                    String number = entries.size() <= ROWS ? "" : " " + (from / ROWS + 1) + "/" + Mth.positiveCeilDiv(entries.size(), ROWS);
                    all.add(new Page(category, number, entries.subList(from, Math.min(from + ROWS, entries.size()))));
                }
            }
            pages = List.copyOf(all);
        });
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void addOurs(HunterMenuEvent event) {
        ours(event, Category.HUNT, "contracts", Board.ITEM, HuntScreen.KEY, () -> true, menu -> HuntScreen.open(menu, true));
        ours(event, Category.HUNT, "party", () -> Items.WRITABLE_BOOK, null, () -> true, menu -> HuntScreen.open(menu, false));
        ours(event, Category.HUNT, "rewards", () -> Items.CHEST, null, () -> ClientHunts.book().rewards() > 0,
                menu -> menu.getMinecraft().player.connection.sendCommand("hunt claim"));
        // The same key puts the weapon away while it is out.
        ours(event, Category.EQUIPMENT, "inventory", Greatswords.HUNTERS_GREATSWORD, Minecraft.getInstance().options.keyInventory,
                () -> Combat.get(Minecraft.getInstance().player).stance() == Stance.SHEATHED,
                menu -> menu.getMinecraft().setScreen(new InventoryScreen(menu.getMinecraft().player)));
        ours(event, Category.EQUIPMENT, "wishlist", () -> Items.NAME_TAG, null, () -> true,
                menu -> menu.getMinecraft().setScreen(new WishlistScreen(menu)));
        ours(event, Category.EQUIPMENT, "skills", () -> Items.NETHER_STAR, SkillsScreen.KEY, () -> true,
                menu -> menu.getMinecraft().setScreen(new SkillsScreen(menu)));
        ours(event, Category.SETTINGS, "camera", () -> Items.SPYGLASS, CameraScreen.KEY, () -> true,
                menu -> menu.getMinecraft().setScreen(new CameraScreen(menu)));
        ours(event, Category.SETTINGS, "keys", () -> Items.LEVER, null, () -> true,
                menu -> menu.getMinecraft().setScreen(new KeyBindsScreen(menu, menu.getMinecraft().options)));
        ours(event, Category.SETTINGS, "options", () -> Items.COMPARATOR, null, () -> true,
                menu -> menu.getMinecraft().setScreen(new OptionsScreen(menu, menu.getMinecraft().options)));
    }

    private static void ours(HunterMenuEvent event, Category category, String name, Supplier<? extends ItemLike> icon, @Nullable KeyMapping key,
                             BooleanSupplier allowed, Consumer<Screen> opens) {
        event.add(new HunterMenuEvent.Entry(category, Wyverncraft.id(name), icon, key, allowed, opens));
    }

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        while (KEY.consumeClick()) {
            if (mc.player != null && mc.screen == null) {
                mc.setScreen(new MenuScreen());
            }
        }
    }

    @Override
    protected void init() {
        left = (width - LIST - GAP - CARD) / 2;
        top = (height - HEIGHT) / 2;
        for (Category one : Category.values()) {
            addRenderableWidget(new Tab(one, left + BORDER + one.ordinal() * (TAB + 4), top + 22));
        }
        int y = top + ROWS_TOP;
        for (var entry : page().entries()) {
            addRenderableWidget(new Line(entry, left + BORDER, y));
            y += ROW;
        }
    }

    private static Page page() {
        return pages.get(page);
    }

    private static Component title(Category category) {
        return Component.translatable("menu.wyverncraft." + Names.of(category));
    }

    private void show(int other) {
        page = other;
        rebuildWidgets();
    }

    // Its parts

    private final class Tab extends AbstractButton {
        private final Category of;

        private Tab(Category of, int x, int y) {
            super(x, y, TAB, TAB, title(of));
            this.of = of;
        }

        @Override
        public void onPress() {
            show(IntStream.range(0, pages.size()).filter(i -> pages.get(i).category() == of).findFirst().orElse(page));
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            graphics.fill(getX(), getY(), getX() + width, getY() + height, of == page().category() ? GOLD : Panel.WELL);
            graphics.renderOutline(getX(), getY(), width, height, isHoveredOrFocused() ? 0xFFFFFFFF : Panel.EDGE);
            graphics.renderItem(new ItemStack(ICONS.get(of).get()), getX() + 5, getY() + 5);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }
    }

    private final class Line extends AbstractButton {
        private final HunterMenuEvent.Entry entry;
        private final ItemStack icon;

        private Line(HunterMenuEvent.Entry entry, int x, int y) {
            super(x, y, LIST - 2 * BORDER, ROW - 2, Component.translatable(entry.id().toLanguageKey("menu")));
            this.entry = entry;
            icon = new ItemStack(entry.icon().get());
            active = entry.allowed().getAsBoolean();
        }

        /** What it is for, or why it cannot be used now. */
        private Component help() {
            return Component.translatable(entry.id().toLanguageKey("menu", active ? "help" : "not_now"));
        }

        @Override
        public void onPress() {
            entry.opens().accept(MenuScreen.this);
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            boolean lit = this == chosen && active;
            graphics.fill(getX(), getY(), getX() + width, getY() + height, lit ? GOLD : LIT);
            graphics.renderItem(icon, getX() + 4, getY() + 3);
            graphics.drawString(font, getMessage(), getX() + 26, getY() + 7, lit ? DARK : active ? TEXT : Panel.FAINT, !lit);
            KeyMapping key = entry.key();
            if (key != null && !key.isUnbound()) {
                Component press = key.getTranslatedKeyMessage();
                graphics.drawString(font, press, getX() + width - 5 - font.width(press), getY() + 7, lit ? DARK : Panel.FAINT, !lit);
            }
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }
    }

    /** With the keys, the first entry is ready. */
    @Override
    protected void setInitialFocus() {
        if (minecraft.getLastInputType().isKeyboard()) {
            children().stream().filter(child -> child instanceof Line line && line.active).findFirst().ifPresent(this::setInitialFocus);
        }
    }

    /** A hunt goes on behind this. */
    @Override
    public void tick() {
        for (GuiEventListener child : children()) {
            if (child instanceof Line line) {
                line.active = line.entry.allowed().getAsBoolean();
            }
        }
    }

    // How it looks

    /** No blur over the world. */
    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        Panel.light(graphics, left, top, LIST, HEIGHT);
        graphics.drawString(font, title, left + BORDER, top + 8, Panel.HEADING);
        graphics.drawString(font, title(page().category()).copy().append(page().number()), left + BORDER + 3 * (TAB + 4) + 2, top + 31, Panel.TEXT);
        chosen = getFocused() instanceof Line line ? line : null;
        for (GuiEventListener child : children()) {
            // Also one that is greyed: that is when a reason is wanted.
            if (child instanceof Line line && inside(line, mouseX, mouseY)) {
                chosen = line;
            }
        }
        Component help = chosen == null ? Component.translatable("menu.wyverncraft.help") : chosen.help();
        int bottom = top + HEIGHT - HELP;
        graphics.fill(left + BORDER, bottom, left + LIST - BORDER, bottom + 1, Panel.EDGE);
        graphics.drawWordWrap(font, help, left + BORDER, bottom + 6, LIST - 2 * BORDER, Panel.FAINT);
        card(graphics, left + LIST + GAP, mouseX, mouseY);
    }

    private static boolean inside(Line line, int mouseX, int mouseY) {
        return mouseX >= line.getX() && mouseX < line.getRight() && mouseY >= line.getY() && mouseY < line.getBottom();
    }

    /** The hunter as they are now. */
    private void card(GuiGraphics graphics, int x, int mouseX, int mouseY) {
        var player = minecraft.player;
        HuntBookChanged book = ClientHunts.book();
        Panel.light(graphics, x, top, CARD, HEIGHT);
        int from = x + BORDER, to = x + CARD - BORDER;
        String name = font.plainSubstrByWidth(player.getGameProfile().getName(), to - from);
        graphics.drawString(font, name, from, top + 8, Panel.HEADING);
        graphics.fill(from, top + 20, to, top + 110, 0x60000000);
        InventoryScreen.renderEntityInInventoryFollowsMouse(graphics, from, top + 20, to, top + 110, 38, 0.0625f, mouseX, mouseY, player);

        int line = top + 116, rank = HunterRank.of(book.points());
        graphics.drawString(font, Component.translatable("hunts.wyverncraft.rank", rank), from, line, Panel.TEXT);
        graphics.fill(from, line + 11, to, line + 15, Panel.WELL);
        graphics.fill(from, line + 11, from + Math.round((to - from) * HunterRank.progress(book.points())), line + 15, GOLD);
        var worn = Armour.worn(player);
        line = pair(graphics, from, to, line + 20, "defence", Component.literal(String.valueOf(Math.round(worn.defence(Skills.now(player))))));
        line = pair(graphics, from, to, line, "skills", Component.literal(String.valueOf(worn.skills().size())));
        line = pair(graphics, from, to, line, "party", Component.literal(Math.max(1, book.party().size()) + "/" + Party.MOST));
        HuntBookChanged.Current hunt = book.hunt().orElse(null);
        graphics.drawString(font, hunt == null ? Component.translatable("menu.wyverncraft.no_hunt") : hunt.species().getDescription(), from, line + 4,
                hunt == null ? Panel.FAINT : Panel.HEADING);
        if (hunt != null) {
            Component state = hunt.open() ? Component.literal(ClientHunts.timeLeft()) : ClientHunts.way(hunt.site().orElseThrow());
            graphics.drawString(font, state, to - font.width(state), line + 4, Panel.TEXT);
        }
    }

    private int pair(GuiGraphics graphics, int from, int to, int y, String name, Component value) {
        graphics.drawString(font, Component.translatable("menu.wyverncraft.card." + name), from, y, Panel.FAINT);
        graphics.drawString(font, value, to - font.width(value), y, Panel.TEXT);
        return y + 11;
    }

    // What it answers to

    /** Left and right change the page, up and down the entry. The keys that open it close it too. */
    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_RIGHT) {
            turn(key == GLFW.GLFW_KEY_LEFT ? -1 : 1);
            return true;
        }
        if (KEY.matches(key, scan) || minecraft.options.keyInventory.matches(key, scan)) {
            onClose();
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        turn(scrollY > 0 ? -1 : 1);
        return true;
    }

    private void turn(int by) {
        show(Math.floorMod(page + by, pages.size()));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
