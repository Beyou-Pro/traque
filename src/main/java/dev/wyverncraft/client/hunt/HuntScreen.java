package dev.wyverncraft.client.hunt;

import com.mojang.blaze3d.platform.InputConstants;
import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.client.Panel;
import dev.wyverncraft.hunt.rules.HunterRank;
import dev.wyverncraft.hunt.rules.Party;
import dev.wyverncraft.net.HuntBookChanged;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.UUID;

/** The hunting book: the rank, the party and the hunt of the moment. Its buttons send the commands of {@code /hunt}. */
@EventBusSubscriber(modid = Wyverncraft.ID, value = Dist.CLIENT)
public final class HuntScreen extends Screen {
    public static final KeyMapping KEY = new KeyMapping("key.wyverncraft.hunts", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_H, "key.categories.wyverncraft");

    private static final int WIDTH = 300, HEIGHT = 226, BORDER = 8, COLUMN = (WIDTH - 3 * BORDER) / 2;
    private static final int RANK_TOP = 24, LISTS_TOP = 58, ROW = 13, HUNT_TOP = 178;
    private static final int BAR = 0xFFE0B040, BAR_LIGHT = 0xFFF3D27E;

    private int left, top, page;
    private List<PlayerInfo> others = List.of();

    private HuntScreen() {
        super(Component.translatable("hunts.wyverncraft.title"));
    }

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        while (KEY.consumeClick()) {
            if (mc.player != null && mc.screen == null) {
                mc.setScreen(new HuntScreen());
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
        if (book.hunt().isPresent()) {
            wide(left + WIDTH - BORDER - 92, top + HUNT_TOP + 14, 92, "hunts.wyverncraft.abandon", "abandon");
        }
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> onClose()).bounds(left + WIDTH - BORDER - 60, top + 4, 60, 16).build());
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
        rank(graphics, book.points());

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

        x = left + BORDER;
        y = top + HUNT_TOP;
        graphics.fill(x, y - 2, left + WIDTH - BORDER, y - 1, Panel.EDGE);
        graphics.drawString(font, Component.translatable("hunts.wyverncraft.hunt"), x, y + 3, Panel.HEADING);
        if (book.hunt().isPresent()) {
            HuntBookChanged.Current hunt = book.hunt().get();
            graphics.drawString(font, hunt.species().getDescription(), x, y + 16, Panel.TEXT);
            graphics.drawString(font, Component.translatable("hunts.wyverncraft.time", ClientHunts.timeLeft()), x, y + 28, ClientHunts.timeColor());
        } else {
            graphics.drawWordWrap(font, Component.translatable("hunts.wyverncraft.no_hunt"), x, y + 16, WIDTH - 2 * BORDER, Panel.FAINT);
        }
    }

    private void rank(GuiGraphics graphics, long points) {
        int rank = HunterRank.of(points), x = left + BORDER, y = top + RANK_TOP, right = left + WIDTH - BORDER;
        graphics.drawString(font, Component.translatable("hunts.wyverncraft.rank", rank), x, y, Panel.TEXT);
        Component next = Component.translatable("hunts.wyverncraft.points", points, HunterRank.threshold(rank + 1));
        graphics.drawString(font, next, right - font.width(next), y, Panel.FAINT);
        int filled = Math.round((right - x) * HunterRank.progress(points));
        graphics.fill(x, y + 12, right, y + 19, Panel.WELL);
        graphics.fill(x, y + 12, x + filled, y + 19, BAR);
        graphics.fill(x, y + 12, x + filled, y + 14, BAR_LIGHT);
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
    public boolean isPauseScreen() {
        return false;
    }
}
