package dev.wyverncraft.client.forge;

import dev.wyverncraft.armour.Armour;
import dev.wyverncraft.client.Panel;
import dev.wyverncraft.equipment.Equipment;
import dev.wyverncraft.equipment.Place;
import dev.wyverncraft.forge.Forge;
import dev.wyverncraft.forge.ForgeRecipe;
import dev.wyverncraft.forge.ForgeWork;
import dev.wyverncraft.forge.rules.ForgeOperation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/**
 * What the hunter wishes to forge, and how far the materials are, anywhere: the forge itself is not needed to look. It fits in the smallest window
 * of the game, 320 by 240.
 */
public final class WishlistScreen extends Screen {
    private static final int WIDTH = 260, LEAST = 220, MOST = 320, AROUND = 20, BORDER = 6, TOP = 22, BELOW = 30;
    private static final int INNER = WIDTH - 2 * BORDER, SCROLL_STEP = 20, LINE = 11, ICON = 18, GAP = 6, CROSS = 9;

    /** Null when it was not opened from another screen. */
    @Nullable
    private final Screen parent;
    private int left, top, tall, scroll, length;
    private List<Part> parts = List.of();

    /** Something at a place of the list, from its top left. */
    private sealed interface Part {
        int x();

        int y();
    }

    private record Text(int x, int y, FormattedCharSequence text, int color) implements Part {}

    private record Icon(int x, int y, ItemStack stack) implements Part {}

    /** Takes a wish away. */
    private record Cross(int x, int y, ResourceLocation recipe) implements Part {}

    private record Rule(int x, int y) implements Part {}

    public WishlistScreen(@Nullable Screen parent) {
        super(Component.translatable("wishlist.wyverncraft.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        tall = Mth.clamp(height - AROUND, LEAST, MOST);
        left = (width - WIDTH) / 2;
        top = (height - tall) / 2;
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> onClose()).bounds(left + WIDTH / 2 - 50, top + tall - 25, 100, 20).build());
        tick();
    }

    private int bottom() {
        return top + tall - BELOW;
    }

    // What it says. Made again on each tick: the hunter may pick something up behind this.

    /** Writes from top to bottom. */
    private final class Writer {
        private final List<Part> parts = new ArrayList<>();
        private int y = 4;

        private void text(Component text, int x, int color) {
            for (var line : font.split(text, INNER - x - GAP)) {
                parts.add(new Text(x, y, line, color));
                y += LINE;
            }
        }

        /** Icons with a count beside each, on as many lines as it takes. */
        private void counts(List<Count> counts) {
            int x = GAP;
            for (Count count : counts) {
                int wide = ICON + 2 + font.width(count.text()) + GAP;
                if (x > GAP && x + wide > INNER - GAP) {
                    x = GAP;
                    y += ICON;
                }
                parts.add(new Icon(x, y, count.icon()));
                parts.add(new Text(x + ICON + 1, y + 5, count.text().getVisualOrderText(), count.color()));
                x += wide;
            }
            y += ICON + 2;
        }
    }

    private record Count(ItemStack icon, Component text, int color) {
        private static Count of(ItemStack icon, int held, int needed) {
            return new Count(icon, Component.literal(held + "/" + needed), held >= needed ? Panel.GOOD : Panel.BAD);
        }
    }

    @Override
    public void tick() {
        var writer = new Writer();
        var wishes = ClientWishes.recipes();
        List<ItemStack> held = minecraft.player.getInventory().items;
        if (wishes.isEmpty()) {
            writer.text(Component.translatable("wishlist.wyverncraft.empty"), GAP, Panel.FAINT);
        }
        if (wishes.size() > 1) {
            missing(writer, wishes, held);
        }
        for (var wish : wishes) {
            wish(writer, wish, held);
        }
        parts = writer.parts;
        length = writer.y;
        scroll = Mth.clamp(scroll, 0, Math.max(0, length - (bottom() - top - TOP)));
    }

