package dev.wyverncraft.client.forge;

import dev.wyverncraft.armour.Armour;
import dev.wyverncraft.armour.rules.Jewel;
import dev.wyverncraft.armour.rules.Socket;
import dev.wyverncraft.client.EquipmentTooltip;
import dev.wyverncraft.damage.Names;
import dev.wyverncraft.equipment.Place;
import dev.wyverncraft.forge.Forge;
import dev.wyverncraft.forge.ForgeMenu;
import dev.wyverncraft.forge.ForgeRecipe;
import dev.wyverncraft.forge.ForgeRequest;
import dev.wyverncraft.forge.ForgeWork;
import dev.wyverncraft.forge.JewelRequest;
import dev.wyverncraft.forge.rules.ForgeOperation;
import dev.wyverncraft.forge.rules.ForgeOutcome;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** What the right side says about what is chosen, and the order it would send. */
final class ForgeSheet {
    private static final int WIDTH = 160, SCROLL_BAR = 4, ICON = 18, LINE = 10;
    /** While several items can pay for the same line, each one is shown this long, in milliseconds. */
    private static final long SHOWN_FOR = 1200;

    /** @param click null for a line that only says something */
    record Line(ItemStack icon, List<FormattedCharSequence> text, int indent, int color, boolean chosen, Runnable click) {
        int height() {
            return icon.isEmpty() ? LINE * text.size() : Math.max(16, 6 + LINE * text.size());
        }
    }

    private final ForgeScreen screen;
    private final List<Line> lines = new ArrayList<>();
    private ItemStack titleIcon = ItemStack.EMPTY;
    private Component title = Component.empty();
    private String verb = "craft";
    /** What the order would give, or null while there is none to make. */
    private ForgeOutcome outcome;

    /** What the player chose among the possible ones. Another one takes over when it is gone. */
    private int target = -1, socket, jewel = -1;
    private Item material = Items.AIR;

    ForgeSheet(ForgeScreen screen) {
        this.screen = screen;
    }

    List<Line> lines() {
        return lines;
    }

    int height() {
        return lines.stream().mapToInt(Line::height).sum();
    }

    ItemStack titleIcon() {
        return titleIcon;
    }

    Component title() {
        return title;
    }

    Component verb() {
        return Component.translatable("forge.wyverncraft.verb." + verb);
    }

    ForgeOutcome outcome() {
        return outcome;
    }

    boolean canWork() {
        return outcome == ForgeOutcome.DONE;
    }

    private Line at(int y) {
        for (Line line : lines) {
            if (y >= 0 && y < line.height()) {
                return line;
            }
            y -= line.height();
        }
        return null;
    }

    ItemStack icon(int y) {
        return at(y) == null ? ItemStack.EMPTY : at(y).icon();
    }

    Runnable click(int y) {
        return at(y) == null ? null : at(y).click();
    }

    /** One of the items that this ingredient accepts, each in turn. */
    static ItemStack shown(Ingredient ingredient) {
        ItemStack[] items = ingredient.getItems();
        return items.length == 0 ? ItemStack.EMPTY : items[(int) (Util.getMillis() / SHOWN_FOR % items.length)];
    }

    void refresh() {
        lines.clear();
        titleIcon = ItemStack.EMPTY;
        title = Component.empty();
        verb = "craft";
        outcome = null;
        RecipeHolder<ForgeRecipe> recipe = screen.catalogue.recipe();
        if (recipe != null) {
            recipe(recipe);
        } else if (screen.catalogue.chosen() instanceof Integer slot) {
            sockets(slot);
        }
    }

    void confirm() {
        ForgeMenu menu = screen.getMenu();
        RecipeHolder<ForgeRecipe> recipe = screen.catalogue.recipe();
        if (recipe != null) {
            PacketDistributor.sendToServer(new ForgeRequest(menu.containerId, menu.next(), recipe.id(), target, BuiltInRegistries.ITEM.getKey(material)));
        } else if (screen.catalogue.chosen() instanceof Integer slot) {
            PacketDistributor.sendToServer(new JewelRequest(menu.containerId, menu.next(), slot, socket, jewel));
        }
        screen.sent();
    }

    // Recipes

