package dev.wyverncraft.forge;

import dev.wyverncraft.armour.Armour;
import dev.wyverncraft.armour.rules.ArmourPiece;
import dev.wyverncraft.armour.rules.Jewel;
import dev.wyverncraft.damage.Weapons;
import dev.wyverncraft.forge.rules.ForgeOutcome;
import dev.wyverncraft.forge.rules.Reservation;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.neoforged.neoforge.common.crafting.SizedIngredient;

import java.util.List;
import java.util.Set;

/**
 * An order worked out on copies: what the inventory and the item worked on become, or why nothing can be done. The client asks for
 * the same thing, to show it before the player confirms.
 *
 * @param inventory the 36 slots, where the materials come from
 * @param target    the item that changes, wherever it is. Empty for an order that makes something new.
 */
public record ForgeWork(ForgeOutcome outcome, List<ItemStack> inventory, ItemStack target) {
    /** What makes an item what it is. A transformed item takes those of its new kind. */
    private static final Set<DataComponentType<?>> NATURE = Set.of(Armour.PIECE.get(), Armour.RARITY.get(), Armour.REINFORCEMENT.get(),
            Weapons.STATS.get(), Weapons.EDGE.get(), Weapons.HIDDEN_EDGE.get(), Weapons.GUARD.get());

    private static ForgeWork refused(ForgeOutcome why) {
        return new ForgeWork(why, List.of(), ItemStack.EMPTY);
    }

    public boolean isDone() {
        return outcome == ForgeOutcome.DONE;
    }

    /**
     * @param chosen   number of the target in the {@link ForgeMenu}. The first ones are those of the inventory.
     * @param material what pays for a reinforcement
     */
    public static ForgeWork order(ForgeRecipe recipe, ForgeMenu menu, int chosen, Item material) {
        return switch (recipe.operation()) {
            case CRAFT -> craft(recipe, menu.materials(-1));
            case TRANSFORM -> transform(recipe, menu, chosen);
            case REINFORCE -> reinforce(recipe, menu, chosen, material);
        };
    }

    private static ForgeWork craft(ForgeRecipe recipe, List<ItemStack> inventory) {
        return !pay(inventory, recipe.ingredients()) ? refused(ForgeOutcome.MISSING)
                : !add(inventory, recipe.result().copy()) ? refused(ForgeOutcome.FULL)
                : new ForgeWork(ForgeOutcome.DONE, inventory, ItemStack.EMPTY);
    }

    private static ForgeWork transform(ForgeRecipe recipe, ForgeMenu menu, int chosen) {
        ItemStack before = menu.target(chosen, recipe);
        if (before.isEmpty()) {
            return refused(ForgeOutcome.NO_TARGET);
        }
        ItemStack after = transformed(recipe, before);
        if (!menu.canHold(chosen, after)) {
            return refused(ForgeOutcome.NO_TARGET);
        }
        if (!jewelsFit(after)) {
            return refused(ForgeOutcome.JEWELS);
        }
        List<ItemStack> inventory = menu.materials(chosen);
        return pay(inventory, recipe.ingredients()) ? new ForgeWork(ForgeOutcome.DONE, inventory, after) : refused(ForgeOutcome.MISSING);
    }

    /** The item with its new kind, and all that belongs to it. */
    public static ItemStack transformed(ForgeRecipe recipe, ItemStack before) {
        var kept = before.getComponentsPatch().forget(type -> NATURE.contains(type) || recipe.reset().contains(type));
        var after = new ItemStack(recipe.result().getItemHolder(), 1, kept);
        after.applyComponents(recipe.result().getComponentsPatch());
        return after;
    }

    private static ForgeWork reinforce(ForgeRecipe recipe, ForgeMenu menu, int chosen, Item material) {
        ItemStack before = menu.target(chosen, recipe);
        var reinforcement = before.get(Armour.REINFORCEMENT.get());
        if (reinforcement == null) {
            return refused(ForgeOutcome.NO_TARGET);
        }
        var state = Armour.reinforced(before);
        if (state.level() >= reinforcement.highest()) {
            return refused(ForgeOutcome.AT_HIGHEST);
        }
        List<ItemStack> inventory = menu.materials(chosen);
        int points = Forge.points(material), count = price(before, material);
        if (count < 0 || !take(inventory, material, count)) {
            return refused(ForgeOutcome.MISSING);
        }
        var after = before.copy();
        after.set(Armour.REINFORCED.get(), reinforcement.raise(state, count * points));
        return new ForgeWork(ForgeOutcome.DONE, inventory, after);
    }

    /** How many of this material buy the next level, or -1 when it cannot. */
    public static int price(ItemStack piece, Item material) {
        int points = Forge.points(material), missing = piece.get(Armour.REINFORCEMENT.get()).missing(Armour.reinforced(piece));
        return missing == 0 ? 0 : points <= 0 ? -1 : (missing + points - 1) / points;
    }

