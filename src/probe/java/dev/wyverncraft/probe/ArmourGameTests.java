package dev.wyverncraft.probe;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.armour.Armour;
import dev.wyverncraft.armour.rules.ArmourPiece;
import dev.wyverncraft.combat.rules.CombatAction;
import dev.wyverncraft.damage.rules.Element;
import dev.wyverncraft.dummy.SparringDummy;
import dev.wyverncraft.equipment.Equipment;
import dev.wyverncraft.equipment.HunterSlot;
import dev.wyverncraft.equipment.Place;
import dev.wyverncraft.net.EquipmentChanged;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ServerboundSetCreativeModeSlotPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;

/** The slots of the armour and the talisman, and what is worn in them. Skills and bonuses are made up: see the data of the probe. */
@GameTestHolder(Wyverncraft.ID)
@PrefixGameTestTemplate(false)
public final class ArmourGameTests {
    private static final BlockPos PLACE = new BlockPos(4, 2, 2);
    private static final List<Place> PLACES = List.of(Place.HELMET, Place.CHEST, Place.GLOVES, Place.BELT, Place.LEGGINGS);
    private static final String CALM = "probe:calm", ATTACK = "wyverncraft:attack", TESTER = "probe:tester";

    private static TestHunter bare(GameTestHelper helper) {
        var hunter = new TestHunter(helper, PLACE);
        hunter.packets();
        return hunter;
    }

    /** One of each piece, then the talisman of the tests. */
    private static List<ItemStack> all() {
        var all = new ArrayList<>(Wyverncraft.ARMOUR.stream().map(piece -> piece.toStack()).toList());
        all.add(talisman(Map.of(ATTACK, 1)));
        return all;
    }

    private static ItemStack talisman(Map<String, Integer> skills) {
        var stack = new ItemStack(Items.HEART_OF_THE_SEA);
        stack.set(Armour.PIECE, new ArmourPiece(0, Map.of(), skills, Optional.empty()));
        return stack;
    }

    private static ItemStack piece(int index, int defence, Map<Element, Integer> resistances, Map<String, Integer> skills, String set) {
        var stack = Wyverncraft.ARMOUR.get(index).toStack();
        stack.set(Armour.PIECE, new ArmourPiece(defence, resistances, skills, Optional.ofNullable(set)));
        return stack;
    }

    private static void wear(ServerPlayer player, List<ItemStack> stacks) {
        stacks.forEach(stack -> Equipment.of(player).set(Place.of(stack), stack));
    }

    private static int slot(ServerPlayer player, Place place) {
        return HunterSlot.in(player.inventoryMenu, place).index;
    }

    private static void click(ServerPlayer player, int slot, int button, ClickType type) {
        player.inventoryMenu.clicked(slot, button, type, player);
    }

    private static boolean isOurs(ItemStack stack) {
        return Armour.piece(stack) != null;
    }

