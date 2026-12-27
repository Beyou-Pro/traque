package dev.wyverncraft.equipment;

import dev.wyverncraft.Wyverncraft;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

import java.util.List;

/**
 * In 0.8.0 and 0.9.0 the armour had slots of its own. What a player of that time wears goes to the slots of the game when they
 * are free, otherwise to the inventory. Without room there either, it waits with the equipment, worn by nobody.
 */
@EventBusSubscriber(modid = Wyverncraft.ID)
public final class OldArmour {
    /** The slots of that time, under the name they had in the saved player. */
    private static final List<String> KEYS = List.of("helmet", "chest", "gloves", "leggings");
    /** No more than these four can ever wait. */
    public static final int MOST = KEYS.size();

    private OldArmour() {}

    /** All of it waits first: the inventory of the player is only read later. */
    static void read(Equipment equipment, CompoundTag tag, HolderLookup.Provider registries) {
        for (int i = 0; i < MOST; i++) {
            if (tag.contains(KEYS.get(i))) {
                equipment.setItem(Equipment.WAITING + i, ItemStack.parseOptional(registries, tag.getCompound(KEYS.get(i))));
                equipment.fromOldSave = true;
            }
        }
    }

    /** Once the whole player is read. What is saved next no longer has the old slots, so this happens once. */
    public static void settle(Player player) {
        Equipment equipment = Equipment.of(player);
        if (!equipment.fromOldSave) {
            return;
        }
        equipment.fromOldSave = false;
        for (int i = Equipment.WAITING; i < equipment.getContainerSize(); i++) {
            ItemStack piece = equipment.getItem(i);
            EquipmentSlot slot = player.getEquipmentSlotForItem(piece);
            if (slot.isArmor() && player.getItemBySlot(slot).isEmpty()) {
                player.setItemSlot(slot, equipment.removeItemNoUpdate(i));
            } else if (!piece.isEmpty()) {
                equipment.displaced++;
            }
        }
        makeRoom(player);
    }

    /** Puts in the inventory as much as it can take. Not through the game's own way, which destroys the surplus in creative. */
    static void makeRoom(Player player) {
        Equipment equipment = Equipment.of(player);
        for (int i = Equipment.WAITING; i < equipment.getContainerSize(); i++) {
            int free = equipment.getItem(i).isEmpty() ? -1 : player.getInventory().getFreeSlot();
            if (free >= 0) {
                player.getInventory().setItem(free, equipment.removeItem(i, Integer.MAX_VALUE));
            }
        }
    }

    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        Equipment equipment = Equipment.of(event.getEntity());
        if (equipment.displaced > 0) {
            event.getEntity().sendSystemMessage(Component.translatable("message.wyverncraft.armour_displaced", equipment.displaced));
            equipment.displaced = 0;
        }
        if (equipment.isWaiting()) {
            event.getEntity().sendSystemMessage(Component.translatable("message.wyverncraft.armour_waiting"));
        }
    }
}
