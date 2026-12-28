package dev.wyverncraft.hub.folk;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MerchantMenu;

/** The trading menu of the game, except that several hunters may use it at once. */
final class ShopMenu extends MerchantMenu {
    private final Townsfolk trader;

    private ShopMenu(int id, Inventory inventory, Townsfolk trader) {
        super(id, inventory, trader);
        this.trader = trader;
    }

    static void open(ServerPlayer hunter, Townsfolk trader) {
        hunter.openMenu(new SimpleMenuProvider((id, inventory, player) -> new ShopMenu(id, inventory, trader), trader.getDisplayName()))
                .ifPresent(id -> hunter.sendMerchantOffers(id, trader.getOffers(), 0, 0, false, false));
    }

    @Override
    public boolean stillValid(Player player) {
        return trader.canServe(player);
    }
}
