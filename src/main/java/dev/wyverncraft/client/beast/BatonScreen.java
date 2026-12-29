package dev.wyverncraft.client.beast;

import dev.wyverncraft.beast.BeastCondition;
import dev.wyverncraft.beast.BeastPart;
import dev.wyverncraft.beast.GreatBeast;
import dev.wyverncraft.beast.baton.BatonChange;
import dev.wyverncraft.beast.baton.BatonOpened;
import dev.wyverncraft.beast.baton.BatonOrder;
import dev.wyverncraft.beast.baton.Watched;
import dev.wyverncraft.beast.rules.BeastAction;
import dev.wyverncraft.client.Panel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;

/**
 * On the left all the moves of one beast: a click makes it do one. On the right its parts, to break or to wound, its states, and what to see of all the beasts. The game goes
 * on between them, and the menu stays to try the next one.
 */
public final class BatonScreen extends Screen {
    private static final int LEFT = 4, BORDER = 6, COLUMN = 104, GAP = 2, ROW = 15, HEADER = 32, SWITCH = 15, TITLE = 14;
    private static final int SIDE = 2 * BORDER + 128;
    private static final int WIDTH = 2 * BORDER + 2 * COLUMN + GAP;
    private static final int LIT = 0xFFE0B040, DARK = 0xFF1C1710, PALE = 0x30FFFFFF;

    private final GreatBeast<?, ?> beast;
    private boolean held, repeats;
    /** On the right, whether a click on a part wounds it, or else breaks it. */
    private boolean wounding;
    private Watched watched;
    /** Rows of moves that are shown, and those above them. */
    private int rows, scroll;
    private int top, tall, sideTop, sideTall;
    /** The titles of the panel on the right, and where they are. */
    private final Map<Component, Integer> titles = new LinkedHashMap<>();

    private BatonScreen(GreatBeast<?, ?> beast, BatonOpened state) {
        super(beast.getDisplayName());
        this.beast = beast;
        held = state.held();
        repeats = state.repeats();
        watched = state.watched();
    }

    public static void open(BatonOpened message) {
        var mc = Minecraft.getInstance();
        if (mc.level != null && mc.level.getEntity(message.beast()) instanceof GreatBeast<?, ?> beast) {
            mc.setScreen(new BatonScreen(beast, message));
        }
    }

    private List<? extends BeastAction> moves() {
        return beast.species().moves();
    }

    private int allRows() {
        return Mth.positiveCeilDiv(moves().size(), 2);
    }

    @Override
    protected void init() {
        rows = Mth.clamp((height - HEADER - 2 * SWITCH - 2 * BORDER) / ROW, 1, allRows());
        scroll = Mth.clamp(scroll, 0, allRows() - rows);
        tall = HEADER + rows * ROW + 2 * SWITCH + BORDER + 4;
        top = Math.max(0, (height - tall) / 2);
        for (int i = 2 * scroll; i < Math.min(moves().size(), 2 * (scroll + rows)); i++) {
            int move = i;
            addRenderableWidget(new Choice(LEFT + BORDER + i % 2 * (COLUMN + GAP), top + HEADER + (i / 2 - scroll) * ROW, COLUMN, beast.name(moves().get(i)),
                    moves().get(i).move().damage() > 0, () -> beast.move() == moves().get(move), () -> send(move)));
        }
        int y = top + HEADER + rows * ROW + 4;
        addRenderableWidget(new Choice(LEFT + BORDER, y, WIDTH - 2 * BORDER, Component.translatable("baton.wyverncraft.held"), true, () -> held, () -> {
            held = !held;
            send(BatonOrder.NONE);
        }));
        addRenderableWidget(new Choice(LEFT + BORDER, y + SWITCH, WIDTH - 2 * BORDER, Component.translatable("baton.wyverncraft.repeats"), true, () -> repeats, () -> {
            repeats = !repeats;
            send(BatonOrder.NONE);
        }));
        side();
    }