    /** For all the wishes together: an ingot cannot pay for two of them. */
    private void missing(Writer writer, List<RecipeHolder<ForgeRecipe>> wishes, List<ItemStack> held) {
        List<SizedIngredient> price = wishes.stream().flatMap(wish -> wish.value().ingredients().stream()).toList();
        var reserved = ForgeWork.reserve(held, price);
        List<ItemStack> lacking = new ArrayList<>();
        for (int i = 0; i < price.size(); i++) {
            ItemStack shown = ForgeSheet.shown(price.get(i).ingredient());
            int count = reserved.missing(i);
            if (count > 0) {
                lacking.stream().filter(other -> ItemStack.isSameItemSameComponents(other, shown)).findFirst()
                        .ifPresentOrElse(other -> other.grow(count), () -> lacking.add(shown.copyWithCount(count)));
            }
        }
        if (!lacking.isEmpty()) {
            writer.text(Component.translatable("wishlist.wyverncraft.missing"), GAP, Panel.HEADING);
            writer.counts(lacking.stream().map(stack -> new Count(stack.copyWithCount(1), Component.literal(String.valueOf(stack.getCount())), Panel.BAD)).toList());
        }
    }

    private void wish(Writer writer, RecipeHolder<ForgeRecipe> holder, List<ItemStack> held) {
        ForgeRecipe recipe = holder.value();
        if (writer.y > 4) {
            writer.parts.add(new Rule(GAP, writer.y));
            writer.y += 4;
        }
        writer.parts.add(new Icon(GAP, writer.y, recipe.icon()));
        writer.parts.add(new Cross(INNER - GAP - CROSS - 2, writer.y + 4, holder.id()));
        var name = font.split(ForgeCatalogue.name(recipe), INNER - GAP - ICON - 6 - CROSS - 2 * GAP);
        for (int i = 0; i < Math.min(2, name.size()); i++) {
            writer.parts.add(new Text(GAP + ICON + 4, writer.y + (name.size() == 1 ? 5 : 10 * i), name.get(i), Panel.TEXT));
        }
        writer.y += ICON + 3;

        List<Count> counts = new ArrayList<>();
        ItemStack base = recipe.base().isEmpty() ? ItemStack.EMPTY : owned(recipe, minecraft.player);
        if (recipe.base().isPresent()) {
            counts.add(Count.of(base.isEmpty() ? ForgeSheet.shown(recipe.base().get()) : base, base.isEmpty() ? 0 : 1, 1));
        }
        boolean ready = recipe.base().isEmpty() || !base.isEmpty();
        if (recipe.operation() == ForgeOperation.REINFORCE) {
            ItemStack piece = base.isEmpty() ? recipe.icon() : base;
            if (!canRise(piece)) {
                writer.text(Component.translatable("wishlist.wyverncraft.at_highest"), GAP, Panel.FAINT);
                return;
            }
            writer.text(Component.translatable("wishlist.wyverncraft.points", piece.get(Armour.REINFORCEMENT.get()).missing(Armour.reinforced(piece))), GAP, Panel.FAINT);
            boolean paid = false;
            for (Item material : Forge.materials()) {
                int count = held.stream().filter(stack -> stack.is(material)).mapToInt(ItemStack::getCount).sum(), needed = ForgeWork.price(piece, material);
                paid |= count >= needed;
                // One of them is enough, so none is really missing.
                counts.add(new Count(new ItemStack(material), Component.literal(count + "/" + needed), count >= needed ? Panel.GOOD : Panel.FAINT));
            }
            ready &= paid;
        } else {
            var reserved = ForgeWork.reserve(held, recipe.ingredients());
            for (int i = 0; i < recipe.ingredients().size(); i++) {
                var cost = recipe.ingredients().get(i);
                counts.add(Count.of(ForgeSheet.shown(cost.ingredient()), cost.count() - reserved.missing(i), cost.count()));
                ready &= reserved.missing(i) == 0;
            }
        }
        if (ready) {
            writer.text(Component.translatable("wishlist.wyverncraft.ready"), GAP, Panel.GOOD);
        }
        writer.counts(counts);
    }