    private void recipe(RecipeHolder<ForgeRecipe> holder) {
        ForgeRecipe recipe = holder.value();
        ForgeMenu menu = screen.getMenu();
        titleIcon = recipe.icon();
        title = ForgeCatalogue.name(recipe);
        verb = Names.of(recipe.operation());
        var targets = ForgeCatalogue.targets(menu, recipe);
        if (!targets.contains(target)) {
            target = targets.isEmpty() ? -1 : targets.getFirst();
        }
        ItemStack before = menu.target(target);
        if (recipe.operation() == ForgeOperation.REINFORCE && !before.isEmpty()) {
            chooseMaterial(recipe, before);
        }
        ForgeWork work = ForgeWork.order(recipe, menu, target, material);
        outcome = work.outcome();
        Component lock = screen.locked.get(holder.id());
        if (lock != null) {
            outcome = ForgeOutcome.LOCKED;
            text(Component.translatable("forge.wyverncraft.requires", lock), ForgeScreen.BAD);
        }
        if (recipe.base().isPresent()) {
            heading(recipe.operation() == ForgeOperation.REINFORCE ? "to_reinforce" : "to_transform");
            if (targets.isEmpty()) {
                item(shown(recipe.base().get()), name(recipe.base().get()).append(" 0/1"), ForgeScreen.BAD, false, null);
            }
            for (int slot : targets) {
                item(menu.target(slot), owned(menu, slot), ForgeScreen.TEXT, slot == target, () -> target = slot);
            }
        }
        if (!recipe.ingredients().isEmpty()) {
            heading("cost");
            var reserved = ForgeWork.reserve(menu.materials(target), recipe.ingredients());
            for (int i = 0; i < recipe.ingredients().size(); i++) {
                var cost = recipe.ingredients().get(i);
                int held = menu.materials(target).stream().filter(cost.ingredient()).mapToInt(ItemStack::getCount).sum();
                // Enough for this line alone, but another one takes the same items.
                int missing = reserved.missing(i);
                item(shown(cost.ingredient()), name(cost.ingredient()).append(" " + (missing > 0 ? Math.min(held, cost.count() - missing) : held) + "/" + cost.count()),
                        missing == 0 ? ForgeScreen.GOOD : ForgeScreen.BAD, false, null);
            }
        }
        if (recipe.operation() == ForgeOperation.REINFORCE) {
            points(before);
            if (before.isEmpty()) {
                heading("result");
                facts(recipe.icon());
            } else {
                comparison(before, afterReinforcing(before));
            }
        } else if (recipe.operation() == ForgeOperation.TRANSFORM && !before.isEmpty()) {
            comparison(before, ForgeWork.transformed(recipe, before));
        } else {
            heading("result");
            facts(recipe.result());
        }
    }

    private void chooseMaterial(ForgeRecipe recipe, ItemStack before) {
        var materials = Forge.materials();
        if (!materials.contains(material)) {
            material = materials.stream().filter(item -> ForgeWork.order(recipe, screen.getMenu(), target, item).isDone()).findFirst()
                    .orElse(materials.isEmpty() ? Items.AIR : materials.getFirst());
        }
    }

    /** The price of a reinforcement, in each material that can pay for it. */
    private void points(ItemStack piece) {
        var reinforcement = piece.get(Armour.REINFORCEMENT.get());
        if (reinforcement == null || Armour.reinforced(piece).level() >= reinforcement.highest()) {
            return;
        }
        heading("cost");
        text(Component.translatable("forge.wyverncraft.points", reinforcement.missing(Armour.reinforced(piece))), ForgeScreen.TEXT);
        for (Item item : Forge.materials()) {
            int held = screen.getMenu().materials(target).stream().filter(stack -> stack.is(item)).mapToInt(ItemStack::getCount).sum();
            int count = ForgeWork.price(piece, item);
            item(new ItemStack(item), Component.translatable("forge.wyverncraft.material", item.getDescription(), Forge.points(item)).append(" " + held + "/" + count),
                    held >= count ? ForgeScreen.GOOD : ForgeScreen.FAINT, item == material, () -> material = item);
        }
    }

    private ItemStack afterReinforcing(ItemStack before) {
        var reinforcement = before.get(Armour.REINFORCEMENT.get());
        var state = Armour.reinforced(before);
        var after = before.copy();
        if (reinforcement != null && state.level() < reinforcement.highest()) {
            after.set(Armour.REINFORCED.get(), reinforcement.raise(state, ForgeWork.price(before, material) * Forge.points(material)));
        }
        return after;
    }

    // Jewels

