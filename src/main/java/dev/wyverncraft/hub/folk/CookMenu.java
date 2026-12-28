package dev.wyverncraft.hub.folk;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * The menu of the cook. It takes one order, as the position of the dish in {@link Dish#menu}, then closes: the same message sent again finds no menu
 * any more. Its slots are not shown, they only keep the client aware of its emeralds.
 */
public final class CookMenu extends AbstractContainerMenu {
    /** Null on the client. */
    @Nullable
    private final Townsfolk cook;

    /** On the client. */
    CookMenu(int id, Inventory inventory) {
        this(id, inventory, null);
    }

    CookMenu(int id, Inventory inventory, @Nullable Townsfolk cook) {
        super(Folk.COOK_MENU.get(), id);
        this.cook = cook;
        for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) {
            addSlot(new Slot(inventory, i, 0, 0));
        }
    }

    static void open(ServerPlayer hunter, Townsfolk cook) {
        hunter.openMenu(new SimpleMenuProvider((id, inventory, player) -> new CookMenu(id, inventory, cook), cook.getDisplayName()));
    }

    /** The game already checked the number of the menu, and {@link #stillValid}. */
    @Override
    public boolean clickMenuButton(Player player, int button) {
        var dishes = Dish.menu(player.registryAccess());
        if (cook == null || !(player instanceof ServerPlayer hunter) || !hunter.isAlive() || button < 0 || button >= dishes.size()) {
            return false;
        }
        hunter.closeContainer();
        Kitchen.order(hunter, cook, dishes.get(button));
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return cook == null || cook.canServe(player);
    }
}