    private static boolean canRise(ItemStack piece) {
        var reinforcement = piece.get(Armour.REINFORCEMENT.get());
        return reinforcement != null && Armour.reinforced(piece).level() < reinforcement.highest();
    }

    /** What this recipe would change: the item that is worn first, and one that can still be reinforced before the others. */
    private static ItemStack owned(ForgeRecipe recipe, Player player) {
        var worn = Stream.concat(player.getInventory().armor.stream(), Stream.of(Place.values()).map(Equipment.of(player)::get));
        List<ItemStack> all = Stream.concat(worn, player.getInventory().items.stream())
                .filter(stack -> stack.getCount() == 1 && recipe.base().orElseThrow().test(stack)).toList();
        return all.stream().filter(stack -> recipe.operation() != ForgeOperation.REINFORCE || canRise(stack)).findFirst()
                .orElse(all.isEmpty() ? ItemStack.EMPTY : all.getFirst());
    }

    // How it looks

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(graphics, mouseX, mouseY, partialTick);
        Panel.frame(graphics, left, top, WIDTH, tall);
        graphics.drawString(font, title, left + BORDER + 2, top + 8, Panel.HEADING);
        int x = left + BORDER, from = top + TOP;
        graphics.fill(x, from, x + INNER, bottom(), Panel.WELL);
        graphics.enableScissor(x, from, x + INNER, bottom());
        Part under = at(mouseX, mouseY);
        for (Part part : parts) {
            int px = x + part.x(), py = from + part.y() - scroll;
            if (py < from - ICON || py > bottom()) {
                continue;
            }
            switch (part) {
                case Text text -> graphics.drawString(font, text.text(), px, py, text.color());
                case Icon icon -> {
                    graphics.renderItem(icon.stack(), px, py + 1);
                    graphics.renderItemDecorations(font, icon.stack(), px, py + 1);
                }
                case Cross cross -> cross(graphics, px, py, part == under);
                case Rule rule -> graphics.fill(px, py, px + INNER - 2 * GAP, py + 1, 0xFF3A322B);
            }
        }
        graphics.disableScissor();
        Panel.bar(graphics, x + INNER, from, bottom(), scroll, length);
    }

    private static void cross(GuiGraphics graphics, int x, int y, boolean lit) {
        int color = lit ? 0xFFFFFFFF : 0xFF000000 | Panel.BAD;
        for (int i = 1; i < CROSS - 1; i++) {
            graphics.fill(x + i, y + i, x + i + 1, y + i + 1, color);
            graphics.fill(x + CROSS - 1 - i, y + i, x + CROSS - i, y + i + 1, color);
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        Part under = at(mouseX, mouseY);
        if (under instanceof Icon icon && !icon.stack().isEmpty()) {
            graphics.renderTooltip(font, icon.stack(), mouseX, mouseY);
        } else if (under instanceof Cross) {
            graphics.renderTooltip(font, Component.translatable("wishlist.wyverncraft.remove"), mouseX, mouseY);
        }
    }

    // What it answers to

    /** The icon or the cross there, or null. */
    @Nullable
    private Part at(double mouseX, double mouseY) {
        double x = mouseX - left - BORDER, y = mouseY - top - TOP;
        if (y < 0 || y >= bottom() - top - TOP) {
            return null;
        }
        for (Part part : parts) {
            int size = part instanceof Icon ? ICON : part instanceof Cross ? CROSS : 0;
            if (x >= part.x() && x < part.x() + size && y + scroll >= part.y() && y + scroll < part.y() + size) {
                return part;
            }
        }
        return null;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (at(mouseX, mouseY) instanceof Cross cross) {
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1));
            ClientWishes.ask(cross.recipe(), false);
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        scroll = Mth.clamp(scroll - (int) (scrollY * SCROLL_STEP), 0, Math.max(0, length - (bottom() - top - TOP)));
        return true;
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
    public void onClose() {
        minecraft.setScreen(parent);
    }

    /** A hunt goes on behind this. */
    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
