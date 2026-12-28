package dev.wyverncraft.client.hunt;

import com.mojang.blaze3d.platform.InputConstants;
import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.beast.BeastSpawning;
import dev.wyverncraft.client.Panel;
import dev.wyverncraft.damage.Names;
import dev.wyverncraft.hunt.Contract;
import dev.wyverncraft.hunt.HunterPoints;
import dev.wyverncraft.hunt.rules.Party;
import dev.wyverncraft.net.HuntBookChanged;
import net.minecraft.Util;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.level.biome.Biome;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.Tags;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;

/** The hunting book, open at its contracts or at the party, with the hunt of the moment below. Its buttons send the commands of {@code /hunt}. */
@EventBusSubscriber(modid = Wyverncraft.ID, value = Dist.CLIENT)
public final class HuntScreen extends Screen {
    public static final KeyMapping KEY = new KeyMapping("key.wyverncraft.hunts", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_H, "key.categories.wyverncraft");

    private static final int WIDTH = 300, HEIGHT = 210, BORDER = 8, COLUMN = (WIDTH - 3 * BORDER) / 2;
    private static final int LISTS_TOP = 28, ROW = 13, HUNT_TOP = 162;
    /** On the page of the contracts: their list, and the sheet of one. */
    private static final int LIST = 130, SHEET = WIDTH - 3 * BORDER - LIST;
    private static final int LINES_TOP = LISTS_TOP + 13, LINE = 17, LINES = (HUNT_TOP - 6 - LINES_TOP) / LINE;
    private static final int GOLD = 0xFFE0B040, DARK = 0xFF1C1710;

    /** The levels of difficulty that are unfolded, in stars. Kept until the game stops. */
    private static final Set<Integer> UNFOLDED = new HashSet<>();

    /** Null when it was opened from the game itself. */
    @Nullable
    private final Screen parent;
    private int left, top, page, scroll;
    private List<PlayerInfo> others = List.of();
    private final boolean showsContracts;
    /** What the list of the contracts holds now: the levels, and the contracts of those that are unfolded. */
    private List<Line> lines = List.of();
    /** The contract whose sheet is open. */
    @Nullable
    private ResourceLocation chosen;

    private HuntScreen(@Nullable Screen parent, boolean showsContracts) {
        super(Component.translatable(showsContracts ? "hunts.wyverncraft.contracts" : "hunts.wyverncraft.tab_party"));
        this.parent = parent;
        this.showsContracts = showsContracts;
    }

    /** What the board does. */
    public static void openContracts() {
        open(null, true);
    }