    // Jewels

    /** @param jewel number of the slot of the inventory it comes from */
    public static ForgeWork insert(ForgeMenu menu, int chosen, int socket, int jewel) {
        ItemStack before = menu.target(chosen);
        ArmourPiece piece = Armour.piece(before);
        List<ItemStack> inventory = menu.materials(chosen);
        if (piece == null || socket < 0 || socket >= piece.sockets().size() || jewel < 0 || jewel >= inventory.size()) {
            return refused(ForgeOutcome.UNKNOWN);
        }
        List<ItemStack> jewels = Armour.jewels(before);
        Jewel what = inventory.get(jewel).get(Armour.JEWEL.get());
        if (what == null || !jewels.get(socket).isEmpty() || !piece.sockets().get(socket).accepts(what)) {
            return refused(ForgeOutcome.SOCKET);
        }
        jewels.set(socket, inventory.get(jewel).split(1));
        return new ForgeWork(ForgeOutcome.DONE, inventory, with(before, jewels));
    }

    public static ForgeWork remove(ForgeMenu menu, int chosen, int socket) {
        ItemStack before = menu.target(chosen);
        List<ItemStack> jewels = Armour.jewels(before);
        if (socket < 0 || socket >= jewels.size() || jewels.get(socket).isEmpty()) {
            return refused(ForgeOutcome.UNKNOWN);
        }
        List<ItemStack> inventory = menu.materials(chosen);
        // The slot of the piece itself is taken too, but shown empty here.
        if (chosen < inventory.size()) {
            inventory.set(chosen, before);
        }
        if (!add(inventory, jewels.set(socket, ItemStack.EMPTY))) {
            return refused(ForgeOutcome.FULL);
        }
        return new ForgeWork(ForgeOutcome.DONE, inventory, with(before, jewels));
    }

    private static ItemStack with(ItemStack piece, List<ItemStack> jewels) {
        var after = piece.copy();
        var contents = ItemContainerContents.fromItems(jewels);
        if (contents.getSlots() == 0) {
            after.remove(Armour.JEWELS.get());
        } else {
            after.set(Armour.JEWELS.get(), contents);
        }
        return after;
    }

    private static boolean jewelsFit(ItemStack stack) {
        ArmourPiece piece = Armour.piece(stack);
        List<ItemStack> jewels = Armour.jewels(stack);
        for (int i = 0; i < jewels.size(); i++) {
            Jewel jewel = jewels.get(i).get(Armour.JEWEL.get());
            if (!jewels.get(i).isEmpty() && (piece == null || i >= piece.sockets().size() || jewel == null || !piece.sockets().get(i).accepts(jewel))) {
                return false;
            }
        }
        return true;
    }

    // The inventory

    public static Reservation reserve(List<ItemStack> inventory, List<SizedIngredient> price) {
        return new Reservation(price.stream().mapToInt(SizedIngredient::count).toArray(), inventory.stream().mapToInt(ItemStack::getCount).toArray(),
                (line, stack) -> price.get(line).ingredient().test(inventory.get(stack)));
    }

    private static boolean pay(List<ItemStack> inventory, List<SizedIngredient> price) {
        var reserved = reserve(inventory, price);
        if (!reserved.isPaid()) {
            return false;
        }
        for (int i = 0; i < inventory.size(); i++) {
            inventory.get(i).shrink(reserved.taken(i));
        }
        return true;
    }

    private static boolean take(List<ItemStack> inventory, Item item, int count) {
        for (ItemStack stack : inventory) {
            if (stack.is(item)) {
                int taken = Math.min(count, stack.getCount());
                stack.shrink(taken);
                count -= taken;
            }
        }
        return count == 0;
    }

    /** Not the way of the game, that destroys what does not fit in creative. */
    private static boolean add(List<ItemStack> inventory, ItemStack stack) {
        for (ItemStack other : inventory) {
            if (ItemStack.isSameItemSameComponents(other, stack)) {
                int moved = Math.min(stack.getCount(), other.getMaxStackSize() - other.getCount());
                other.grow(Math.max(0, moved));
                stack.shrink(Math.max(0, moved));
            }
        }
        for (int i = 0; i < inventory.size() && !stack.isEmpty(); i++) {
            if (inventory.get(i).isEmpty()) {
                inventory.set(i, stack.split(stack.getMaxStackSize()));
            }
        }
        return stack.isEmpty();
    }

    /** Puts everything in place, at once. */
    void apply(Inventory inventory) {
        for (int i = 0; i < this.inventory.size(); i++) {
            if (!ItemStack.matches(this.inventory.get(i), inventory.getItem(i))) {
                inventory.setItem(i, this.inventory.get(i));
            }
        }
    }
}
