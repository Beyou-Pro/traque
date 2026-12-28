package dev.wyverncraft.equipment;

import dev.wyverncraft.HunterData;
import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.api.WeaponFamilies;
import dev.wyverncraft.armour.Armour;
import dev.wyverncraft.armour.rules.SkillParameter;
import dev.wyverncraft.combat.Combat;
import dev.wyverncraft.combat.rules.CombatRules;
import dev.wyverncraft.net.EquipmentChanged;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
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

import java.util.Arrays;

/**
 * What a player wears besides the armour of the game: one item in each {@link Place}, then the {@link OldArmour} that waits for
 * some room. The server owns it, clients keep a copy for every player they see.
 */
@EventBusSubscriber(modid = Wyverncraft.ID)
public final class Equipment extends SimpleContainer {
    private static final int WEAPON = Place.WEAPON.ordinal();
    /** The first slot of what waits. */
    static final int WAITING = Place.values().length;
    private static final String WAITING_KEY = "waiting";

    private final Player owner;
    /** Whether the other players may have to be told. */
    private boolean changed;
    /** Copies of what they were last told, by slot. */
    private final ItemStack[] told = new ItemStack[Place.values().length];
    /** The weapon after the last change that was noticed. */
    private ItemStack known = ItemStack.EMPTY;
    private boolean filled;
    private float refill = SkillParameter.STAMINA_REFILL.neutral();
    /** The hotbar slot that stays selected while the weapon is out. */
    private int heldSlot;
    /** Just read from a save of 0.8.0 or 0.9.0, see {@link OldArmour#settle}. */
    boolean fromOldSave;
    /** Pieces of old armour that found their slot taken, until the player is told. */
    int displaced;

    public Equipment(IAttachmentHolder owner) {
        super(WAITING + OldArmour.MOST);
        this.owner = (Player) owner;
        Arrays.fill(told, ItemStack.EMPTY);
    }

    public static Equipment of(Player player) {
        return player.getData(HunterData.EQUIPMENT);
    }

    /** The weapon of this player, in the hand or on the back. Empty without one, never null. */
    public static ItemStack weapon(Player player) {
        return of(player).getItem(WEAPON);
    }

    public static void setWeapon(ServerPlayer player, ItemStack weapon) {
        of(player).setItem(WEAPON, weapon);
    }

    public ItemStack get(Place place) {
        return getItem(place.ordinal());
    }

    public void set(Place place, ItemStack stack) {
        setItem(place.ordinal(), stack);
    }