    /** @param parent where it goes back to */
    public static void open(@Nullable Screen parent, boolean showsContracts) {
        Minecraft.getInstance().setScreen(new HuntScreen(parent, showsContracts));
    }

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        while (KEY.consumeClick()) {
            if (mc.player != null && mc.screen == null) {
                open(null, true);
            }
        }
    }

    /** Something changed on the server. */
    void refresh() {
        rebuildWidgets();
    }

    /** Who can be invited changes when somebody comes or goes. */
    @Override
    public void tick() {
        if (!invitable().equals(others)) {
            refresh();
        }
    }

    private List<PlayerInfo> invitable() {
        List<UUID> party = ClientHunts.book().party().stream().map(HuntBookChanged.Member::id).toList();
        UUID self = minecraft.player.getUUID();
        return minecraft.player.connection.getOnlinePlayers().stream()
                .filter(player -> !player.getProfile().getId().equals(self) && !party.contains(player.getProfile().getId()))
                .sorted((a, b) -> a.getProfile().getName().compareToIgnoreCase(b.getProfile().getName())).toList();
    }

    private boolean leads() {
        List<HuntBookChanged.Member> party = ClientHunts.book().party();
        return party.isEmpty() || party.getFirst().id().equals(minecraft.player.getUUID());
    }

    @Override
    protected void init() {
        left = (width - WIDTH) / 2;
        top = (height - HEIGHT) / 2;
        others = invitable();
        HuntBookChanged book = ClientHunts.book();
        if (book.hunt().isPresent()) {
            wide(left + WIDTH - BORDER - 92, top + HUNT_TOP + 14, 92, "hunts.wyverncraft.abandon", "abandon");
        } else if (book.rewards() > 0) {
            wide(left + WIDTH - BORDER - 92, top + HUNT_TOP + 24, 92, "hunts.wyverncraft.claim", "claim");
        }
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> onClose()).bounds(left + WIDTH - BORDER - 60, top + 4, 60, 16).build());
        if (showsContracts) {
            initContracts(book);
        } else {
            initParty(book);
        }
    }

    private void initContracts(HuntBookChanged book) {
        var all = Contract.all(minecraft.player.registryAccess());
        Map<Integer, List<ResourceLocation>> levels = new TreeMap<>();
        all.keySet().stream().sorted(Comparator.comparing(id -> Contract.name(id).getString()))
                .forEach(id -> levels.computeIfAbsent(all.get(id).stars(), stars -> new ArrayList<>()).add(id));
        if ((chosen == null || !all.containsKey(chosen)) && !levels.isEmpty()) {
            var easiest = levels.entrySet().iterator().next();
            chosen = easiest.getValue().getFirst();
            if (UNFOLDED.isEmpty()) {
                UNFOLDED.add(easiest.getKey());
            }
        }
        List<Line> now = new ArrayList<>();
        levels.forEach((stars, ids) -> {
            now.add(new Line(stars, ids.size(), null));
            if (UNFOLDED.contains(stars)) {
                ids.forEach(id -> now.add(new Line(stars, 0, id)));
            }
        });
        lines = now;
        scroll = Mth.clamp(scroll, 0, Math.max(0, lines.size() - LINES));
        for (int i = 0; i < Math.min(LINES, lines.size()); i++) {
            addRenderableWidget(new LineButton(lines.get(scroll + i), left + BORDER, top + LINES_TOP + i * LINE));
        }
        if (chosen != null) {
            var take = Button.builder(Component.translatable("hunts.wyverncraft.take"), pressed -> send("contract " + chosen))
                    .bounds(left + 2 * BORDER + LIST, top + HUNT_TOP - 20, SHEET, 16).build();
            take.active = leads() && book.hunt().isEmpty();
            addRenderableWidget(take);
        }
    }

    /**
     * @param contracts how many this level has
     * @param contract  null for the level itself
     */
    private record Line(int stars, int contracts, @Nullable ResourceLocation contract) {}

    private final class LineButton extends AbstractButton {
        private final Line line;

        private LineButton(Line line, int x, int y) {
            super(line.contract() == null ? x : x + 6, y, line.contract() == null ? LIST - 4 : LIST - 10, LINE - 1, line.contract() == null
                    ? Component.translatable("hunts.wyverncraft.level", line.stars()) : Contract.name(line.contract()));
            this.line = line;
            if (font.width(getMessage()) > width - 8 && line.contract() != null) {
                setTooltip(Tooltip.create(getMessage()));
            }
        }

        @Override
        public void onPress() {
            if (line.contract() != null) {
                chosen = line.contract();
            } else if (!UNFOLDED.remove(line.stars())) {
                UNFOLDED.add(line.stars());
            }
            refresh();
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            int x = getX(), y = getY();
            boolean open = line.contract() != null && line.contract().equals(chosen);
            graphics.fill(x, y, x + width, y + height, open ? GOLD : line.contract() == null ? Panel.WELL : 0x30FFFFFF);
            graphics.renderOutline(x, y, width, height, isHoveredOrFocused() ? 0xFFFFFFFF : line.contract() == null ? Panel.EDGE : 0);
            if (line.contract() != null) {
                graphics.drawString(font, font.plainSubstrByWidth(getMessage().getString(), width - 8), x + 4, y + 4, open ? DARK : 0xFF000000 | Panel.TEXT, !open);
                return;
            }
            // A triangle: down when it is unfolded, or else to the right.
            boolean unfolded = UNFOLDED.contains(line.stars());
            for (int i = 0; i < 4; i++) {
                if (unfolded) {
                    graphics.fill(x + 5 + i, y + 6 + i, x + 12 - i, y + 7 + i, GOLD);
                } else {
                    graphics.fill(x + 6 + i, y + 4 + i, x + 7 + i, y + 11 - i, GOLD);
                }
            }
            graphics.drawString(font, "★".repeat(line.stars()), x + 16, y + 4, GOLD);
            String count = String.valueOf(line.contracts());
            graphics.drawString(font, count, x + width - 5 - font.width(count), y + 4, Panel.FAINT);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int to = Mth.clamp(scroll - (int) Math.signum(scrollY), 0, Math.max(0, lines.size() - LINES));
        if (to != scroll) {
            scroll = to;
            refresh();
        }
        return true;
    }

    private void initParty(HuntBookChanged book) {
        UUID self = minecraft.player.getUUID();
        int y = top + LISTS_TOP + 14;
        for (HuntBookChanged.Member member : book.party()) {
            if (leads() && !member.id().equals(self)) {
                int right = left + BORDER + COLUMN;
                small(right - 12, y, "✕", "hunts.wyverncraft.dismiss", "dismiss " + member.name());
                small(right - 25, y, "★", "hunts.wyverncraft.promote", "promote " + member.name());
            }
            y += ROW;
        }
        if (!book.party().isEmpty()) {
            wide(left + 2 * BORDER + COLUMN, top + HUNT_TOP - 20, COLUMN, "hunts.wyverncraft.leave", "leave");
        }
        int x = left + 2 * BORDER + COLUMN;
        if (!book.invitedBy().isEmpty()) {
            wide(x, top + LISTS_TOP + 40, COLUMN, "hunts.wyverncraft.accept", "accept");
            wide(x, top + LISTS_TOP + 60, COLUMN, "hunts.wyverncraft.decline", "decline");
        } else if (leads() && book.party().size() < Party.MOST) {
            page = Math.min(page, Math.max(0, (others.size() - 1) / rows()));
            y = top + LISTS_TOP + 14;
            for (PlayerInfo other : shown()) {
                small(x + COLUMN - 12, y, "+", "hunts.wyverncraft.invite", "invite " + other.getProfile().getName());
                y += ROW;
            }
            if (others.size() > rows()) {
                addRenderableWidget(Button.builder(Component.translatable("hunts.wyverncraft.more"), button -> {
                    page = (page + 1) * rows() < others.size() ? page + 1 : 0;
                    refresh();
                }).bounds(x, top + HUNT_TOP - 38, COLUMN, 16).build());
            }
        }
    }

    private static int rows() {
        return (HUNT_TOP - 38 - LISTS_TOP - 14) / ROW;
    }

    private List<PlayerInfo> shown() {
        return others.stream().skip((long) page * rows()).limit(rows()).toList();
    }

    private void small(int x, int y, String sign, String name, String command) {
        addRenderableWidget(Button.builder(Component.literal(sign), button -> send(command)).bounds(x, y, 12, 12)
                .tooltip(Tooltip.create(Component.translatable(name))).build());
    }

    private void wide(int x, int y, int width, String name, String command) {
        addRenderableWidget(Button.builder(Component.translatable(name), button -> send(command)).bounds(x, y, width, 16).build());
    }

    private void send(String command) {
        minecraft.player.connection.sendCommand("hunt " + command);
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(graphics, mouseX, mouseY, partialTick);
        HuntBookChanged book = ClientHunts.book();
        Panel.frame(graphics, left, top, WIDTH, HEIGHT);
        graphics.drawString(font, title, left + BORDER, top + 8, Panel.HEADING);
        hunt(graphics, book);
        if (showsContracts) {
            contracts(graphics);
        } else {
            party(graphics, book);
        }
    }

    /** The sheet of the chosen contract. */
    private void contracts(GuiGraphics graphics) {
        int x = left + BORDER, y = top + LISTS_TOP;
        graphics.drawString(font, Component.translatable("hunts.wyverncraft.difficulty"), x, y, Panel.HEADING);
        Panel.bar(graphics, x + LIST, top + LINES_TOP, top + LINES_TOP + LINES * LINE, scroll * LINE, lines.size() * LINE);
        Contract contract = chosen == null ? null : Contract.all(minecraft.player.registryAccess()).get(chosen);
        if (contract == null) {
            graphics.drawWordWrap(font, Component.translatable("hunts.wyverncraft.no_contract"), x, y + 16, LIST, Panel.FAINT);
            return;
        }
        x += LIST + BORDER;
        graphics.drawString(font, contract.species().getDescription(), x, y, Panel.HEADING);
        String stars = "★".repeat(contract.stars());
        graphics.drawString(font, stars, x + SHEET - font.width(stars), y, GOLD);
        HunterPoints points = HunterPoints.of(contract.species());
        List<Component> lines = new ArrayList<>();
        BeastSpawning.Habitat habitat = BeastSpawning.habitat(contract.species());
        if (habitat != null) {
            lines.add(biomes(habitat.biomes()));
            lines.add(Component.translatable("hunts.wyverncraft.best", Component.translatable("moment.wyverncraft." + Names.of(habitat.best()))));
        }
        lines.add(Component.translatable("hunts.wyverncraft.terms", contract.ticks() / 1200, contract.faints()));
        lines.add(Component.translatable("hunts.wyverncraft.gives", points.first(), points.again()));
        String reward = Util.makeDescriptionId("contract", chosen) + ".reward";
        if (I18n.exists(reward)) {
            lines.add(Component.translatable(reward));
        }
        y += 13;
        for (Component line : lines) {
            for (var part : font.split(line, SHEET)) {
                graphics.drawString(font, part, x, y, Panel.TEXT);
                y += 9;
            }
            y += 2;
        }
    }

    /** Our own words, or those that the tags of the game and of NeoForge have, or else the tag itself. */
    private static Component biomes(TagKey<Biome> tag) {
        String ours = "biome_tag." + tag.location().toLanguageKey();
        return I18n.exists(ours) ? Component.translatable(ours) : Component.translatableWithFallback(Tags.getTagTranslationKey(tag), "#" + tag.location());
    }

    private void party(GuiGraphics graphics, HuntBookChanged book) {
        int x = left + BORDER, y = top + LISTS_TOP;
        graphics.drawString(font, Component.translatable("hunts.wyverncraft.party", Math.max(1, book.party().size()), Party.MOST), x, y, Panel.HEADING);
        if (book.party().isEmpty()) {
            graphics.drawWordWrap(font, Component.translatable("hunts.wyverncraft.alone"), x, y + 16, COLUMN - 4, Panel.FAINT);
        }
        y += 14;
        for (int i = 0; i < book.party().size(); i++) {
            HuntBookChanged.Member member = book.party().get(i);
            Component of = Component.translatable("hunts.wyverncraft.member_rank", member.rank());
            // The buttons of the leader come after it.
            int right = x + COLUMN - 28 - font.width(of);
            graphics.drawString(font, font.plainSubstrByWidth((i == 0 ? "★ " : "") + member.name(), right - x - 3), x, y + 2,
                    member.online() ? Panel.TEXT : Panel.FAINT);
            graphics.drawString(font, of, right, y + 2, Panel.FAINT);
            y += ROW;
        }

        x += COLUMN + BORDER;
        y = top + LISTS_TOP;
        if (!book.invitedBy().isEmpty()) {
            graphics.drawString(font, Component.translatable("hunts.wyverncraft.invitation"), x, y, Panel.HEADING);
            graphics.drawWordWrap(font, Component.translatable("party.wyverncraft.invited", book.invitedBy()), x, y + 14, COLUMN, Panel.TEXT);
        } else if (leads() && book.party().size() < Party.MOST) {
            graphics.drawString(font, Component.translatable("hunts.wyverncraft.others"), x, y, Panel.HEADING);
            if (others.isEmpty()) {
                graphics.drawWordWrap(font, Component.translatable("hunts.wyverncraft.nobody"), x, y + 16, COLUMN, Panel.FAINT);
            }
            y += 14;
            for (PlayerInfo other : shown()) {
                graphics.drawString(font, font.plainSubstrByWidth(other.getProfile().getName(), COLUMN - 16), x, y + 2, Panel.TEXT);
                y += ROW;
            }
        }
    }

    private void hunt(GuiGraphics graphics, HuntBookChanged book) {
        int x = left + BORDER, y = top + HUNT_TOP;
        graphics.fill(x, y - 2, left + WIDTH - BORDER, y - 1, Panel.EDGE);
        graphics.drawString(font, Component.translatable("hunts.wyverncraft.hunt"), x, y + 3, Panel.HEADING);
        if (book.hunt().isPresent()) {
            HuntBookChanged.Current hunt = book.hunt().get();
            graphics.drawString(font, hunt.species().getDescription(), x, y + 16, Panel.TEXT);
            graphics.drawString(font, hunt.open() ? Component.translatable("hunts.wyverncraft.time", ClientHunts.timeLeft())
                    : Component.translatable("hunts.wyverncraft.go", ClientHunts.way(hunt.site().orElseThrow())), x, y + 28, hunt.open() ? ClientHunts.timeColor() : Panel.TEXT);
        } else if (book.rewards() > 0) {
            graphics.drawString(font, Component.translatable("hunts.wyverncraft.owed", book.rewards()), x, y + 16, Panel.GOOD);
        } else {
            graphics.drawWordWrap(font, Component.translatable("hunts.wyverncraft.no_hunt"), x, y + 16, WIDTH - 2 * BORDER, Panel.FAINT);
        }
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