    private void side() {
        // Every part can have a wound, but not every part breaks.
        List<BeastPart> parts = beast.species().parts().stream().filter(part -> wounding || part.canBreak()).toList();
        List<BeastCondition> conditions = beast.conditions();
        titles.clear();
        sideTall = 2 * TITLE + (parts.size() + conditions.size() + 3) * ROW + 2 * BORDER;
        sideTop = Math.max(0, (height - sideTall) / 2);
        int y = sideTop + BORDER, half = (SIDE - 2 * BORDER - GAP) / 2;
        addRenderableWidget(new Choice(sideLeft() + BORDER, y, half, Component.translatable("baton.wyverncraft.breaks"), true, () -> !wounding, () -> turnTo(false)));
        addRenderableWidget(new Choice(sideLeft() + BORDER + half + GAP, y, half, Component.translatable("baton.wyverncraft.wounds"), true, () -> wounding, () -> turnTo(true)));
        y += ROW;
        for (BeastPart part : parts) {
            y = choice(y, beast.title(part), () -> wounding ? beast.isWounded(part) : beast.isBroken(part),
                    () -> change(wounding ? BatonChange.Kind.WOUND : BatonChange.Kind.BREAK, beast.species().parts().indexOf(part)));
        }
        y = title("puts", y);
        for (int i = 0; i < conditions.size(); i++) {
            int chosen = i;
            y = choice(y, beast.title(conditions.get(i).name()), conditions.get(i).now(), () -> change(BatonChange.Kind.CONDITION, chosen));
        }
        y = title("shows", y);
        y = choice(y, Component.translatable("baton.wyverncraft.reports"), () -> watched.reports(), () -> watch(new Watched(!watched.reports(), watched.blows())));
        choice(y, Component.translatable("baton.wyverncraft.blows"), () -> watched.blows(), () -> watch(new Watched(watched.reports(), !watched.blows())));
    }

    /** @return where the next one goes */
    private int title(String name, int y) {
        titles.put(Component.translatable("baton.wyverncraft." + name), y + 3);
        return y + TITLE;
    }

    private int choice(int y, Component name, BooleanSupplier on, Runnable chosen) {
        addRenderableWidget(new Choice(sideLeft() + BORDER, y, SIDE - 2 * BORDER, name, true, on, chosen));
        return y + ROW;
    }

    private int sideLeft() {
        return width - LEFT - SIDE;
    }

    private void turnTo(boolean wounding) {
        this.wounding = wounding;
        rebuildWidgets();
    }

    private void change(BatonChange.Kind kind, int chosen) {
        PacketDistributor.sendToServer(new BatonChange(beast.getId(), kind, chosen));
    }

    private void watch(Watched what) {
        watched = what;
        PacketDistributor.sendToServer(what);
    }

    private void send(int move) {
        PacketDistributor.sendToServer(new BatonOrder(beast.getId(), move, held, repeats));
    }

    private final class Choice extends AbstractButton {
        private final boolean strong;
        private final BooleanSupplier on;
        private final Runnable chosen;

        /** @param strong written in the ordinary colour: what hurts nobody is paler */
        private Choice(int x, int y, int width, Component name, boolean strong, BooleanSupplier on, Runnable chosen) {
            super(x, y, width, ROW - 2, name);
            this.strong = strong;
            this.on = on;
            this.chosen = chosen;
        }

        @Override
        public void onPress() {
            chosen.run();
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            boolean lit = on.getAsBoolean();
            graphics.fill(getX(), getY(), getX() + width, getY() + height, lit ? LIT : PALE);
            if (isHoveredOrFocused()) {
                graphics.renderOutline(getX(), getY(), width, height, 0xFFFFFFFF);
            }
            graphics.drawString(font, font.plainSubstrByWidth(getMessage().getString(), width - 6), getX() + 4, getY() + 3,
                    lit ? DARK : strong ? Panel.TEXT : Panel.FAINT, !lit);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }
    }

    /** No blur over the world: the beast is what matters. */
    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        Panel.light(graphics, LEFT, top, WIDTH, tall);
        graphics.drawString(font, title, LEFT + BORDER, top + 6, Panel.HEADING);
        BeastAction move = beast.move();
        Component now = move == null ? Component.translatable("baton.wyverncraft.nothing")
                : Component.translatable("baton.wyverncraft.now", beast.name(move), (int) beast.moveTicks(0), move.move().ticks());
        graphics.drawString(font, now, LEFT + BORDER, top + 18, Panel.TEXT);
        Panel.bar(graphics, LEFT + WIDTH - 1, top + HEADER, top + HEADER + rows * ROW, scroll * ROW, allRows() * ROW);
        Panel.light(graphics, sideLeft(), sideTop, SIDE, sideTall);
        titles.forEach((title, y) -> graphics.drawString(font, title, sideLeft() + BORDER, y, Panel.HEADING));
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int to = Mth.clamp(scroll - (int) Math.signum(scrollY), 0, allRows() - rows);
        if (to != scroll) {
            scroll = to;
            rebuildWidgets();
        }
        return true;
    }

    @Override
    public void tick() {
        if (!beast.isAlive() || beast.isRemoved()) {
            onClose();
        }
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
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
