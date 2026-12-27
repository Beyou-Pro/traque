package dev.wyverncraft.equipment;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.combat.Combat;
import dev.wyverncraft.combat.rules.CombatRules;
import dev.wyverncraft.damage.Weapons;
import dev.wyverncraft.net.WeaponChanged;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.GameRules;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import net.neoforged.neoforge.attachment.IAttachmentSerializer;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;

/** What a player wears besides the armour of the game. The server owns it, clients keep a copy for every player they see. */
@EventBusSubscriber(modid = Wyverncraft.ID)
public final class Equipment extends SimpleContainer {
    private static final int WEAPON = 0;
    /** Of the slots, in the saved player. */
    private static final List<String> NAMES = List.of("weapon");

    private final Player owner;
    /** Whether the other players still have to be told. */
    private boolean changed;
    /** The weapon after the last change that was noticed. */
    private ItemStack known = ItemStack.EMPTY;
    private boolean filled;
    /** The hotbar slot that stays selected while the weapon is out. */
    private int heldSlot;

    public Equipment(IAttachmentHolder owner) {
        super(NAMES.size());
        this.owner = (Player) owner;
    }

    public static Equipment of(Player player) {
        return player.getData(Wyverncraft.EQUIPMENT);
    }

    /** The weapon of this player, in the hand or on the back. Empty without one, never null. */
    public static ItemStack weapon(Player player) {
        return of(player).getItem(WEAPON);
    }

    public static void setWeapon(ServerPlayer player, ItemStack weapon) {
        of(player).setItem(WEAPON, weapon);
    }

    /** Whether the weapon is out: it is what the main hand holds then, and the hotbar item is put aside. */
    public static boolean isHotbarLocked(Player player) {
        return CombatRules.isWeaponOut(Combat.get(player)) && Weapons.isGreatsword(weapon(player));
    }

    /** To call after any change made to the weapon itself, like its wear. */
    @Override
    public void setChanged() {
        super.setChanged();
        ItemStack weapon = getItem(WEAPON);
        boolean another = weapon.isEmpty() || weapon != known && !ItemStack.matches(weapon, known);
        known = weapon;
        filled = !weapon.isEmpty();
        changed = true;
        if (another && owner instanceof ServerPlayer player) {
            Combat.onWeaponTaken(player);
        }
    }

    /** Server side, once per tick. */
    public static void tick(ServerPlayer player) {
        Equipment mine = of(player);
        if (mine.filled && mine.known.isEmpty()) {
            // Broken or used up where it was.
            mine.setChanged();
        }
        if (mine.changed) {
            mine.changed = false;
            PacketDistributor.sendToPlayersTrackingEntity(player, message(player));
            // Otherwise the slot of the inventory tells the player.
            if (player.containerMenu != player.inventoryMenu) {
                PacketDistributor.sendToPlayer(player, message(player));
            }
        }
    }

    private static WeaponChanged message(ServerPlayer player) {
        return new WeaponChanged(player.getId(), weapon(player).copy());
    }

    public static void showTo(ServerPlayer watcher, ServerPlayer target) {
        if (!weapon(target).isEmpty()) {
            PacketDistributor.sendToPlayer(watcher, message(target));
        }
    }

    // Hotbar

    /** The weapon has just been taken out. */
    public static void lockHotbar(ServerPlayer player) {
        of(player).heldSlot = player.getInventory().selected;
    }

    /** Undoes what a command or another mod did to the selected slot. */
    public static void keepHotbarLocked(ServerPlayer player) {
        int slot = of(player).heldSlot;
        if (player.getInventory().selected != slot && isHotbarLocked(player)) {
            player.getInventory().selected = slot;
            sendSelectedSlot(player);
        }
    }

    public static void sendSelectedSlot(ServerPlayer player) {
        player.connection.send(new ClientboundSetCarriedItemPacket(player.getInventory().selected));
    }

    // Equipping

    /** The server swaps the two, then tells the client: nothing to undo there if it is refused. */
    @SubscribeEvent
    static void onUseItem(PlayerInteractEvent.RightClickItem event) {
        Player player = event.getEntity();
        ItemStack held = event.getItemStack();
        if (event.getHand() != InteractionHand.MAIN_HAND || !Weapons.isGreatsword(held) || !CombatRules.canUseItems(Combat.get(player))) {
            return;
        }
        if (player instanceof ServerPlayer hunter) {
            ItemStack before = weapon(hunter);
            setWeapon(hunter, held.split(1));
            if (held.isEmpty()) {
                hunter.setItemInHand(InteractionHand.MAIN_HAND, before);
            } else if (!hunter.addItem(before)) {
                hunter.drop(before, false);
            }
            playSound(hunter);
        }
        event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
        event.setCanceled(true);
    }

    static void playSound(Player player) {
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.PLAYERS, 1, 1);
    }

    void playSound() {
        if (!owner.level().isClientSide) {
            playSound(owner);
        }
    }

    // Death. Leaving the End copies everything by itself.

    /** First, so that the mods that collect the drops of a player find the weapon among them. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void onDrops(LivingDropsEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.level().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY)) {
            return;
        }
        ItemStack weapon = of(player).removeItemNoUpdate(WEAPON);
        of(player).setChanged();
        if (!EnchantmentHelper.has(weapon, EnchantmentEffectComponents.PREVENT_EQUIPMENT_DROP)) {
            var others = player.captureDrops(event.getDrops());
            player.drop(weapon, true, false);
            player.captureDrops(others);
        }
    }

    /** The same rule as for the inventory. */
    @SubscribeEvent
    static void onClone(PlayerEvent.Clone event) {
        if (event.isWasDeath() && event.getEntity() instanceof ServerPlayer player && (event.getOriginal().isSpectator()
                || player.level().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY))) {
            setWeapon(player, weapon(event.getOriginal()));
        }
    }

    // Saving

    public static final IAttachmentSerializer<CompoundTag, Equipment> SAVED = new IAttachmentSerializer<>() {
        /** Fills the one the player already has: the slots of its inventory show that one. */
        @Override
        public Equipment read(IAttachmentHolder holder, CompoundTag tag, HolderLookup.Provider registries) {
            Equipment equipment = holder.getData(Wyverncraft.EQUIPMENT);
            for (int slot = 0; slot < NAMES.size(); slot++) {
                equipment.setItem(slot, ItemStack.parseOptional(registries, tag.getCompound(NAMES.get(slot))));
            }
            return equipment;
        }

        @Override
        public CompoundTag write(Equipment equipment, HolderLookup.Provider registries) {
            CompoundTag tag = new CompoundTag();
            for (int slot = 0; slot < NAMES.size(); slot++) {
                if (!equipment.getItem(slot).isEmpty()) {
                    tag.put(NAMES.get(slot), equipment.getItem(slot).save(registries));
                }
            }
            return tag.isEmpty() ? null : tag;
        }
    };
}