    private static List<ItemEntity> onTheFloor(GameTestHelper helper) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(1), item -> isOurs(item.getItem()));
    }

    /** Every piece in the slots, on the cursor and on the floor. */
    private static int pieces(GameTestHelper helper, ServerPlayer player) {
        int count = onTheFloor(helper).stream().mapToInt(item -> item.getItem().getCount()).sum();
        for (var slot : player.inventoryMenu.slots) {
            count += isOurs(slot.getItem()) ? slot.getItem().getCount() : 0;
        }
        var carried = player.inventoryMenu.getCarried();
        return count + (isOurs(carried) ? carried.getCount() : 0);
    }

    /** Health lost to this much damage, without the pause that follows a blow. */
    private static float loss(ServerPlayer player, DamageSource source, float damage) {
        player.setHealth(100);
        player.invulnerableTime = 0;
        player.hurt(source, damage);
        return 100 - player.getHealth();
    }

    private static void assertNear(GameTestHelper helper, double expected, double found, String what) {
        helper.assertTrue(Math.abs(expected - found) < 1e-3, what + ": expected " + expected + ", found " + found);
    }

    // Slots

    @GameTest(template = "room")
    public static void everyPieceHasItsSlot(GameTestHelper helper) {
        var hunter = bare(helper);
        var player = hunter.player;
        var all = all();
        helper.assertValueEqual(slot(player, Place.WEAPON), InventoryMenu.SHIELD_SLOT + 1, "the weapon keeps its number");
        for (int i = 0; i < all.size(); i++) {
            Place place = Place.values()[i + 1];
            var stack = all.get(i);
            helper.assertValueEqual(Place.of(stack), place, "place of " + stack);
            var slot = HunterSlot.in(player.inventoryMenu, place);
            helper.assertValueEqual(slot.index, InventoryMenu.SHIELD_SLOT + 2 + i, "number of the slot");
            for (var other : all) {
                helper.assertValueEqual(slot.mayPlace(other), other == stack, other + " in " + place);
            }
            // Shift-click in, shift-click out, right click in.
            player.getInventory().setItem(9, stack.copy());
            click(player, 9, 0, ClickType.QUICK_MOVE);
            helper.assertTrue(ItemStack.matches(Equipment.of(player).get(place), stack), "shift-click equips " + stack);
            click(player, slot.index, 0, ClickType.QUICK_MOVE);
            helper.assertTrue(Equipment.of(player).get(place).isEmpty(), "shift-click takes off " + stack);
            helper.assertValueEqual(pieces(helper, player), 1, "pieces");
            player.getInventory().clearContent();
            player.setItemInHand(InteractionHand.MAIN_HAND, stack.copy());
            player.gameMode.useItem(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND);
            helper.assertTrue(ItemStack.matches(Equipment.of(player).get(place), stack) && player.getMainHandItem().isEmpty(), "right click equips " + stack);
            helper.assertValueEqual(pieces(helper, player), 1, "pieces");
            // By hand, with the cursor.
            click(player, slot.index, 0, ClickType.PICKUP);
            click(player, slot(player, Place.WEAPON), 0, ClickType.PICKUP);
            helper.assertTrue(isOurs(player.inventoryMenu.getCarried()), "not in the slot of the weapon");
            click(player, slot.index, 0, ClickType.PICKUP);
            helper.assertTrue(ItemStack.matches(Equipment.of(player).get(place), stack), "put back " + stack);
            Equipment.of(player).clearContent();
        }
        player.getInventory().setItem(9, new ItemStack(Items.HEART_OF_THE_SEA, 5));
        click(player, 9, 0, ClickType.QUICK_MOVE);
        helper.assertTrue(Equipment.of(player).get(Place.TALISMAN).getCount() == 1 && player.getInventory().getItem(9).getCount() == 4, "one talisman, not a stack");
        hunter.succeed();
    }

    /** The four slots of the game keep working, beside ours. */
    @GameTest(template = "room")
    public static void theArmourOfTheGameIsApart(GameTestHelper helper) {
        var hunter = bare(helper);
        var player = hunter.player;
        wear(player, all());
        player.getInventory().setItem(9, new ItemStack(Items.IRON_HELMET));
        click(player, 9, 0, ClickType.QUICK_MOVE);
        helper.assertTrue(player.getItemBySlot(EquipmentSlot.HEAD).is(Items.IRON_HELMET), "an iron helmet goes to the head");
        helper.assertTrue(Equipment.of(player).get(Place.HELMET).is(Wyverncraft.WAYFARER_HELMET), "ours stays");
        player.getInventory().setItem(9, Wyverncraft.WAYFARER_HELMET.toStack());
        click(player, 9, 0, ClickType.PICKUP);
        click(player, 5, 0, ClickType.PICKUP);
        helper.assertTrue(player.getItemBySlot(EquipmentSlot.HEAD).is(Items.IRON_HELMET), "ours does not fit in the slots of the game");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void noClickMakesOrLosesAPiece(GameTestHelper helper) {
        var hunter = bare(helper);
        var player = hunter.player;
        var menu = player.inventoryMenu;
        var random = new Random(11);
        var types = List.of(ClickType.PICKUP, ClickType.PICKUP, ClickType.QUICK_MOVE, ClickType.SWAP, ClickType.PICKUP_ALL, ClickType.THROW, ClickType.QUICK_CRAFT);
        var all = all();
        for (int i = 0; i < all.size(); i++) {
            player.getInventory().setItem(8 + i, all.get(i).copy());
            player.getInventory().setItem(20 + i, all.get(i).copy());
        }
        int worn = 0;
        for (int i = 0; i < 20_000; i++) {
            // One click out of two is on our slots, the result of the crafting grid is left alone.
            int slot = random.nextInt(2) == 0 ? slot(player, Place.HELMET) + random.nextInt(6) : 1 + random.nextInt(menu.slots.size() - 1);
            var type = types.get(random.nextInt(types.size()));
            switch (type) {
                case QUICK_CRAFT -> {
                    int button = 4 * random.nextInt(2);
                    menu.clicked(-999, button, type, player);
                    menu.clicked(slot, button + 1, type, player);
                    menu.clicked(1 + random.nextInt(menu.slots.size() - 1), button + 1, type, player);
                    menu.clicked(-999, button + 2, type, player);
                }
                case SWAP -> menu.clicked(slot, random.nextInt(10) == 9 ? 40 : random.nextInt(9), type, player);
                default -> menu.clicked(random.nextInt(20) == 0 && type == ClickType.PICKUP ? -999 : slot, random.nextInt(2), type, player);
            }
            if (random.nextInt(50) == 0) menu.removed(player);
            helper.assertValueEqual(pieces(helper, player), 2 * all.size(), "pieces after click " + i + ", " + type + " on " + slot);
            for (Place place : Place.values()) {
                var stack = Equipment.of(player).get(place);
                worn += place == Place.WEAPON || stack.isEmpty() ? 0 : 1;
                helper.assertTrue(stack.isEmpty() || place.accepts(stack) && stack.getCount() == 1, stack + " in " + place);
            }
            for (var item : onTheFloor(helper)) {
                item.discard();
                player.getInventory().placeItemBackInInventory(item.getItem());
            }
        }
        helper.assertTrue(worn > 5000, "the clicks must reach the slots: " + worn);
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void creativePacketsReachEverySlot(GameTestHelper helper) {
        var hunter = bare(helper);
        var player = hunter.player;
        for (var stack : all()) {
            Place place = Place.of(stack);
            var right = new ServerboundSetCreativeModeSlotPacket(slot(player, place), stack.copy());
            player.setGameMode(GameType.SURVIVAL);
            player.connection.handleSetCreativeModeSlot(right);
            helper.assertTrue(Equipment.of(player).get(place).isEmpty(), "not in survival");
            player.setGameMode(GameType.CREATIVE);
            player.connection.handleSetCreativeModeSlot(new ServerboundSetCreativeModeSlotPacket(slot(player, place), new ItemStack(Items.DIRT)));
            helper.assertTrue(Equipment.of(player).get(place).isEmpty(), "only what fits");
            player.connection.handleSetCreativeModeSlot(right);
            helper.assertTrue(ItemStack.matches(Equipment.of(player).get(place), stack), "put in " + place);
        }
        player.connection.handleSetCreativeModeSlot(new ServerboundSetCreativeModeSlotPacket(-1, ItemStack.EMPTY));
        helper.assertValueEqual(pieces(helper, player), 6, "pieces");
        hunter.succeed();
    }

    // Keeping, losing, telling

    @GameTest(template = "room")
    public static void savedWithThePlayer(GameTestHelper helper) {
        var hunter = bare(helper);
        wear(hunter.player, all());
        var saved = hunter.player.saveWithoutId(new CompoundTag());
        var back = bare(helper);
        back.player.load(saved);
        for (var stack : all()) {
            helper.assertTrue(ItemStack.matches(Equipment.of(back.player).get(Place.of(stack)), stack), "after a relog: " + stack);
        }
        helper.assertTrue(!back.weapon().isEmpty(), "the weapon too");
        back.leave();
        hunter.succeed();
    }

    /** What 0.7.1 wrote: only the weapon. */
    @GameTest(template = "room")
    public static void savesOfEarlierVersionsLoad(GameTestHelper helper) {
        var hunter = bare(helper);
        var registries = helper.getLevel().registryAccess();
        var old = new CompoundTag();
        old.put("weapon", Wyverncraft.EMBER_GREATSWORD.toStack().save(registries));
        helper.assertTrue(Equipment.SAVED.write(Equipment.of(hunter.player), registries).getAllKeys().equals(old.getAllKeys()), "the same as without armour now");
        wear(hunter.player, all());
        Equipment.SAVED.read(hunter.player, old, registries);
        helper.assertTrue(hunter.weapon().is(Wyverncraft.EMBER_GREATSWORD), "the weapon");
        helper.assertTrue(PLACES.stream().allMatch(place -> Equipment.of(hunter.player).get(place).isEmpty()), "and nothing else");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void deathDropsOrKeepsAll(GameTestHelper helper) {
        for (boolean keep : new boolean[] {false, true}) {
            var hunter = bare(helper);
            wear(hunter.player, all());
            var rule = helper.getLevel().getGameRules().getRule(GameRules.RULE_KEEPINVENTORY);
            boolean before = rule.get();
            rule.set(keep, null);
            ServerPlayer player;
            try {
                hunter.player.kill();
                player = hunter.player.getServer().getPlayerList().respawn(hunter.player, false, Entity.RemovalReason.KILLED);
            } finally {
                rule.set(before, null);
            }
            helper.assertValueEqual(onTheFloor(helper).size(), keep ? 0 : 6, "on the floor, kept: " + keep);
            helper.assertValueEqual(pieces(helper, player), 6, "pieces, kept: " + keep);
            helper.assertValueEqual(Armour.worn(player).defence(), keep ? 37 : 0, "defence, kept: " + keep);
            helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(1)).forEach(Entity::discard);
            player.getServer().getPlayerList().remove(player);
        }
        helper.succeed();
    }

    @GameTest(template = "room")
    public static void theClearCommandTakesArmour(GameTestHelper helper) {
        var hunter = bare(helper);
        wear(hunter.player, all());
        hunter.command("clear @s wyverncraft:wayfarer_belt");
        helper.assertTrue(Equipment.of(hunter.player).get(Place.BELT).isEmpty(), "the belt");
        helper.assertValueEqual(pieces(helper, hunter.player), 5, "pieces left");
        hunter.command("clear @s");
        helper.assertTrue(Equipment.of(hunter.player).isEmpty(), "everything");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void othersAreToldWhatIsWorn(GameTestHelper helper) {
        var watcher = bare(helper);
        var hunter = bare(helper);
        // One that sees the other player begin to track it, with all that is already worn.
        wear(hunter.player, all());
        watcher.packets();
        Equipment.showTo(watcher.player, hunter.player);
        var shown = watcher.payloads(EquipmentChanged.class);
        helper.assertValueEqual(shown.stream().map(EquipmentChanged::place).toList(), List.of(Place.values()), "shown");
        helper.assertTrue(shown.stream().allMatch(message -> message.playerId() == hunter.player.getId()
                && ItemStack.matches(message.stack(), Equipment.of(hunter.player).get(message.place()))), "the right items");

        // Its own player only needs it while the inventory cannot tell. One change, one message.
        hunter.ticks(1);
        hunter.player.openMenu(new SimpleMenuProvider((id, inventory, player) ->
                ChestMenu.threeRows(id, inventory, new SimpleContainer(27)), Component.empty()));
        hunter.packets();
        Equipment.of(hunter.player).set(Place.GLOVES, ItemStack.EMPTY);
        hunter.ticks(3);
        var told = hunter.payloads(EquipmentChanged.class);
        helper.assertTrue(told.size() == 1 && told.getFirst().place() == Place.GLOVES && told.getFirst().stack().isEmpty(), "one message: " + told);
        watcher.leave();
        hunter.succeed();
    }

    // Protection

    /** One damage of the game takes 5 of the 100 health. */
    @GameTest(template = "room")
    public static void defenceSoftensBlows(GameTestHelper helper) {
        var hunter = bare(helper);
        var player = hunter.player;
        var golem = hunter.golem(4.5, 6.5);
        var blow = player.damageSources().mobAttack(golem);
        assertNear(helper, 55, loss(player, blow, 11), "bare");
        wear(player, all());
        helper.assertValueEqual(Armour.worn(player).defence(), 37, "defence of the whole set");
        assertNear(helper, 37.6068, loss(player, blow, 11), "the whole set");
        assertNear(helper, 37.6068, loss(player, player.damageSources().source(SparringDummy.BLOW, golem), 55), "one of ours, already out of 100");
        assertNear(helper, 20, loss(player, player.damageSources().fall(), 4), "a fall goes around the plates");
        assertNear(helper, 15, loss(player, player.damageSources().starve(), 3), "so does hunger");
        hunter.succeed();
    }

    /** One piece for each part of the body. Ours wins, the one of the game fills the gap. */
    @GameTest(template = "room")
    public static void theArmourOfTheGameFillsTheGaps(GameTestHelper helper) {
        var hunter = bare(helper);
        var player = hunter.player;
        var blow = player.damageSources().mobAttack(hunter.golem(4.5, 6.5));
        wear(player, all());
        var protection = helper.getLevel().registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(Enchantments.PROTECTION);
        var iron = new ItemStack(Items.IRON_HELMET);
        player.setItemSlot(EquipmentSlot.HEAD, iron);
        helper.assertValueEqual(Armour.worn(player).defence(), 37, "never both");
        Equipment.of(player).set(Place.HELMET, ItemStack.EMPTY);
        helper.assertValueEqual(Armour.worn(player).defence(), 34, "2 armour count for 4");
        assertNear(helper, 38.5965, loss(player, blow, 11), "mixed");
        iron.enchant(protection, 4);
        player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 1000, 3));
        assertNear(helper, 38.5965, loss(player, blow, 11), "neither enchantment nor resistance");
        player.removeAllEffects();
        player.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.NETHERITE_BOOTS));
        helper.assertValueEqual(Armour.worn(player).defence(), 34, "our gloves count, not the boots");
        Equipment.of(player).clearContent();
        helper.assertValueEqual(Armour.worn(player).defence(), 4 + 9, "helmet and boots of the game");
        player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.ELYTRA));
        helper.assertValueEqual(Armour.worn(player).defence(), 13, "an elytra protects from nothing");
        // Worn as if the blow were still out of 20: one point, or a quarter of the damage.
        int before = iron.getDamageValue();
        loss(player, blow, 11);
        helper.assertValueEqual(iron.getDamageValue() - before, (int) (55 * 80f / 93 / 4 / 5), "wear");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void resistancesGoBothWays(GameTestHelper helper) {
        var hunter = bare(helper);
        var player = hunter.player;
        var sources = player.damageSources();
        wear(player, all());
        assertNear(helper, 22, loss(player, sources.lava(), 4), "lava with the whole set, FIRE -10");
        wear(player, List.of(piece(0, 0, Map.of(Element.FIRE, 20, Element.ICE, -30), Map.of(), null),
                piece(1, 0, Map.of(Element.FIRE, 8, Element.THUNDER, 11, Element.VOID, -50), Map.of(), null)));
        // The three others still count: FIRE 22, ICE -21, THUNDER 8, VOID -50.
        assertNear(helper, 20 * 0.78, loss(player, sources.onFire(), 4), "burning");
        assertNear(helper, 20 * 0.78, loss(player, sources.lava(), 4), "lava");
        assertNear(helper, 20 * 1.21, loss(player, sources.freeze(), 4), "frost");
        assertNear(helper, 20 * 0.92, loss(player, sources.lightningBolt(), 4), "lightning");
        assertNear(helper, 20 * 1.5, loss(player, sources.source(DamageTypes.DRAGON_BREATH), 4), "the breath of the dragon");
        for (var direct : List.of(sources.wither(), sources.generic(), sources.fellOutOfWorld(), sources.magic(), sources.source(DamageTypes.SONIC_BOOM))) {
            assertNear(helper, 20, loss(player, direct, 4), direct.getMsgId());
        }
        // Half physical, half fire.
        int defence = Armour.worn(player).defence();
        assertNear(helper, 10 * 80f / (80 + defence) + 10 * 0.78, loss(player, sources.source(DamageTypes.FIREBALL), 4), "a mixed blow");
        wear(player, List.of(piece(0, 80, Map.of(Element.FIRE, 100), Map.of(), null)));
        assertNear(helper, 20 * 0.25, loss(player, sources.lava(), 4), "never less than a quarter, and no defence");
        hunter.succeed();
    }

    // Skills and bonuses

    @GameTest(template = "room")
    public static void skillsAddUpAndStop(GameTestHelper helper) {
        var hunter = bare(helper);
        var player = hunter.player;
        wear(player, List.of(piece(1, 0, Map.of(), Map.of(ATTACK, 2), null), talisman(Map.of(ATTACK, 1, CALM, 1, "probe:unknown", 4))));
        helper.assertValueEqual(Armour.worn(player).skills(), Map.of(ATTACK, 3, CALM, 1), "skills");
        for (int i = 0; i < 5; i++) {
            wear(player, List.of(piece(i, 0, Map.of(), Map.of(ATTACK, 2), null)));
        }
        helper.assertValueEqual(Armour.worn(player).level(ATTACK), 7, "never above the highest level");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void setBonusesNeedEnoughPieces(GameTestHelper helper) {
        var hunter = bare(helper);
        var player = hunter.player;
        var expected = List.of(Map.of(), Map.of(CALM, 1), Map.of(CALM, 1), Map.of(CALM, 2, ATTACK, 1), Map.of(CALM, 2, ATTACK, 1));
        for (int i = 0; i < 5; i++) {
            wear(player, List.of(piece(i, 0, Map.of(), Map.of(), TESTER)));
            helper.assertValueEqual(Armour.worn(player).skills(), expected.get(i), "skills with " + (i + 1) + " pieces");
        }
        Equipment.of(player).clearContent();
        wear(player, all().subList(0, 5));
        helper.assertValueEqual(Armour.worn(player).skills(), Map.of(), "the first set gives nothing");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void attackStrengthensTheWeapon(GameTestHelper helper) {
        float[] losses = new float[2];
        for (int i = 0; i < 2; i++) {
            var hunter = TestHunter.drawn(helper, PLACE);
            if (i == 1) {
                wear(hunter.player, List.of(piece(1, 0, Map.of(), Map.of(ATTACK, 5), null)));
            }
            var golem = hunter.golem(4.5, 4.5);
            hunter.asks(CombatAction.SECONDARY);
            hunter.ticks(30);
            losses[i] = golem.getMaxHealth() - golem.getHealth();
            golem.discard();
            hunter.leave();
        }
        helper.assertTrue(losses[0] > 0, "the sweep must land");
        // Rounded to the tenth, like all our damage.
        helper.assertTrue(Math.abs(losses[0] * 1.15 - losses[1]) <= 0.051, losses[0] + " then " + losses[1]);
        helper.succeed();
    }

    // Making it

    @GameTest(template = "room")
    public static void everyPieceCanBeCrafted(GameTestHelper helper) {
        ItemStack L = new ItemStack(Items.LEATHER), I = new ItemStack(Items.IRON_INGOT), S = new ItemStack(Items.STRING), n = ItemStack.EMPTY;
        var grids = List.of(CraftingInput.of(3, 2, List.of(L, I, L, S, n, S)), CraftingInput.of(3, 3, List.of(S, n, S, L, I, L, L, L, L)),
                CraftingInput.of(3, 3, List.of(S, n, S, L, n, L, I, n, I)), CraftingInput.of(3, 2, List.of(S, I, S, L, L, L)),
                CraftingInput.of(3, 3, List.of(L, I, L, S, n, S, L, n, L)));
        for (int i = 0; i < grids.size(); i++) {
            var recipe = helper.getLevel().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, grids.get(i), helper.getLevel());
            helper.assertTrue(recipe.isPresent(), "recipe " + i);
            var made = recipe.get().value().assemble(grids.get(i), helper.getLevel().registryAccess());
            helper.assertTrue(made.is(Wyverncraft.ARMOUR.get(i)) && Place.of(made) == PLACES.get(i), "made: " + made);
            helper.assertTrue(helper.getLevel().getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING).stream()
                    .filter(other -> grids.stream().anyMatch(grid -> other.value().matches(grid, helper.getLevel()))).count() == 5, "no recipe hides another");
        }
        helper.succeed();
    }
}
