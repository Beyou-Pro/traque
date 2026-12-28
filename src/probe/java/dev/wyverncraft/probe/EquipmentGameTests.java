package dev.wyverncraft.probe;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.combat.Combat;
import dev.wyverncraft.combat.rules.CombatAction;
import dev.wyverncraft.combat.rules.CombatRules;
import dev.wyverncraft.combat.rules.CombatState;
import dev.wyverncraft.combat.rules.Stamina;
import dev.wyverncraft.combat.rules.Stance;
import dev.wyverncraft.content.Greatswords;
import dev.wyverncraft.damage.Weapons;
import dev.wyverncraft.equipment.Equipment;
import dev.wyverncraft.equipment.HunterSlot;
import dev.wyverncraft.equipment.Place;
import dev.wyverncraft.net.EquipmentChanged;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundContainerSetContentPacket;
import net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket;
import net.minecraft.network.protocol.game.ServerboundPickItemPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.network.protocol.game.ServerboundSetCreativeModeSlotPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

import static net.minecraft.world.InteractionHand.MAIN_HAND;
import static net.minecraft.world.InteractionHand.OFF_HAND;

/** The weapon slot. Whatever happens to it, no greatsword may appear or disappear. */
@GameTestHolder(Wyverncraft.ID)
@PrefixGameTestTemplate(false)
public final class EquipmentGameTests {
    private static final BlockPos PLACE = new BlockPos(4, 2, 2);

    private static TestHunter unarmed(GameTestHelper helper) {
        var hunter = new TestHunter(helper, PLACE);
        hunter.equip(ItemStack.EMPTY);
        hunter.ticks(1);
        hunter.packets();
        return hunter;
    }

    private static int slot(TestHunter hunter) {
        return HunterSlot.in(hunter.player.inventoryMenu, Place.WEAPON).index;
    }

    private static void click(TestHunter hunter, int slot, int button, ClickType type) {
        hunter.player.inventoryMenu.clicked(slot, button, type, hunter.player);
    }