    /** Whether some old armour still waits for room in the inventory. */
    public boolean isWaiting() {
        for (int i = WAITING; i < getContainerSize(); i++) {
            if (!getItem(i).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    /** Whether the curse of binding keeps this item where it is worn. */
    static boolean isBound(Player player, ItemStack worn) {
        return !player.isCreative() && EnchantmentHelper.has(worn, EnchantmentEffectComponents.PREVENT_ARMOR_CHANGE);
    }

    /** Whether the weapon is out: it is what the main hand holds then, and the hotbar item is put aside. */
    public static boolean isHotbarLocked(Player player) {
        return CombatRules.isWeaponOut(Combat.get(player)) && WeaponFamilies.isWeapon(weapon(player));
    }

    /** To call after any change made to the items themselves, like the wear of the weapon. */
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
        if (mine.isWaiting() && player.isAlive()) {
            OldArmour.makeRoom(player);
        }
        if (mine.filled && mine.known.isEmpty()) {
            // Broken or used up where it was.
            mine.setChanged();
        }
        mine.followRefill(player);
        if (mine.changed) {
            mine.changed = false;
            for (Place place : Place.values()) {
                if (!ItemStack.matches(mine.get(place), mine.told[place.ordinal()])) {
                    mine.told[place.ordinal()] = mine.get(place).copy();
                    mine.tell(player, place);
                }
            }
        }
    }

    /** The client counts its stamina by itself: it starts again from the right amount when the pace changes. */
    private void followRefill(ServerPlayer player) {
        float now = Armour.worn(player).value(SkillParameter.STAMINA_REFILL);
        if (now != refill) {
            refill = now;
            Combat.changeStamina(player, stamina -> stamina);
        }
    }

    private void tell(ServerPlayer player, Place place) {
        PacketDistributor.sendToPlayersTrackingEntity(player, message(player, place));
        // Otherwise the slot of the inventory tells the player.
        if (player.containerMenu != player.inventoryMenu) {
            PacketDistributor.sendToPlayer(player, message(player, place));
        }
    }

    private static EquipmentChanged message(ServerPlayer player, Place place) {
        return new EquipmentChanged(player.getId(), place, of(player).get(place).copy());
    }

    public static void showTo(ServerPlayer watcher, ServerPlayer target) {
        for (Place place : Place.values()) {
            if (!of(target).get(place).isEmpty()) {
                PacketDistributor.sendToPlayer(watcher, message(target, place));
            }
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
        Place place = Place.of(held);
        if (event.getHand() != InteractionHand.MAIN_HAND || place == null || !CombatRules.canUseItems(Combat.get(player))
                || isBound(player, of(player).get(place))) {
            return;
        }
        if (player instanceof ServerPlayer hunter) {
            ItemStack before = of(hunter).get(place);
            of(hunter).set(place, held.split(1));
            if (held.isEmpty()) {
                hunter.setItemInHand(InteractionHand.MAIN_HAND, before);
            } else if (!hunter.addItem(before)) {
                hunter.drop(before, false);
            }
            of(hunter).playSound(place);
        }
        event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
        event.setCanceled(true);
    }

    void playSound(Place place) {
        if (!owner.level().isClientSide) {
            var sound = place == Place.WEAPON ? SoundEvents.ARMOR_EQUIP_IRON : SoundEvents.ARMOR_EQUIP_LEATHER;
            owner.level().playSound(null, owner.getX(), owner.getY(), owner.getZ(), sound.value(), SoundSource.PLAYERS, 1, 1);
        }
    }

    // Death. Leaving the End copies everything by itself.

    /** First, so that the mods that collect the drops of a player find our equipment among them. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void onDrops(LivingDropsEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.level().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY)) {
            return;
        }
        var others = player.captureDrops(event.getDrops());
        for (ItemStack stack : of(player).removeAllItems()) {
            if (!EnchantmentHelper.has(stack, EnchantmentEffectComponents.PREVENT_EQUIPMENT_DROP)) {
                player.drop(stack, true, false);
            }
        }
        player.captureDrops(others);
    }

    /** The same rule as for the inventory. */
    @SubscribeEvent
    static void onClone(PlayerEvent.Clone event) {
        if (event.isWasDeath() && event.getEntity() instanceof ServerPlayer player && (event.getOriginal().isSpectator()
                || player.level().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY))) {
            Equipment before = of(event.getOriginal()), after = of(player);
            for (int i = 0; i < before.getContainerSize(); i++) {
                after.setItem(i, before.getItem(i));
            }
        }
    }

    // Saving

    public static final IAttachmentSerializer<CompoundTag, Equipment> SAVED = new IAttachmentSerializer<>() {
        /** Fills the one the player already has: the slots of its inventory show that one. */
        @Override
        public Equipment read(IAttachmentHolder holder, CompoundTag tag, HolderLookup.Provider registries) {
            Equipment equipment = holder.getData(HunterData.EQUIPMENT);
            for (Place place : Place.values()) {
                equipment.set(place, ItemStack.parseOptional(registries, tag.getCompound(place.key)));
            }
            var waiting = tag.getList(WAITING_KEY, Tag.TAG_COMPOUND);
            for (int i = 0; i < OldArmour.MOST; i++) {
                equipment.setItem(WAITING + i, ItemStack.parseOptional(registries, waiting.getCompound(i)));
            }
            OldArmour.read(equipment, tag, registries);
            return equipment;
        }

        @Override
        public CompoundTag write(Equipment equipment, HolderLookup.Provider registries) {
            CompoundTag tag = new CompoundTag();
            for (Place place : Place.values()) {
                if (!equipment.get(place).isEmpty()) {
                    tag.put(place.key, equipment.get(place).save(registries));
                }
            }
            if (equipment.isWaiting()) {
                var waiting = new ListTag();
                for (int i = WAITING; i < equipment.getContainerSize(); i++) {
                    waiting.add(equipment.getItem(i).saveOptional(registries));
                }
                tag.put(WAITING_KEY, waiting);
            }
            return tag.isEmpty() ? null : tag;
        }
    };
}
