package dev.wyverncraft.forge;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.equipment.Equipment;
import dev.wyverncraft.equipment.Place;
import dev.wyverncraft.forge.rules.ForgeOutcome;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.entity.player.AdvancementEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.TreeMap;

/**
 * The forge as one player uses it. It keeps no item: its slots only show those of the player, so that both sides see the same.
 * Orders come as our own packets, one at a time, and the server works each of them out again.
 */
@EventBusSubscriber(modid = Wyverncraft.ID)
public final class ForgeMenu extends AbstractContainerMenu {
    private static final List<EquipmentSlot> WORN = List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET);
    private static final int WORN_FROM = Inventory.INVENTORY_SIZE, PLACES_FROM = WORN_FROM + WORN.size();

    private final Player player;
    private final ContainerLevelAccess where;
    /** Number of the next order. An order with another number is an old one, sent again. */
    private int next;
    private ForgeStatus told;
    /** Whether the locks may have changed since they were told. Looking at every recipe on each tick would cost more with each addon. */
    private boolean stale = true;

    /** Nobody can take or put anything here. */
    private static final class Shown extends Slot {
        Shown(Container container, int index) {
            super(container, index, 0, 0);
        }

        @Override
        public boolean isActive() {
            return false;
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return false;
        }

        @Override
        public boolean mayPickup(Player player) {
            return false;
        }
    }

    /** On the client. */
    ForgeMenu(int id, Inventory inventory) {
        this(id, inventory, ContainerLevelAccess.NULL);
    }

    ForgeMenu(int id, Inventory inventory, ContainerLevelAccess where) {
        super(Forge.MENU.get(), id);
        this.player = inventory.player;
        this.where = where;
        for (int i = 0; i < WORN_FROM; i++) {
            addSlot(new Shown(inventory, i));
        }
        for (EquipmentSlot slot : WORN) {
            addSlot(new Shown(inventory, Inventory.INVENTORY_SIZE + slot.getIndex()));
        }
        for (Place place : Place.values()) {
            addSlot(new Shown(Equipment.of(player), place.ordinal()));
        }
    }

    // What both sides read

    /** Copies of the 36 slots of the inventory, without the item that is worked on. */
    public List<ItemStack> materials(int chosen) {
        List<ItemStack> copies = new ArrayList<>();
        for (int i = 0; i < WORN_FROM; i++) {
            copies.add(i == chosen ? ItemStack.EMPTY : getSlot(i).getItem().copy());
        }
        return copies;
    }

    /** The item in this slot, or an empty one when there is nothing to work on. */
    public ItemStack target(int chosen) {
        ItemStack stack = chosen < 0 || chosen >= slots.size() ? ItemStack.EMPTY : getSlot(chosen).getItem();
        return stack.getCount() == 1 ? stack : ItemStack.EMPTY;
    }

    public ItemStack target(int chosen, ForgeRecipe recipe) {
        ItemStack stack = target(chosen);
        return recipe.base().orElseThrow().test(stack) ? stack : ItemStack.EMPTY;
    }

    /** Whether that item may be where this one is: what is worn stays worn. */
    boolean canHold(int chosen, ItemStack stack) {
        return chosen < WORN_FROM || (chosen < PLACES_FROM ? player.getEquipmentSlotForItem(stack) == WORN.get(chosen - WORN_FROM)
                : Place.values()[chosen - PLACES_FROM].accepts(stack));
    }

    public static boolean isWorn(int chosen) {
        return chosen >= WORN_FROM;
    }

    public int next() {
        return next;
    }

    // The client

    public void follow(int number) {
        next = number;
    }

    // The server

    /** The menu this player has open, if this order is meant for it and is not an old one. */
    private static Optional<ForgeMenu> of(ServerPlayer player, int id, int number) {
        return player.containerMenu instanceof ForgeMenu menu && menu.containerId == id && menu.next == number && player.isAlive()
                && !player.isSpectator() && menu.stillValid(player) ? Optional.of(menu) : Optional.empty();
    }

    /** Every order that is not an old one gets one answer. */
    public static void answer(ServerPlayer player, ForgeRequest request) {
        of(player, request.menu(), request.number()).ifPresent(menu -> {
            ForgeRecipe recipe = Forge.recipe(player.serverLevel().getRecipeManager(), request.recipe());
            ForgeWork work = recipe == null ? null : ForgeWork.order(recipe, menu, request.target(), BuiltInRegistries.ITEM.get(request.material()));
            ForgeOutcome outcome = recipe == null ? ForgeOutcome.UNKNOWN : !Forge.isUnlocked(player, recipe) ? ForgeOutcome.LOCKED : work.outcome();
            menu.finish(player, outcome, work, request.target(), SoundEvents.SMITHING_TABLE_USE);
            if (outcome == ForgeOutcome.DONE) {
                Wishlist.fulfil(player, request.recipe());
            }
        });
    }

    public static void answer(ServerPlayer player, JewelRequest request) {
        of(player, request.menu(), request.number()).ifPresent(menu -> {
            ForgeWork work = request.jewel() == JewelRequest.REMOVE ? ForgeWork.remove(menu, request.target(), request.socket())
                    : ForgeWork.insert(menu, request.target(), request.socket(), request.jewel());
            menu.finish(player, work.outcome(), work, request.target(), SoundEvents.AMETHYST_BLOCK_PLACE);
        });
    }

    private void finish(ServerPlayer player, ForgeOutcome outcome, ForgeWork work, int chosen, SoundEvent sound) {
        if (outcome == ForgeOutcome.DONE) {
            work.apply(player.getInventory());
            if (!work.target().isEmpty()) {
                getSlot(chosen).set(work.target());
            }
            where.execute((level, pos) -> level.playSound(null, pos, sound, SoundSource.BLOCKS, 1, 1));
        }
        next++;
        // First what changed, so that the client already has it when it reads the answer.
        broadcastChanges();
        PacketDistributor.sendToPlayer(player, new ForgeAnswer(containerId, next, outcome));
    }

    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        if (stale && player instanceof ServerPlayer hunter) {
            stale = false;
            tell(hunter);
        }
    }

    private static void forgetLocks(Player player) {
        if (player.containerMenu instanceof ForgeMenu menu) {
            menu.stale = true;
        }
    }

    /** Won or taken back. */
    @SubscribeEvent
    static void onAdvancement(AdvancementEvent.AdvancementProgressEvent event) {
        forgetLocks(event.getEntity());
    }

    /** The recipes and the advancements were read again. */
    @SubscribeEvent
    static void onReload(OnDatapackSyncEvent event) {
        event.getRelevantPlayers().forEach(ForgeMenu::forgetLocks);
    }

    /** What the client cannot know by itself. */
    private void tell(ServerPlayer hunter) {
        var recipes = hunter.serverLevel().getRecipeManager();
        var locked = new TreeMap<ResourceLocation, Component>();
        for (RecipeHolder<ForgeRecipe> recipe : recipes.getAllRecipesFor(Forge.RECIPES.get())) {
            if (!Forge.isUnlocked(hunter, recipe.value())) {
                locked.put(recipe.id(), Forge.lock(hunter, recipe.value()));
            }
        }
        var status = new ForgeStatus(containerId, locked);
        if (!status.equals(told)) {
            told = status;
            PacketDistributor.sendToPlayer(hunter, status);
        }
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(where, player, Forge.BLOCK.get());
    }
}