    private static List<ItemEntity> onTheFloor(GameTestHelper helper) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(1), item -> Weapons.isGreatsword(item.getItem()));
    }

    /** Every greatsword of this player, in all the slots, on the cursor and on the floor. */
    private static int swords(GameTestHelper helper, ServerPlayer player) {
        int count = onTheFloor(helper).stream().mapToInt(item -> item.getItem().getCount()).sum();
        for (var slot : player.inventoryMenu.slots) {
            count += Weapons.isGreatsword(slot.getItem()) ? slot.getItem().getCount() : 0;
        }
        var carried = player.inventoryMenu.getCarried();
        return count + (Weapons.isGreatsword(carried) ? carried.getCount() : 0);
    }

    private static ItemStack enchanted(GameTestHelper helper, ItemStack stack, ResourceKey<Enchantment> enchantment) {
        stack.enchant(helper.getLevel().registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(enchantment), 1);
        return stack;
    }

    private static void rightClick(TestHunter hunter, InteractionHand hand) {
        var player = hunter.player;
        player.gameMode.useItem(player, player.level(), player.getItemInHand(hand), hand);
    }

    // Equipping

    @GameTest(template = "room")
    public static void rightClickSwapsHandAndSlot(GameTestHelper helper) {
        for (var mode : List.of(GameType.SURVIVAL, GameType.CREATIVE)) {
            var hunter = unarmed(helper);
            hunter.player.setGameMode(mode);
            var first = EdgeGameTests.worn(Greatswords.EMBER_GREATSWORD, 12);
            var second = Greatswords.KEEN_GREATSWORD.toStack();
            hunter.player.setItemInHand(MAIN_HAND, first.copy());
            rightClick(hunter, MAIN_HAND);
            helper.assertTrue(ItemStack.matches(hunter.weapon(), first), "equipped with its wear");
            helper.assertTrue(hunter.player.getMainHandItem().isEmpty(), "nothing left in the hand");
            hunter.player.setItemInHand(MAIN_HAND, second.copy());
            rightClick(hunter, MAIN_HAND);
            helper.assertTrue(ItemStack.matches(hunter.weapon(), second), "the second one");
            helper.assertTrue(ItemStack.matches(hunter.player.getMainHandItem(), first), "the first one comes back to the hand");
            helper.assertValueEqual(swords(helper, hunter.player), 2, "greatswords, " + mode);
            hunter.player.setItemInHand(OFF_HAND, Greatswords.TIDE_GREATSWORD.toStack());
            rightClick(hunter, OFF_HAND);
            helper.assertTrue(ItemStack.matches(hunter.weapon(), second), "not from the other hand");
            Combat.tryStart(hunter.player, CombatAction.DRAW);
            hunter.ticks(CombatRules.DRAW_TICKS);
            rightClick(hunter, MAIN_HAND);
            helper.assertTrue(ItemStack.matches(hunter.weapon(), second), "not with the weapon out");
            helper.assertValueEqual(hunter.stance(), Stance.DRAWN, "stance");
            hunter.leave();
        }
        helper.succeed();
    }

    @GameTest(template = "room")
    public static void everyClickWorksAsOnArmour(GameTestHelper helper) {
        var hunter = unarmed(helper);
        var player = hunter.player;
        int slot = slot(hunter);
        helper.assertTrue(slot == InventoryMenu.SHIELD_SLOT + 1, "after the slots of the game: " + slot);
        player.getInventory().setItem(9, Greatswords.EMBER_GREATSWORD.toStack());
        player.getInventory().setItem(10, Greatswords.KEEN_GREATSWORD.toStack());
        player.getInventory().setItem(11, new ItemStack(Items.DIRT, 5));
        Runnable kept = () -> helper.assertValueEqual(swords(helper, player), 2, "greatswords");

        click(hunter, 9, 0, ClickType.QUICK_MOVE);
        kept.run();
        helper.assertTrue(hunter.weapon().is(Greatswords.EMBER_GREATSWORD), "shift-click equips");
        click(hunter, 10, 0, ClickType.QUICK_MOVE);
        kept.run();
        helper.assertTrue(hunter.weapon().is(Greatswords.EMBER_GREATSWORD) && player.getInventory().getItem(0).is(Greatswords.KEEN_GREATSWORD),
                "with a full slot, shift-click works as before");
        click(hunter, slot, 0, ClickType.SWAP);
        kept.run();
        helper.assertTrue(hunter.weapon().is(Greatswords.KEEN_GREATSWORD) && player.getInventory().getItem(0).is(Greatswords.EMBER_GREATSWORD), "number key");
        click(hunter, slot, 40, ClickType.SWAP);
        kept.run();
        helper.assertTrue(hunter.weapon().isEmpty() && player.getOffhandItem().is(Greatswords.KEEN_GREATSWORD), "swap key");
        click(hunter, 45, 0, ClickType.PICKUP);
        click(hunter, slot, 1, ClickType.PICKUP);
        kept.run();
        helper.assertTrue(hunter.weapon().is(Greatswords.KEEN_GREATSWORD), "right button");
        click(hunter, slot, 0, ClickType.QUICK_MOVE);
        kept.run();
        helper.assertTrue(hunter.weapon().isEmpty(), "shift-click takes off");

        click(hunter, 11, 0, ClickType.PICKUP);
        click(hunter, slot, 0, ClickType.PICKUP);
        helper.assertTrue(hunter.weapon().isEmpty() && player.inventoryMenu.getCarried().getCount() == 5, "only greatswords");
        click(hunter, 11, 0, ClickType.PICKUP);

        click(hunter, 36, 0, ClickType.PICKUP);
        click(hunter, -999, 0, ClickType.QUICK_CRAFT);
        click(hunter, slot, 1, ClickType.QUICK_CRAFT);
        click(hunter, 20, 1, ClickType.QUICK_CRAFT);
        click(hunter, -999, 2, ClickType.QUICK_CRAFT);
        kept.run();
        helper.assertTrue(player.inventoryMenu.getCarried().isEmpty() ? hunter.weapon().is(Greatswords.EMBER_GREATSWORD) || !player.getInventory().getItem(20).isEmpty()
                : true, "dragging");
        click(hunter, slot, 0, ClickType.PICKUP_ALL);
        click(hunter, slot, 0, ClickType.THROW);
        kept.run();
        helper.assertTrue(hunter.weapon().isEmpty(), "thrown away");
        onTheFloor(helper).forEach(Entity::discard);
        hunter.succeed();
    }

    /** Thousands of clicks of every kind, with the weapon drawn now and then. */
    @GameTest(template = "room")
    public static void noClickMakesOrLosesAWeapon(GameTestHelper helper) {
        var hunter = unarmed(helper);
        var menu = hunter.player.inventoryMenu;
        var random = new Random(7);
        var types = List.of(ClickType.PICKUP, ClickType.PICKUP, ClickType.QUICK_MOVE, ClickType.SWAP, ClickType.PICKUP_ALL, ClickType.THROW, ClickType.QUICK_CRAFT);
        for (int i = 0; i < 4; i++) {
            hunter.player.getInventory().setItem(8 + i, (i % 2 == 0 ? Greatswords.EMBER_GREATSWORD : Greatswords.HUNTERS_GREATSWORD).toStack());
        }
        hunter.player.getInventory().setItem(20, new ItemStack(Items.DIRT, 40));
        int equipped = 0, thrown = 0;
        for (int i = 0; i < 20_000; i++) {
            // One click out of three is on the slot itself, the result of the crafting grid is left alone.
            int slot = random.nextInt(3) == 0 ? slot(hunter) : 1 + random.nextInt(menu.slots.size() - 1);
            var type = types.get(random.nextInt(types.size()));
            switch (type) {
                case QUICK_CRAFT -> {
                    int button = 4 * random.nextInt(2);
                    menu.clicked(-999, button, type, hunter.player);
                    menu.clicked(slot, button + 1, type, hunter.player);
                    menu.clicked(1 + random.nextInt(menu.slots.size() - 1), button + 1, type, hunter.player);
                    menu.clicked(-999, button + 2, type, hunter.player);
                }
                case SWAP -> menu.clicked(slot, random.nextInt(10) == 9 ? 40 : random.nextInt(9), type, hunter.player);
                default -> menu.clicked(random.nextInt(20) == 0 && type == ClickType.PICKUP ? -999 : slot, random.nextInt(2), type, hunter.player);
            }
            if (random.nextInt(50) == 0) Combat.tryStart(hunter.player, CombatAction.DRAW);
            if (random.nextInt(50) == 0) menu.removed(hunter.player);
            if (random.nextInt(20) == 0) hunter.ticks(1);
            if (!hunter.weapon().isEmpty()) equipped++;
            helper.assertValueEqual(swords(helper, hunter.player), 4, "greatswords after click " + i + ", " + type + " on " + slot);
            helper.assertTrue(hunter.weapon().getCount() <= 1 && (hunter.weapon().isEmpty() || Weapons.isGreatsword(hunter.weapon())), "in the slot: " + hunter.weapon());
            for (var item : onTheFloor(helper)) {
                thrown++;
                item.discard();
                hunter.player.getInventory().placeItemBackInInventory(item.getItem());
            }
        }
        helper.assertTrue(equipped > 1000 && thrown > 100, "the clicks must reach the slot: " + equipped + ", " + thrown);
        helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(1)).forEach(Entity::discard);
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void creativePacketsReachTheSlot(GameTestHelper helper) {
        var hunter = unarmed(helper);
        int slot = slot(hunter);
        Consumer<ItemStack> send = stack -> hunter.player.connection.handleSetCreativeModeSlot(new ServerboundSetCreativeModeSlotPacket(slot, stack));
        send.accept(Greatswords.EMBER_GREATSWORD.toStack());
        helper.assertTrue(hunter.weapon().isEmpty(), "not in survival");
        hunter.player.setGameMode(GameType.CREATIVE);
        send.accept(new ItemStack(Items.DIRT));
        send.accept(Greatswords.EMBER_GREATSWORD.toStack(2));
        helper.assertTrue(hunter.weapon().isEmpty(), "one greatsword and nothing else");
        // In and out within one tick, then in again.
        send.accept(Greatswords.EMBER_GREATSWORD.toStack());
        send.accept(ItemStack.EMPTY);
        helper.assertTrue(hunter.weapon().isEmpty(), "taken out");
        send.accept(Greatswords.EMBER_GREATSWORD.toStack());
        helper.assertTrue(hunter.weapon().is(Greatswords.EMBER_GREATSWORD), "put in");
        helper.assertValueEqual(swords(helper, hunter.player), 1, "greatswords");
        Combat.tryStart(hunter.player, CombatAction.DRAW);
        hunter.ticks(CombatRules.DRAW_TICKS);
        send.accept(hunter.weapon().copy());
        helper.assertValueEqual(hunter.stance(), Stance.DRAWN, "stance after the same weapon again");
        send.accept(Greatswords.KEEN_GREATSWORD.toStack());
        helper.assertValueEqual(hunter.stance(), Stance.SHEATHED, "stance after another weapon");
        hunter.player.connection.handleSetCreativeModeSlot(new ServerboundSetCreativeModeSlotPacket(hunter.player.inventoryMenu.slots.size(), Greatswords.EMBER_GREATSWORD.toStack()));
        helper.assertValueEqual(swords(helper, hunter.player), 1, "greatswords after a slot that does not exist");
        hunter.succeed();
    }

    // Keeping and losing it

    @GameTest(template = "room")
    public static void savedWithThePlayer(GameTestHelper helper) {
        var hunter = new TestHunter(helper, PLACE);
        hunter.equip(EdgeGameTests.worn(Greatswords.FROST_GREATSWORD, 31));
        hunter.ticks(1);
        Combat.tryStart(hunter.player, CombatAction.DRAW);
        var saved = hunter.player.saveWithoutId(new CompoundTag());
        var back = unarmed(helper);
        back.player.load(saved);
        helper.assertTrue(ItemStack.matches(back.weapon(), hunter.weapon()), "after a relog: " + back.weapon());
        helper.assertTrue(back.player.inventoryMenu.getSlot(slot(back)).getItem() == back.weapon(), "the menu shows the same one");
        helper.assertValueEqual(back.stance(), Stance.SHEATHED, "stance after a relog");
        hunter.equip(ItemStack.EMPTY);
        helper.assertFalse(hunter.player.saveWithoutId(new CompoundTag()).toString().contains("wyverncraft:equipment"), "nothing saved without a weapon");
        back.leave();
        hunter.succeed();
    }

    private static ServerPlayer respawn(TestHunter hunter, boolean leavingTheEnd) {
        return hunter.player.getServer().getPlayerList().respawn(hunter.player, leavingTheEnd,
                leavingTheEnd ? Entity.RemovalReason.CHANGED_DIMENSION : Entity.RemovalReason.KILLED);
    }

    /** The rule is the same for the whole world: set and set back within the same tick. */
    private static ServerPlayer die(GameTestHelper helper, TestHunter hunter, boolean keepInventory) {
        var rule = helper.getLevel().getGameRules().getRule(GameRules.RULE_KEEPINVENTORY);
        boolean before = rule.get();
        rule.set(keepInventory, null);
        try {
            hunter.player.kill();
            return respawn(hunter, false);
        } finally {
            rule.set(before, null);
        }
    }

    @GameTest(template = "room")
    public static void deathDropsOrKeepsIt(GameTestHelper helper) {
        var seen = new AtomicInteger();
        // What a mod that makes graves would find.
        Consumer<LivingDropsEvent> grave = event -> {
            if (event.getEntity() instanceof ServerPlayer) {
                seen.addAndGet((int) event.getDrops().stream().filter(item -> Weapons.isGreatsword(item.getItem())).count());
            }
        };
        NeoForge.EVENT_BUS.addListener(LivingDropsEvent.class, grave);
        try {
            for (boolean out : new boolean[] {false, true}) {
                for (boolean keep : new boolean[] {false, true}) {
                    String when = (keep ? "kept" : "dropped") + (out ? ", drawn" : ", on the back");
                    var hunter = unarmed(helper);
                    hunter.equip(EdgeGameTests.worn(Greatswords.EMBER_GREATSWORD, 5));
                    if (out) Combat.tryStart(hunter.player, CombatAction.DRAW);
                    hunter.player.getInventory().setItem(3, Greatswords.KEEN_GREATSWORD.toStack());
                    seen.set(0);
                    var player = die(helper, hunter, keep);
                    helper.assertValueEqual(onTheFloor(helper).size(), keep ? 0 : 2, "on the floor, " + when);
                    helper.assertValueEqual(seen.get(), keep ? 0 : 2, "in the drops of the player, " + when);
                    helper.assertValueEqual(swords(helper, player), 2, "greatswords, " + when);
                    helper.assertValueEqual(Weapons.edgeLost(Equipment.weapon(player)), keep ? 5 : 0, "wear, " + when);
                    helper.assertValueEqual(Combat.get(player).stance(), Stance.SHEATHED, "stance, " + when);
                    onTheFloor(helper).forEach(Entity::discard);
                    player.getServer().getPlayerList().remove(player);
                }
            }
        } finally {
            NeoForge.EVENT_BUS.unregister(grave);
        }
        helper.succeed();
    }

    @GameTest(template = "room")
    public static void deathWithTheMenuOpen(GameTestHelper helper) {
        for (boolean late : new boolean[] {false, true}) {
            var hunter = unarmed(helper);
            hunter.player.getInventory().setItem(9, Greatswords.EMBER_GREATSWORD.toStack());
            hunter.player.getInventory().setItem(10, Greatswords.KEEN_GREATSWORD.toStack());
            click(hunter, 9, 0, ClickType.QUICK_MOVE);
            click(hunter, 10, 0, ClickType.PICKUP);
            hunter.player.kill();
            // A click that arrives after the death puts the carried one in the slot of a dead player, where it is lost, as armour is.
            if (late) click(hunter, slot(hunter), 0, ClickType.PICKUP);
            var player = respawn(hunter, false);
            helper.assertValueEqual(swords(helper, player), late ? 1 : 2, "greatswords, late click: " + late);
            onTheFloor(helper).forEach(Entity::discard);
            player.getServer().getPlayerList().remove(player);
        }
        helper.succeed();
    }

    @GameTest(template = "room")
    public static void vanishesLeavesTheEndAndTravels(GameTestHelper helper) {
        var cursed = unarmed(helper);
        cursed.equip(enchanted(helper, Greatswords.EMBER_GREATSWORD.toStack(), Enchantments.VANISHING_CURSE));
        var player = die(helper, cursed, false);
        helper.assertValueEqual(swords(helper, player), 0, "cursed greatswords");
        player.getServer().getPlayerList().remove(player);

        var hunter = unarmed(helper);
        hunter.equip(EdgeGameTests.worn(Greatswords.EMBER_GREATSWORD, 5));
        player = respawn(hunter, true);
        helper.assertValueEqual(Weapons.edgeLost(Equipment.weapon(player)), 5, "wear after the End");
        helper.assertTrue(player.inventoryMenu.getSlot(slot(hunter)).getItem() == Equipment.weapon(player), "the menu shows the same one");
        player.getServer().getPlayerList().remove(player);

        var traveller = unarmed(helper);
        traveller.equip(EdgeGameTests.worn(Greatswords.EMBER_GREATSWORD, 5));
        traveller.ticks(1);
        var nether = helper.getLevel().getServer().getLevel(Level.NETHER);
        helper.assertTrue(nether != null, "there must be somewhere to go");
        traveller.packets();
        traveller.player.teleportTo(nether, 0, 100, 0, 0, 0);
        helper.assertValueEqual(traveller.player.level(), (Level) nether, "level");
        helper.assertValueEqual(Weapons.edgeLost(traveller.weapon()), 5, "wear after the journey");
        int slot = slot(traveller);
        helper.assertTrue(traveller.all(ClientboundContainerSetContentPacket.class).stream().anyMatch(content ->
                content.getContainerId() == 0 && Weapons.isGreatsword(content.getItems().get(slot))), "the new client player must be told");
        traveller.succeed();
    }

    @GameTest(template = "room")
    public static void theClearCommandTakesIt(GameTestHelper helper) {
        var hunter = unarmed(helper);
        hunter.equip(Greatswords.EMBER_GREATSWORD.toStack());
        hunter.player.getInventory().setItem(3, Greatswords.EMBER_GREATSWORD.toStack());
        var inventory = hunter.player.getInventory();
        var crafting = hunter.player.inventoryMenu.getCraftSlots();
        helper.assertValueEqual(inventory.clearOrCountMatchingItems(Weapons::isGreatsword, 0, crafting), 2, "counted");
        helper.assertValueEqual(swords(helper, hunter.player), 2, "counting takes nothing");
        hunter.command("clear @s wyverncraft:ember_greatsword 1");
        helper.assertTrue(!hunter.weapon().isEmpty() && inventory.getItem(3).isEmpty(), "the inventory comes first");
        hunter.command("clear @s dirt");
        helper.assertFalse(hunter.weapon().isEmpty(), "only what is asked for");
        Combat.tryStart(hunter.player, CombatAction.DRAW);
        hunter.command("clear @s");
        helper.assertTrue(hunter.weapon().isEmpty(), "everything");
        helper.assertValueEqual(hunter.stance(), Stance.SHEATHED, "stance");
        hunter.succeed();
    }

    // Weapon out

    @GameTest(template = "room")
    public static void theHotbarIsLocked(GameTestHelper helper) {
        var hunter = TestHunter.drawn(helper, PLACE);
        var player = hunter.player;
        var inventory = player.getInventory();
        inventory.setItem(0, new ItemStack(Items.APPLE, 3));
        inventory.setItem(20, new ItemStack(Items.DIRT));
        inventory.offhand.set(0, new ItemStack(Items.TORCH));
        hunter.all(Object.class);
        player.connection.handleSetCarriedItem(new ServerboundSetCarriedItemPacket(0));
        helper.assertValueEqual(hunter.all(ClientboundSetCarriedItemPacket.class).size(), 0, "answers to the slot already selected");
        player.connection.handleSetCarriedItem(new ServerboundSetCarriedItemPacket(5));
        var answers = hunter.all(ClientboundSetCarriedItemPacket.class);
        helper.assertTrue(answers.size() == 1 && answers.getFirst().getSlot() == 0, "the client gets its slot back");
        for (var action : List.of(Action.SWAP_ITEM_WITH_OFFHAND, Action.DROP_ITEM, Action.DROP_ALL_ITEMS)) {
            player.connection.handlePlayerAction(new ServerboundPlayerActionPacket(action, BlockPos.ZERO, Direction.DOWN));
            helper.assertValueEqual(hunter.all(ClientboundContainerSetContentPacket.class).size(), 1, "corrections after " + action);
        }
        player.connection.handlePickItem(new ServerboundPickItemPacket(20));
        // A command, or another mod.
        inventory.selected = 7;
        hunter.ticks(1);
        answers = hunter.all(ClientboundSetCarriedItemPacket.class);
        helper.assertTrue(answers.size() == 1 && answers.getFirst().getSlot() == 0, "a changed slot is changed back");
        helper.assertValueEqual(inventory.selected, 0, "selected slot");
        helper.assertTrue(inventory.getItem(0).getCount() == 3 && inventory.getItem(20).is(Items.DIRT) && inventory.offhand.getFirst().is(Items.TORCH),
                "nothing moved");
        helper.assertValueEqual(hunter.stance(), Stance.DRAWN, "stance");

        Combat.tryStart(player, CombatAction.SHEATHE);
        hunter.ticks(CombatRules.SHEATHE_TICKS);
        player.connection.handleSetCarriedItem(new ServerboundSetCarriedItemPacket(5));
        helper.assertValueEqual(inventory.selected, 5, "selected slot once sheathed");
        Combat.store(player, CombatRules.knockDown(new CombatState(Stance.SHEATHED, 0, Stamina.FULL, false)));
        player.connection.handleSetCarriedItem(new ServerboundSetCarriedItemPacket(6));
        helper.assertValueEqual(inventory.selected, 6, "selected slot on the ground");
        hunter.succeed();
    }

    /** For the game and the other mods, the main hand holds the weapon, and the item of the hotbar does nothing. */
    @GameTest(template = "room")
    public static void theHandHoldsTheWeapon(GameTestHelper helper) {
        var hunter = unarmed(helper);
        var player = hunter.player;
        var sword = enchanted(helper, new ItemStack(Items.DIAMOND_SWORD), Enchantments.FIRE_ASPECT);
        player.setItemInHand(MAIN_HAND, sword);
        hunter.equip(TestHunter.yellow(Greatswords.HUNTERS_GREATSWORD));
        hunter.ticks(1);
        double bare = player.getAttributeBaseValue(Attributes.ATTACK_DAMAGE);
        helper.assertValueEqual(player.getAttributeValue(Attributes.ATTACK_DAMAGE), bare + 6, "attack damage on the back");
        Combat.tryStart(player, CombatAction.DRAW);
        hunter.ticks(CombatRules.DRAW_TICKS);
        helper.assertTrue(player.getMainHandItem() == hunter.weapon() && player.getWeaponItem() == hunter.weapon(), "in the hand");
        helper.assertValueEqual(player.getAttributeValue(Attributes.ATTACK_DAMAGE), bare, "attack damage of the sword put aside");
        var golem = hunter.golem(4.5, 4.5);
        hunter.asks(CombatAction.SECONDARY);
        hunter.ticks(30);
        helper.assertTrue(golem.getHealth() < 100 && !golem.isOnFire(), "the sword put aside sets nothing on fire");
        helper.assertTrue(golem.getLastDamageSource().getWeaponItem() == hunter.weapon(), "weapon of the blow");
        enchanted(helper, hunter.weapon(), Enchantments.FIRE_ASPECT);
        golem.invulnerableTime = 0;
        hunter.asks(CombatAction.SECONDARY);
        hunter.ticks(30);
        helper.assertTrue(golem.isOnFire(), "the enchantment of the weapon works");
        // Another mod that changes the held item and puts it back.
        var changed = player.getMainHandItem().copy();
        changed.set(Weapons.EDGE_LOST, 3);
        player.setItemInHand(MAIN_HAND, changed);
        helper.assertTrue(hunter.weapon() == changed && player.getInventory().getItem(0) == sword, "back in the slot");
        helper.assertValueEqual(swords(helper, player), 1, "greatswords");
        hunter.ticks(1);
        helper.assertValueEqual(hunter.stance(), Stance.SHEATHED, "stance after the change");
        helper.assertTrue(player.getMainHandItem() == sword, "the sword is back");
        hunter.succeed();
    }

    /** Taking it off would be faster than sheathing. */
    @GameTest(template = "room")
    public static void theWeaponOutStaysInItsSlot(GameTestHelper helper) {
        var hunter = TestHunter.drawn(helper, PLACE);
        var player = hunter.player;
        int slot = slot(hunter);
        player.getInventory().setItem(10, Greatswords.KEEN_GREATSWORD.toStack());
        for (var type : List.of(ClickType.PICKUP, ClickType.QUICK_MOVE, ClickType.SWAP, ClickType.THROW)) {
            click(hunter, slot, 0, type);
            hunter.ticks(1);
            helper.assertTrue(hunter.weapon().is(Greatswords.HUNTERS_GREATSWORD), type + " must not take it");
            helper.assertValueEqual(hunter.stance(), Stance.DRAWN, "stance after " + type);
        }
        click(hunter, 10, 0, ClickType.PICKUP);
        click(hunter, slot, 0, ClickType.PICKUP);
        helper.assertTrue(hunter.weapon().is(Greatswords.HUNTERS_GREATSWORD), "nor replace it");
        click(hunter, 10, 0, ClickType.PICKUP);
        helper.assertValueEqual(swords(helper, player), 2, "greatswords");
        Combat.tryStart(player, CombatAction.SHEATHE);
        hunter.ticks(CombatRules.SHEATHE_TICKS);
        click(hunter, slot, 0, ClickType.QUICK_MOVE);
        helper.assertTrue(hunter.weapon().isEmpty(), "free once on the back");
        hunter.succeed();
    }

    /** Used up by something that only knows the item, not the slot. */
    @GameTest(template = "room")
    public static void aBrokenWeaponIsPutAway(GameTestHelper helper) {
        var hunter = TestHunter.drawn(helper, PLACE);
        hunter.asks(CombatAction.PRIMARY);
        hunter.weapon().shrink(1);
        hunter.ticks(1);
        helper.assertValueEqual(hunter.stance(), Stance.SHEATHED, "stance");
        helper.assertFalse(Equipment.isHotbarLocked(hunter.player), "the hotbar is free again");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void onTheBackEverythingIsAsUsual(GameTestHelper helper) {
        var hunter = new TestHunter(helper, PLACE);
        var player = hunter.player;
        player.setItemInHand(MAIN_HAND, new ItemStack(Items.DIAMOND_SWORD));
        player.setItemInHand(OFF_HAND, new ItemStack(Items.SHIELD));
        hunter.ticks(30);
        var pig = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(4, 2, 3));
        player.attack(pig);
        helper.assertTrue(pig.getHealth() < pig.getMaxHealth(), "vanilla blows land");
        var floor = helper.absolutePos(new BlockPos(4, 1, 4));
        helper.assertFalse(CommonHooks.onLeftClickBlock(player, floor, Direction.UP, Action.START_DESTROY_BLOCK).isCanceled(), "mining");
        rightClick(hunter, OFF_HAND);
        helper.assertTrue(player.isUsingItem(), "the shield");
        Combat.tryStart(player, CombatAction.DRAW);
        helper.assertFalse(CommonHooks.onLeftClickBlock(player, floor, Direction.UP, Action.ABORT_DESTROY_BLOCK).isCanceled(), "giving up on a block");
        helper.assertTrue(CommonHooks.onLeftClickBlock(player, floor, Direction.UP, Action.STOP_DESTROY_BLOCK).isCanceled(), "breaking it");
        pig.discard();
        hunter.succeed();
    }

    /** The slot of the inventory tells the player, except while another menu is open. */
    @GameTest(template = "room")
    public static void theOwnerLearnsItsWearOnce(GameTestHelper helper) {
        var hunter = new TestHunter(helper, PLACE);
        hunter.equip(Greatswords.HUNTERS_GREATSWORD.toStack());
        Combat.tryStart(hunter.player, CombatAction.DRAW);
        hunter.ticks(CombatRules.DRAW_TICKS);
        for (boolean chest : new boolean[] {false, true}) {
            if (chest) {
                hunter.player.openMenu(new SimpleMenuProvider((id, inventory, player) ->
                        ChestMenu.threeRows(id, inventory, new SimpleContainer(27)), Component.empty()));
            }
            var golem = hunter.golem(4.5, 4.5);
            hunter.packets();
            hunter.asks(CombatAction.SECONDARY);
            hunter.ticks(30);
            var told = hunter.payloads(EquipmentChanged.class);
            helper.assertValueEqual(told.size(), chest ? 1 : 0, "packets, chest open: " + chest);
            helper.assertTrue(told.stream().allMatch(message -> message.stack() != hunter.weapon() && ItemStack.matches(message.stack(), hunter.weapon())), "a copy");
            golem.discard();
        }
        hunter.succeed();
    }
}