    private void sockets(int slot) {
        ForgeMenu menu = screen.getMenu();
        ItemStack piece = menu.target(slot);
        titleIcon = piece;
        title = owned(menu, slot);
        var sockets = Armour.piece(piece) == null ? List.<Socket>of() : Armour.piece(piece).sockets();
        var jewels = Armour.jewels(piece);
        socket = Math.min(socket, jewels.size() - 1);
        heading("sockets");
        for (int i = 0; i < jewels.size(); i++) {
            int index = i;
            ItemStack inPlace = jewels.get(i);
            Component content = inPlace.isEmpty() ? Component.translatable("tooltip.wyverncraft.socket_empty") : inPlace.getHoverName();
            Component text = i >= sockets.size() ? content
                    : EquipmentTooltip.socket(sockets.get(i).kind(), sockets.get(i).tier()).append(" : ").append(content);
            item(inPlace.isEmpty() ? new ItemStack(Items.GLASS_PANE) : inPlace, text, ForgeScreen.TEXT, i == socket, () -> socket = index);
        }
        boolean taken = !jewels.get(socket).isEmpty();
        verb = taken ? "remove" : "insert";
        if (taken) {
            jewel = JewelRequest.REMOVE;
            outcome = ForgeWork.remove(menu, slot, socket).outcome();
        } else {
            var inventory = menu.materials(slot);
            heading("jewels");
            List<Integer> fitting = new ArrayList<>();
            for (int i = 0; i < inventory.size(); i++) {
                Jewel jewel = inventory.get(i).get(Armour.JEWEL.get());
                if (jewel != null && sockets.get(socket).accepts(jewel)) {
                    fitting.add(i);
                }
            }
            if (!fitting.contains(jewel)) {
                jewel = fitting.isEmpty() ? JewelRequest.REMOVE : fitting.getFirst();
            }
            for (int i : fitting) {
                item(inventory.get(i), Component.empty().append(inventory.get(i).getHoverName()).append(" x" + inventory.get(i).getCount()),
                        ForgeScreen.TEXT, i == jewel, () -> jewel = i);
            }
            if (fitting.isEmpty()) {
                text(Component.translatable("forge.wyverncraft.no_jewel"), ForgeScreen.FAINT);
            }
            if (!fitting.isEmpty()) {
                ForgeWork work = ForgeWork.insert(menu, slot, socket, jewel);
                outcome = work.outcome();
                comparison(piece, work.target());
                return;
            }
        }
        heading("result");
        facts(piece);
    }

    // Lines

    private static Component owned(ForgeMenu menu, int slot) {
        Component name = menu.target(slot).getHoverName();
        return ForgeMenu.isWorn(slot) ? Component.translatable("forge.wyverncraft.worn", name) : name;
    }

    private static MutableComponent name(Ingredient ingredient) {
        ItemStack shown = shown(ingredient);
        return shown.isEmpty() ? Component.literal("?") : ingredient.getItems().length > 1
                ? Component.translatable("forge.wyverncraft.or_similar", ingredient.getItems()[0].getHoverName()) : Component.empty().append(shown.getHoverName());
    }

    private void heading(String key) {
        text(Component.translatable("forge.wyverncraft.heading." + key), ForgeScreen.HEADING);
    }

    private void text(Component text, int color) {
        lines.add(new Line(ItemStack.EMPTY, split(text, 2), 2, color, false, null));
    }

    private void item(ItemStack icon, Component text, int color, boolean chosen, Runnable click) {
        lines.add(new Line(icon, split(text, ICON + 2), ICON + 2, color, chosen, click));
    }

    private static List<FormattedCharSequence> split(Component text, int indent) {
        Font font = Minecraft.getInstance().font;
        return font.split(text, WIDTH - SCROLL_BAR - indent);
    }

    /** Where it is worn and how rare it is, then what its tooltip says. */
    private void facts(ItemStack stack) {
        Player player = Minecraft.getInstance().player;
        nature(stack, player);
        EquipmentTooltip.facts(stack, player).forEach(fact -> text(fact, ForgeScreen.TEXT));
    }

    private void nature(ItemStack stack, Player player) {
        Place place = Place.of(stack);
        EquipmentSlot slot = player.getEquipmentSlotForItem(stack);
        String where = place != null ? place.key : slot.isArmor() ? slot.getName() : null;
        if (where != null) {
            text(Component.translatable("forge.wyverncraft.place", Component.translatable("forge.wyverncraft.place." + where)), ForgeScreen.FAINT);
        }
        text(Component.translatable("forge.wyverncraft.rarity", Component.translatable("forge.wyverncraft.rarity." + Names.of(stack.getRarity()))), ForgeScreen.FAINT);
    }

    private void changes(String heading, String sign, List<Component> facts, Set<Component> kept, int color) {
        var changed = facts.stream().filter(fact -> !kept.contains(fact)).toList();
        if (!changed.isEmpty()) {
            heading(heading);
            changed.forEach(fact -> text(Component.literal(sign).append(fact.getString()), color));
        }
    }

    /** What goes, what comes, then what stays the same. */
    private void comparison(ItemStack before, ItemStack after) {
        Player player = Minecraft.getInstance().player;
        var then = EquipmentTooltip.facts(before, player);
        var now = EquipmentTooltip.facts(after, player);
        if (then.equals(now)) {
            heading("result");
            facts(after);
            return;
        }
        var kept = new HashSet<>(then);
        kept.retainAll(now);
        changes("before", "- ", then, kept, ForgeScreen.BAD);
        changes("after", "+ ", now, kept, ForgeScreen.GOOD);
        heading("unchanged");
        nature(after, player);
        now.stream().filter(kept::contains).forEach(fact -> text(fact, ForgeScreen.TEXT));
    }
}
