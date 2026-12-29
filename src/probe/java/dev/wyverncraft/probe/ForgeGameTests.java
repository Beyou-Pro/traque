package dev.wyverncraft.probe;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.armour.Armour;
import dev.wyverncraft.armour.rules.Reinforcement;
import dev.wyverncraft.armour.rules.SkillFamily;
import dev.wyverncraft.combat.Combat;
import dev.wyverncraft.combat.rules.CombatAction;
import dev.wyverncraft.combat.rules.CombatRules;
import dev.wyverncraft.combat.rules.Stance;
import dev.wyverncraft.content.Greatswords;
import dev.wyverncraft.content.Hammers;
import dev.wyverncraft.content.HunterArmour;
import dev.wyverncraft.content.Jewels;
import dev.wyverncraft.content.Talismans;
import dev.wyverncraft.damage.Weapons;
import dev.wyverncraft.damage.rules.PhysicalType;
import dev.wyverncraft.damage.rules.WeaponStats;
import dev.wyverncraft.dummy.TrainingDummies;
import dev.wyverncraft.equipment.Equipment;
import dev.wyverncraft.equipment.Place;
import dev.wyverncraft.equipment.Rarity;
import dev.wyverncraft.forge.Forge;
import dev.wyverncraft.forge.ForgeAnswer;
import dev.wyverncraft.forge.ForgeMenu;
import dev.wyverncraft.forge.ForgeRecipe;
import dev.wyverncraft.forge.ForgeRequest;
import dev.wyverncraft.forge.ForgeStatus;
import dev.wyverncraft.forge.JewelRequest;
import dev.wyverncraft.forge.WishRequest;
import dev.wyverncraft.forge.Wishlist;
import dev.wyverncraft.forge.WishlistChanged;
import dev.wyverncraft.forge.rules.ForgeOperation;
import dev.wyverncraft.forge.rules.ForgeOutcome;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;

/** The forge, from the click on the block to what is left in the inventory. The other recipes are in the data of the probe. */
@GameTestHolder(Wyverncraft.ID)
@PrefixGameTestTemplate(false)
public final class ForgeGameTests {
    private static final BlockPos PLACE = new BlockPos(4, 2, 2), FORGE = new BlockPos(4, 2, 4);
    private static final int HELD = 36, WEAPON = 40;
    private static final ResourceLocation NO_MATERIAL = BuiltInRegistries.ITEM.getKey(Items.AIR);

    private static ResourceLocation ours(String name) {
        return Wyverncraft.id("forge/" + name);
    }

    private static ResourceLocation probe(String name) {
        return ResourceLocation.fromNamespaceAndPath("probe", name);
    }

    /** In front of a forge that this player just opened. */
    private static TestHunter open(GameTestHelper helper) {
        helper.setBlock(FORGE, Forge.BLOCK.get());
        var hunter = new TestHunter(helper, PLACE);
        use(helper, hunter.player);
        helper.assertTrue(hunter.player.containerMenu instanceof ForgeMenu, "the forge must open");
        return hunter;
    }

    private static void use(GameTestHelper helper, ServerPlayer player) {
        var pos = helper.absolutePos(FORGE);
        player.gameMode.useItemOn(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.NORTH, pos, false));
    }

    private static ForgeMenu menu(ServerPlayer player) {
        return (ForgeMenu) player.containerMenu;
    }

    private static ForgeOutcome answer(TestHunter hunter) {
        var answers = hunter.payloads(ForgeAnswer.class);
        return answers.size() == 1 && answers.getFirst().next() == menu(hunter.player).next() ? answers.getFirst().outcome() : null;
    }

    private static ForgeOutcome asks(TestHunter hunter, ResourceLocation recipe, int target, Item material) {
        var menu = menu(hunter.player);
        hunter.packets();
        ForgeMenu.answer(hunter.player, new ForgeRequest(menu.containerId, menu.next(), recipe, target, BuiltInRegistries.ITEM.getKey(material)));
        return answer(hunter);
    }

    private static ForgeOutcome asks(TestHunter hunter, String recipe) {
        return asks(hunter, ours(recipe), -1, Items.AIR);
    }

    private static ForgeOutcome sets(TestHunter hunter, int target, int socket, int jewel) {
        var menu = menu(hunter.player);
        hunter.packets();
        ForgeMenu.answer(hunter.player, new JewelRequest(menu.containerId, menu.next(), target, socket, jewel));
        return answer(hunter);
    }

    private static void hold(ServerPlayer player, ItemStack... stacks) {
        player.getInventory().items.clear();
        for (int i = 0; i < stacks.length; i++) {
            player.getInventory().setItem(i, stacks[i]);
        }
    }

    private static List<ItemStack> inventory(ServerPlayer player) {
        return player.getInventory().items.stream().map(ItemStack::copy).toList();
    }

    private static void assertSame(GameTestHelper helper, ServerPlayer player, List<ItemStack> before, String when) {
        helper.assertTrue(ItemStack.listMatches(before, inventory(player)), "nothing must move " + when + ": " + inventory(player));
    }

    /** What is in the inventory, by name. */
    private static Map<String, Integer> content(ServerPlayer player) {
        var content = new TreeMap<String, Integer>();
        player.getInventory().items.stream().filter(stack -> !stack.isEmpty())
                .forEach(stack -> content.merge(BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath(), stack.getCount(), Integer::sum));
        return content;
    }

    private static List<RecipeHolder<ForgeRecipe>> shipped(GameTestHelper helper) {
        return helper.getLevel().getRecipeManager().getAllRecipesFor(Forge.RECIPES.get()).stream()
                .filter(recipe -> recipe.id().getNamespace().equals(Wyverncraft.ID)).toList();
    }

    private static ItemStack[] price(ForgeRecipe recipe) {
        return recipe.ingredients().stream().map(cost -> cost.ingredient().getItems()[0].copyWithCount(cost.count())).toArray(ItemStack[]::new);
    }

    // Getting there

    @GameTest(template = "room")
    public static void theForgeAndTheDummiesAreCrafted(GameTestHelper helper) {
        ItemStack stone = new ItemStack(Items.STONE), iron = new ItemStack(Items.IRON_INGOT), n = ItemStack.EMPTY;
        ItemStack hay = new ItemStack(Items.HAY_BLOCK), stick = new ItemStack(Items.STICK);
        var grids = Map.of(CraftingInput.of(3, 2, List.of(stone, iron, stone, new ItemStack(Items.COAL), stone, iron)), Forge.ITEM.get(),
                CraftingInput.of(3, 3, List.of(n, hay, n, stick, hay, stick, n, stick, n)), TrainingDummies.ITEM.get(),
                CraftingInput.of(2, 2, List.of(TrainingDummies.ITEM.toStack(), iron, iron, new ItemStack(Items.REDSTONE))), TrainingDummies.SPARRING_ITEM.get());
        grids.forEach((grid, made) -> {
            var recipe = helper.getLevel().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, grid, helper.getLevel());
            helper.assertTrue(recipe.isPresent() && recipe.get().value().assemble(grid, helper.getLevel().registryAccess()).is(made), "recipe of " + made);
        });
        // The armour is only made at the forge.
        var table = helper.getLevel().getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING).stream()
                .map(recipe -> recipe.value().getResultItem(helper.getLevel().registryAccess())).toList();
        helper.assertTrue(HunterArmour.ARMOUR.stream().noneMatch(piece -> table.stream().anyMatch(made -> made.is(piece))), "no armour at the crafting table");
        helper.succeed();
    }

    /** With exactly the price, and nothing left of it. */
    @GameTest(template = "room")
    public static void everyRecipeWorks(GameTestHelper helper) {
        var hunter = open(helper);
        var player = hunter.player;
        var made = new ArrayList<Item>();
        for (var recipe : shipped(helper)) {
            var value = recipe.value();
            var held = new ArrayList<>(List.of(price(value)));
            int target = -1;
            if (value.base().isPresent()) {
                target = held.size();
                held.add(value.base().get().getItems()[0].copy());
            }
            if (value.operation() == ForgeOperation.REINFORCE) {
                held.add(new ItemStack(Items.IRON_INGOT, 2));
            }
            hold(player, held.toArray(ItemStack[]::new));
            helper.assertValueEqual(asks(hunter, recipe.id(), target, Items.IRON_INGOT), ForgeOutcome.DONE, "outcome of " + recipe.id());
            var expected = value.operation() == ForgeOperation.REINFORCE ? value.icon() : value.result();
            helper.assertValueEqual(content(player), Map.of(BuiltInRegistries.ITEM.getKey(expected.getItem()).getPath(), expected.getCount()), "after " + recipe.id());
            made.add(expected.getItem());
        }
        for (var items : List.of(Greatswords.GREATSWORDS, Hammers.HAMMERS, HunterArmour.ARMOUR.subList(0, 5), HunterArmour.TRADE_ARMOUR, HunterArmour.CORVALITH_ARMOUR,
                HunterArmour.BLOODCLAW_ARMOUR, HunterArmour.GALEVOLT_ARMOUR, Talismans.TALISMANS, Jewels.JEWELS)) {
            items.forEach(item -> helper.assertTrue(made.contains(item.get()), "no recipe makes " + item));
        }
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void theFirstArmourCostsWhatTheGuideSays(GameTestHelper helper) {
        var hunter = open(helper);
        var player = hunter.player;
        hold(player, new ItemStack(Items.LEATHER, 16), new ItemStack(Items.IRON_INGOT, 6), new ItemStack(Items.STRING, 10));
        var left = Map.of("helmet", "14 5 8", "chestplate", "9 4 6", "boots", "7 2 4", "belt", "4 1 2", "leggings", "0 0 0");
        for (var piece : List.of("helmet", "chestplate", "boots", "belt", "leggings")) {
            helper.assertValueEqual(asks(hunter, "wayfarer_" + piece), ForgeOutcome.DONE, piece);
            var content = content(player);
            helper.assertValueEqual(content.getOrDefault("leather", 0) + " " + content.getOrDefault("iron_ingot", 0) + " " + content.getOrDefault("string", 0),
                    left.get(piece), "leather, iron and string left after the " + piece);
            helper.assertValueEqual(content.get("wayfarer_" + piece), 1, piece);
        }
        hunter.succeed();
    }

    /** With the weapon out like a chest, and gone with the block or too far from it. */
    @GameTest(template = "room")
    public static void theMenuFollowsTheBlock(GameTestHelper helper) {
        helper.setBlock(FORGE, Forge.BLOCK.get());
        var hunter = new TestHunter(helper, PLACE);
        var player = hunter.player;
        Combat.tryStart(player, CombatAction.DRAW);
        hunter.ticks(CombatRules.DRAW_TICKS);
        use(helper, player);
        helper.assertTrue(player.containerMenu instanceof ForgeMenu, "opens with the weapon out");
        helper.assertValueEqual(hunter.stance(), Stance.DRAWN, "stance");
        hold(player, new ItemStack(Items.LEATHER, 20), new ItemStack(Items.IRON_INGOT, 20), new ItemStack(Items.STRING, 20));
        var before = inventory(player);
        var menu = menu(player);
        var request = new ForgeRequest(menu.containerId, 0, ours("wayfarer_belt"), -1, NO_MATERIAL);
        var feet = player.position();
        player.setPos(feet.add(0, 0, -20));
        ForgeMenu.answer(player, request);
        assertSame(helper, player, before, "from too far");
        player.setPos(feet);
        helper.setBlock(FORGE, Blocks.AIR);
        ForgeMenu.answer(player, request);
        assertSame(helper, player, before, "without the block");
        player.tick();
        helper.assertTrue(player.containerMenu == player.inventoryMenu, "closed by the server");
        ForgeMenu.answer(player, request);
        assertSame(helper, player, before, "with the menu closed");
        helper.setBlock(FORGE, Forge.BLOCK.get());
        use(helper, player);
        ForgeMenu.answer(player, request);
        assertSame(helper, player, before, "for the menu that was closed");
        helper.assertValueEqual(asks(hunter, "wayfarer_belt"), ForgeOutcome.DONE, "in the new one");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void twoPlayersAtOneForge(GameTestHelper helper) {
        var one = open(helper);
        var two = new TestHunter(helper, PLACE.east());
        use(helper, two.player);
        hold(one.player, new ItemStack(Items.LEATHER, 1), new ItemStack(Items.IRON_INGOT, 1), new ItemStack(Items.STRING, 2));
        hold(two.player, new ItemStack(Items.LEATHER, 2), new ItemStack(Items.IRON_INGOT, 1), new ItemStack(Items.STRING, 2));
        helper.assertValueEqual(asks(one, "wayfarer_helmet"), ForgeOutcome.MISSING, "one leather is missing");
        helper.assertValueEqual(asks(two, "wayfarer_helmet"), ForgeOutcome.DONE, "the other one has all of it");
        helper.assertValueEqual(content(one.player), Map.of("leather", 1, "iron_ingot", 1, "string", 2), "inventory of the first");
        helper.assertValueEqual(content(two.player), Map.of("wayfarer_helmet", 1), "inventory of the second");
        two.leave();
        one.succeed();
    }

    // Orders that must change nothing

    @GameTest(template = "room")
    public static void refusedOrdersTakeNothing(GameTestHelper helper) {
        var hunter = open(helper);
        var player = hunter.player;
        hold(player, new ItemStack(Items.LEATHER, 1), new ItemStack(Items.IRON_INGOT, 64), new ItemStack(Items.STRING, 64), new ItemStack(Items.DIRT, 5));
        var before = inventory(player);
        var expected = new TreeMap<>(Map.of(ours("wayfarer_helmet"), ForgeOutcome.MISSING, ours("nothing"), ForgeOutcome.UNKNOWN,
                Wyverncraft.id("forge"), ForgeOutcome.UNKNOWN, probe("locked"), ForgeOutcome.LOCKED, ours("ember_greatsword"), ForgeOutcome.NO_TARGET));
        for (var order : expected.entrySet()) {
            for (int target : new int[] {-1, 0, 5, 44, Integer.MIN_VALUE, Integer.MAX_VALUE}) {
                helper.assertValueEqual(asks(hunter, order.getKey(), target, Items.IRON_INGOT), order.getValue(), order.getKey() + " on " + target);
            }
            assertSame(helper, player, before, "for " + order.getKey());
        }
        player.getInventory().setItem(20, HunterArmour.WAYFARER_HELMET.toStack());
        before = inventory(player);
        for (var material : List.of(Items.AIR, Items.DIRT, Items.LEATHER, Items.DIAMOND)) {
            helper.assertValueEqual(asks(hunter, ours("reinforce_wayfarer_helmet"), 20, material), ForgeOutcome.MISSING, "paid with " + material);
        }
        helper.assertValueEqual(asks(hunter, ours("reinforce_wayfarer_belt"), 20, Items.IRON_INGOT), ForgeOutcome.NO_TARGET, "the recipe of another piece");
        for (int[] order : new int[][] {{20, 1, 1}, {20, -1, 1}, {-5, 0, 1}, {99, 0, 1}, {20, 0, 99}, {20, 0, -7}, {20, 0, JewelRequest.REMOVE}}) {
            helper.assertValueEqual(sets(hunter, order[0], order[1], order[2]), ForgeOutcome.UNKNOWN, "jewel " + Arrays.toString(order));
        }
        assertSame(helper, player, before, "for wrong slots");
        player.setGameMode(GameType.SPECTATOR);
        ForgeMenu.answer(player, new ForgeRequest(menu(player).containerId, menu(player).next(), ours("reinforce_wayfarer_helmet"), 20,
                BuiltInRegistries.ITEM.getKey(Items.IRON_INGOT)));
        assertSame(helper, player, before, "for a spectator");
        hunter.succeed();
    }

    /** The same packet twice, an older one, one from the future: only the one that is expected counts. */
    @GameTest(template = "room")
    public static void anOrderIsCarriedOutOnce(GameTestHelper helper) {
        var hunter = open(helper);
        var player = hunter.player;
        hold(player, new ItemStack(Items.LEATHER, 64), new ItemStack(Items.IRON_INGOT, 64), new ItemStack(Items.STRING, 64));
        int id = menu(player).containerId;
        hunter.packets();
        for (int number : new int[] {0, 0, 0, 5, -1, 2}) {
            ForgeMenu.answer(player, new ForgeRequest(id, number, ours("wayfarer_belt"), -1, NO_MATERIAL));
        }
        ForgeMenu.answer(player, new ForgeRequest(id + 1, 1, ours("wayfarer_belt"), -1, NO_MATERIAL));
        helper.assertValueEqual(hunter.payloads(ForgeAnswer.class).size(), 1, "answers");
        helper.assertValueEqual(content(player), Map.of("leather", 61, "iron_ingot", 63, "string", 62, "wayfarer_belt", 1), "paid once");
        player.getInventory().setItem(10, TestHunter.jewel("constitution", 3));
        int belt = player.getInventory().findSlotMatchingItem(HunterArmour.WAYFARER_BELT.toStack());
        var set = new JewelRequest(id, 1, belt, 0, 10);
        ForgeMenu.answer(player, set);
        ForgeMenu.answer(player, set);
        helper.assertValueEqual(player.getInventory().getItem(10).getCount(), 2, "jewels left");
        var out = new JewelRequest(id, 2, belt, 0, JewelRequest.REMOVE);
        ForgeMenu.answer(player, out);
        ForgeMenu.answer(player, out);
        helper.assertValueEqual(content(player).get("constitution_jewel"), 3, "jewels after taking it back twice");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void aFullInventoryStopsTheForge(GameTestHelper helper) {
        for (var mode : List.of(GameType.SURVIVAL, GameType.CREATIVE)) {
            var hunter = open(helper);
            var player = hunter.player;
            player.setGameMode(mode);
            for (int i = 0; i < HELD; i++) {
                player.getInventory().setItem(i, new ItemStack(Items.DIRT, 64));
            }
            player.getInventory().setItem(3, new ItemStack(Items.LEATHER, 3));
            player.getInventory().setItem(4, new ItemStack(Items.IRON_INGOT, 2));
            player.getInventory().setItem(5, new ItemStack(Items.STRING, 3));
            var before = inventory(player);
            helper.assertValueEqual(asks(hunter, "wayfarer_helmet"), ForgeOutcome.FULL, "without a free slot");
            assertSame(helper, player, before, "in a full inventory");
            // The price itself makes room here.
            player.getInventory().setItem(3, new ItemStack(Items.LEATHER, 2));
            helper.assertValueEqual(asks(hunter, "wayfarer_helmet"), ForgeOutcome.DONE, "once the leather leaves its slot");
            helper.assertTrue(player.getInventory().getItem(3).is(HunterArmour.WAYFARER_HELMET), "in its place");
            // A jewel has nowhere to go either.
            player.getInventory().setItem(3, jewelled(HunterArmour.WAYFARER_BELT.toStack(), TestHunter.jewel("stamina")));
            before = inventory(player);
            helper.assertValueEqual(sets(hunter, 3, 0, JewelRequest.REMOVE), ForgeOutcome.FULL, "taking a jewel out");
            assertSame(helper, player, before, "with the jewel in place");
            player.getInventory().setItem(7, TestHunter.jewel("stamina", 63));
            helper.assertValueEqual(sets(hunter, 3, 0, JewelRequest.REMOVE), ForgeOutcome.DONE, "on a stack that has room");
            helper.assertValueEqual(player.getInventory().getItem(7).getCount(), 64, "jewels");
            hunter.leave();
        }
        helper.succeed();
    }

    private static ItemStack jewelled(ItemStack stack, ItemStack... jewels) {
        stack.set(Armour.JEWELS, ItemContainerContents.fromItems(Arrays.asList(jewels)));
        return stack;
    }

    // Prices

    /** 3 of any planks and 4 of oak. */
    @GameTest(template = "room")
    public static void onePlankPaysOnce(GameTestHelper helper) {
        var hunter = open(helper);
        var player = hunter.player;
        hold(player, new ItemStack(Items.OAK_PLANKS, 6));
        helper.assertValueEqual(asks(hunter, probe("ambiguous"), -1, Items.AIR), ForgeOutcome.MISSING, "6 of oak");
        hold(player, new ItemStack(Items.OAK_PLANKS, 3), new ItemStack(Items.BIRCH_PLANKS, 60));
        helper.assertValueEqual(asks(hunter, probe("ambiguous"), -1, Items.AIR), ForgeOutcome.MISSING, "3 of oak and much birch");
        hold(player, new ItemStack(Items.OAK_PLANKS, 4), new ItemStack(Items.BIRCH_PLANKS, 3));
        helper.assertValueEqual(asks(hunter, probe("ambiguous"), -1, Items.AIR), ForgeOutcome.DONE, "the birch pays for the first line");
        helper.assertValueEqual(content(player), Map.of("chest", 2), "made");
        hold(player, new ItemStack(Items.OAK_PLANKS, 5), new ItemStack(Items.SPRUCE_PLANKS, 1), new ItemStack(Items.OAK_PLANKS, 9));
        helper.assertValueEqual(asks(hunter, probe("ambiguous"), -1, Items.AIR), ForgeOutcome.DONE, "from several stacks");
        helper.assertValueEqual(content(player).values().stream().mapToInt(Integer::intValue).sum(), 15 - 7 + 2, "seven were taken");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void aLockIsShownThenOpens(GameTestHelper helper) {
        var hunter = open(helper);
        var player = hunter.player;
        hold(player, new ItemStack(Items.DIRT));
        player.closeContainer();
        hunter.packets();
        use(helper, player);
        var status = hunter.payloads(ForgeStatus.class).getLast();
        helper.assertValueEqual(status.locked().keySet(), Set.of(probe("locked")), "locked");
        helper.assertTrue(!status.locked().get(probe("locked")).getString().isEmpty(), "with a name");
        hunter.command("advancement grant @s only minecraft:story/enter_the_end");
        player.containerMenu.broadcastChanges();
        helper.assertTrue(hunter.payloads(ForgeStatus.class).getLast().locked().isEmpty(), "told that it is open");
        helper.assertValueEqual(asks(hunter, probe("locked"), -1, Items.AIR), ForgeOutcome.DONE, "made");
        hunter.succeed();
    }

    /** Only something that can change them: looking at every recipe on each tick would cost more with each addon. */
    @GameTest(template = "room")
    public static void theLocksAreLookedAtWhenSomethingChanged(GameTestHelper helper) {
        var hunter = open(helper);
        var player = hunter.player;
        var told = new ArrayList<Set<ResourceLocation>>();
        Runnable tick = () -> {
            player.containerMenu.broadcastChanges();
            hunter.payloads(ForgeStatus.class).forEach(status -> told.add(status.locked().keySet()));
            hunter.packets();
        };
        var locked = Set.of(probe("locked"));
        hunter.command("advancement grant @s only minecraft:story/enter_the_end");
        tick.run();
        hunter.command("advancement revoke @s only minecraft:story/enter_the_end");
        tick.run();
        helper.assertValueEqual(told.getLast(), locked, "locked again");
        int before = told.size();
        // Behind the back of the game, which never does so: it shows when the locks are looked at.
        var progress = player.getAdvancements().getOrStartProgress(player.server.getAdvancements().get(ResourceLocation.withDefaultNamespace("story/enter_the_end")));
        progress.getRemainingCriteria().forEach(progress::grantProgress);
        tick.run();
        helper.assertValueEqual(told.size(), before, "nothing is looked at while nothing happens");
        NeoForge.EVENT_BUS.post(new OnDatapackSyncEvent(player.server.getPlayerList(), player));
        tick.run();
        helper.assertValueEqual(told.getLast(), Set.<ResourceLocation>of(), "after the data were read again");
        hunter.succeed();
    }

    // Changing an item

    private static ItemStack marked(ItemStack stack) {
        stack.set(DataComponents.CUSTOM_NAME, Component.literal("Mine"));
        return stack;
    }

    @GameTest(template = "room")
    public static void reinforcingOneLevelAtATime(GameTestHelper helper) {
        var hunter = open(helper);
        var player = hunter.player;
        var belt = jewelled(marked(HunterArmour.WAYFARER_BELT.toStack()), TestHunter.jewel("constitution"));
        hold(player, belt, new ItemStack(Items.IRON_INGOT, 64), new ItemStack(Items.DIAMOND, 5), HunterArmour.WAYFARER_BELT.toStack());
        var recipe = ours("reinforce_wayfarer_belt");
        helper.assertValueEqual(asks(hunter, recipe, 0, Items.IRON_INGOT), ForgeOutcome.DONE, "first level");
        helper.assertValueEqual(player.getInventory().getItem(1).getCount(), 62, "10 points are 2 iron");
        helper.assertValueEqual(Armour.piece(player.getInventory().getItem(0)).defence(), 7, "defence");
        // Twice 20 points of diamond for 20, then nothing more than what is left to buy.
        helper.assertValueEqual(asks(hunter, recipe, 0, Items.DIAMOND), ForgeOutcome.DONE, "second level");
        helper.assertValueEqual(player.getInventory().getItem(2).getCount(), 4, "one diamond");
        helper.assertValueEqual(asks(hunter, recipe, 0, Items.DIAMOND), ForgeOutcome.DONE, "third level");
        helper.assertValueEqual(player.getInventory().getItem(2).getCount(), 2, "two diamonds for 30 points");
        var done = player.getInventory().getItem(0);
        helper.assertValueEqual(done.get(Armour.REINFORCED), new Reinforcement.State(3, 0), "nothing left to keep points for");
        helper.assertValueEqual(Armour.piece(done).defence(), 9, "defence at the highest level");
        helper.assertValueEqual(done.getHoverName().getString(), "Mine", "name");
        helper.assertValueEqual(Rarity.of(done), 1, "reinforcing does not change the rarity");
        helper.assertTrue(Armour.jewels(done).getFirst().is(TestHunter.jewel("constitution").getItem()), "jewel");
        var before = inventory(player);
        helper.assertValueEqual(asks(hunter, recipe, 0, Items.IRON_INGOT), ForgeOutcome.AT_HIGHEST, "a fourth level");
        assertSame(helper, player, before, "at the highest level");
        helper.assertTrue(!before.get(3).has(Armour.REINFORCED), "the other belt was never touched");
        // What a diamond gives too much is kept, and pays for a part of the next level.
        hold(player, HunterArmour.WAYFARER_GLOVES.toStack(), new ItemStack(Items.DIAMOND), new ItemStack(Items.LEATHER, 64));
        asks(hunter, ours("reinforce_wayfarer_boots"), 0, Items.DIAMOND);
        helper.assertValueEqual(player.getInventory().getItem(0).get(Armour.REINFORCED), new Reinforcement.State(1, 10), "gloves, 20 points for 10");
        asks(hunter, ours("reinforce_wayfarer_boots"), 0, Items.LEATHER);
        helper.assertValueEqual(player.getInventory().getItem(2).getCount(), 59, "10 points are 5 leather");
        helper.assertValueEqual(player.getInventory().getItem(0).get(Armour.REINFORCED), new Reinforcement.State(2, 0), "gloves");
        hunter.succeed();
    }

    /** Weapons, armour and talismans, and nothing else. */
    @GameTest(template = "room")
    public static void everyPieceOfEquipmentHasARarity(GameTestHelper helper) {
        for (var equipment : List.of(Greatswords.GREATSWORDS, Hammers.HAMMERS, HunterArmour.ARMOUR, Talismans.TALISMANS)) for (var item : equipment) {
            int rarity = Rarity.of(item.toStack());
            helper.assertTrue(rarity >= 1 && rarity <= Rarity.HIGHEST, item.getId() + ": R" + rarity);
        }
        var trades = Map.of("edge_surveyor", 1, "flood_warden", 2, "ember_tiler", 2, "spore_watcher", 3);
        for (var piece : HunterArmour.TRADE_ARMOUR) {
            String name = piece.getId().getPath();
            helper.assertValueEqual(Rarity.of(piece.toStack()), trades.get(name.substring(0, name.lastIndexOf('_'))), name);
        }
        for (var jewel : Jewels.JEWELS) helper.assertValueEqual(Rarity.of(jewel.toStack()), 0, "jewel " + jewel.getId());
        helper.assertValueEqual(Rarity.of(new ItemStack(Items.DIAMOND_SWORD)), 0, "an item of the game");
        helper.succeed();
    }

    /** A new blade for the same weapon: what is its own stays. */
    @GameTest(template = "room")
    public static void aWeaponBecomesAnother(GameTestHelper helper) {
        var hunter = open(helper);
        var player = hunter.player;
        var sword = jewelled(marked(Greatswords.HUNTERS_GREATSWORD.toStack()), TestHunter.jewel("keen_eye"));
        sword.set(Weapons.EDGE_LOST, 40);
        // As a command could write it: the nature of the item is that of its kind.
        sword.set(Weapons.STATS, new WeaponStats(999, PhysicalType.PIERCING, Optional.empty(), 0));
        sword.set(Armour.RARITY, 9);
        hunter.equip(sword.copy());
        var recipe = helper.getLevel().getRecipeManager().byKey(ours("ember_greatsword")).orElseThrow();
        hold(player, price((ForgeRecipe) recipe.value()));
        helper.assertValueEqual(asks(hunter, recipe.id(), WEAPON, Items.AIR), ForgeOutcome.DONE, "on the weapon in its slot");
        var made = hunter.weapon();
        helper.assertTrue(made.is(Greatswords.EMBER_GREATSWORD), "made: " + made);
        helper.assertValueEqual(Weapons.stats(made), Weapons.stats(Greatswords.EMBER_GREATSWORD.toStack()), "stats");
        helper.assertValueEqual(Rarity.of(made), 2, "the rarity of the result");
        helper.assertValueEqual(Weapons.edgeLost(made), 0, "the recipe gives a new edge");
        helper.assertTrue(made.getHoverName().getString().equals("Mine") && Armour.jewels(made).getFirst().is(TestHunter.jewel("keen_eye").getItem()), "name and jewel");
        helper.assertValueEqual(content(player), Map.of(), "all paid");
        // What the result cannot hold would be lost.
        hold(player, sword, new ItemStack(Items.DIRT, 5));
        var before = inventory(player);
        helper.assertValueEqual(asks(hunter, probe("without_sockets"), 0, Items.AIR), ForgeOutcome.JEWELS, "a result without socket");
        assertSame(helper, player, before, "with a jewel in place");
        helper.assertValueEqual(sets(hunter, 0, 0, JewelRequest.REMOVE), ForgeOutcome.DONE, "the jewel comes out");
        helper.assertValueEqual(asks(hunter, probe("without_sockets"), 0, Items.AIR), ForgeOutcome.DONE, "without the jewel");
        helper.assertValueEqual(content(player), Map.of("iron_sword", 1, "keen_eye_jewel", 1, "dirt", 4), "inventory");
        // An iron sword does not go in the slot of the weapon.
        hunter.equip(Greatswords.HUNTERS_GREATSWORD.toStack());
        helper.assertValueEqual(asks(hunter, probe("without_sockets"), WEAPON, Items.AIR), ForgeOutcome.NO_TARGET, "worn");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void theTalismanKeepsItsPlace(GameTestHelper helper) {
        var hunter = open(helper);
        var player = hunter.player;
        hold(player, new ItemStack(Items.STRING, 2), new ItemStack(Items.GOLD_INGOT, 4), new ItemStack(Items.LEATHER), new ItemStack(Items.AMETHYST_SHARD, 4));
        helper.assertValueEqual(asks(hunter, "hunters_talisman"), ForgeOutcome.DONE, "forged");
        int slot = player.getInventory().findSlotMatchingItem(Talismans.HUNTERS_TALISMAN.toStack());
        Equipment.of(player).set(Place.TALISMAN, player.getInventory().removeItemNoUpdate(slot));
        helper.assertValueEqual(Armour.worn(player).level(SkillGameTests.CONSTITUTION), 1, "constitution");
        helper.assertValueEqual(asks(hunter, ours("hunters_talisman_ii"), WEAPON + Place.TALISMAN.ordinal(), Items.AIR), ForgeOutcome.DONE, "improved");
        helper.assertValueEqual(Armour.worn(player).level(SkillGameTests.CONSTITUTION), 2, "constitution of the second one");
        helper.assertValueEqual(content(player), Map.of(), "all paid");
        hunter.succeed();
    }

    // Jewels

    @GameTest(template = "room")
    public static void jewelsGoInAndOut(GameTestHelper helper) {
        var hunter = open(helper);
        var player = hunter.player;
        hold(player, Greatswords.HUNTERS_GREATSWORD.toStack(), TestHunter.jewel("keen_eye", 2), TestHunter.jewel("stamina"),
                SkillGameTests.jewel(SkillFamily.WEAPON, 2, SkillGameTests.KEEN_EYE, 3), new ItemStack(Items.DIRT));
        var before = inventory(player);
        for (int wrong : new int[] {2, 3, 4, 20}) {
            helper.assertValueEqual(sets(hunter, 0, 0, wrong), ForgeOutcome.SOCKET, "the item of slot " + wrong);
        }
        helper.assertValueEqual(sets(hunter, 0, 2, 1), ForgeOutcome.UNKNOWN, "a socket that does not exist");
        assertSame(helper, player, before, "for a jewel that does not fit");
        helper.assertValueEqual(sets(hunter, 0, 0, 1), ForgeOutcome.DONE, "set");
        helper.assertValueEqual(player.getInventory().getItem(1).getCount(), 1, "one jewel left");
        helper.assertValueEqual(sets(hunter, 0, 0, 1), ForgeOutcome.SOCKET, "the socket is taken");
        // Worn, saved and read again, the jewel still counts.
        hunter.equip(player.getInventory().removeItemNoUpdate(0));
        helper.assertValueEqual(Armour.worn(player).level(SkillGameTests.KEEN_EYE), 1, "keen eye");
        var back = new TestHunter(helper, PLACE.east());
        back.player.load(player.saveWithoutId(new CompoundTag()));
        helper.assertTrue(ItemStack.matches(back.weapon(), hunter.weapon()), "after a relog: " + back.weapon());
        helper.assertValueEqual(Armour.worn(back.player).level(SkillGameTests.KEEN_EYE), 1, "keen eye after a relog");
        back.leave();
        helper.assertValueEqual(sets(hunter, WEAPON, 0, JewelRequest.REMOVE), ForgeOutcome.DONE, "out of the weapon in its slot");
        helper.assertValueEqual(player.getInventory().getItem(1).getCount(), 2, "both jewels");
        helper.assertTrue(ItemStack.matches(hunter.weapon(), Greatswords.HUNTERS_GREATSWORD.toStack()), "the weapon is as before: " + hunter.weapon());
        // On the armour that is worn: the slot of the game takes the new stack.
        ArmourGameTests.wear(player, List.of(HunterArmour.WAYFARER_BELT.toStack()));
        helper.assertValueEqual(sets(hunter, WEAPON + Place.BELT.ordinal(), 0, 2), ForgeOutcome.DONE, "in the belt");
        helper.assertValueEqual(Armour.worn(player).level(SkillGameTests.REGENERATION), 1, "stamina regeneration");
        hunter.succeed();
    }

    private static int jewels(GameTestHelper helper, ServerPlayer player) {
        var all = new ArrayList<>(player.getInventory().items);
        all.addAll(player.getInventory().armor);
        for (Place place : Place.values()) all.add(Equipment.of(player).get(place));
        all.add(player.containerMenu.getCarried());
        helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(1)).forEach(item -> all.add(item.getItem()));
        return all.stream().mapToInt(stack -> (stack.has(Armour.JEWEL) ? stack.getCount() : 0)
                + (int) Armour.jewels(stack).stream().filter(jewel -> !jewel.isEmpty()).count()).sum();
    }

    /** Thousands of orders and clicks at random, some of them impossible. */
    @GameTest(template = "room")
    public static void nothingIsMadeOrLostByChance(GameTestHelper helper) {
        var hunter = open(helper);
        var player = hunter.player;
        hold(player, Greatswords.HUNTERS_GREATSWORD.toStack(), HunterArmour.WAYFARER_BELT.toStack(), TestHunter.jewel("keen_eye", 3),
                TestHunter.jewel("stamina", 2), TestHunter.jewel("lasting_edge"), Greatswords.HUNTERS_GREATSWORD.toStack());
        for (int i = 6; i < HELD; i++) {
            player.getInventory().setItem(i, new ItemStack(Items.DIRT, 64));
        }
        ArmourGameTests.wear(player, List.of(HunterArmour.WAYFARER_CHESTPLATE.toStack(), HunterArmour.WAYFARER_BELT.toStack()));
        var random = new Random(3);
        var types = ClickType.values();
        int carriedOut = 0;
        for (int i = 0; i < 6000; i++) {
            var menu = menu(player);
            if (random.nextInt(3) == 0) {
                boolean outside = random.nextInt(9) == 0;
                menu.clicked(outside ? -999 : random.nextInt(menu.slots.size()), random.nextInt(outside ? 2 : 10),
                        outside ? ClickType.PICKUP : types[random.nextInt(types.length)], player);
            } else if (sets(hunter, random.nextInt(10) == 0 ? random.nextInt(60) - 5 : List.of(0, 1, 5, WEAPON, WEAPON + 1).get(random.nextInt(5)),
                    random.nextInt(12) == 0 ? 1 : 0, random.nextInt(7) - 1) == ForgeOutcome.DONE) {
                carriedOut++;
            }
            helper.assertValueEqual(jewels(helper, player), 6, "jewels after " + i);
            helper.assertValueEqual(content(player).get("dirt"), 64 * 30, "the rest of the inventory after " + i);
        }
        helper.assertTrue(carriedOut > 300, "carried out: " + carriedOut);
        helper.assertTrue(player.getItemBySlot(EquipmentSlot.CHEST).is(HunterArmour.WAYFARER_CHESTPLATE), "still worn");
        hunter.succeed();
    }

    // The wishlist

    private static void wish(ServerPlayer player, String recipe, boolean wanted) {
        Wishlist.answer(player, new WishRequest(ours(recipe), wanted));
    }

    @GameTest(template = "room")
    public static void theWishlistIsKept(GameTestHelper helper) {
        var hunter = new TestHunter(helper, PLACE);
        var player = hunter.player;
        hunter.packets();
        // Anywhere, without a forge.
        for (String recipe : List.of("wayfarer_helmet", "ember_greatsword", "wayfarer_helmet", "no_such_recipe")) {
            wish(player, recipe, true);
        }
        var both = List.of(ours("wayfarer_helmet"), ours("ember_greatsword"));
        helper.assertValueEqual(Wishlist.of(player), both, "each one once, in order");
        helper.assertValueEqual(hunter.payloads(WishlistChanged.class).getLast().recipes(), both, "told");
        var saved = player.saveWithoutId(new CompoundTag());
        var back = new TestHunter(helper, PLACE.east());
        back.player.load(saved);
        helper.assertValueEqual(Wishlist.of(back.player), both, "after a relog");
        // What 0.20.0 wrote: one recipe, alone.
        saved.getCompound("neoforge:attachments").putString("wyverncraft:pinned_recipe", ours("wayfarer_belt").toString());
        back.player.load(saved);
        helper.assertValueEqual(Wishlist.of(back.player), List.of(ours("wayfarer_belt")), "from an older save");
        back.leave();
        wish(player, "wayfarer_helmet", false);
        helper.assertValueEqual(Wishlist.of(player), List.of(ours("ember_greatsword")), "taken out");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void aWishThatIsMadeIsNoLongerOne(GameTestHelper helper) {
        var hunter = open(helper);
        var player = hunter.player;
        wish(player, "wayfarer_helmet", true);
        wish(player, "wayfarer_belt", true);
        helper.assertValueEqual(asks(hunter, ours("wayfarer_helmet"), -1, Items.AIR), ForgeOutcome.MISSING, "nothing to pay with");
        helper.assertValueEqual(Wishlist.of(player).size(), 2, "still wished for");
        hold(player, price((ForgeRecipe) helper.getLevel().getRecipeManager().byKey(ours("wayfarer_helmet")).orElseThrow().value()));
        hunter.packets();
        helper.assertValueEqual(asks(hunter, ours("wayfarer_helmet"), -1, Items.AIR), ForgeOutcome.DONE, "made");
        helper.assertValueEqual(Wishlist.of(player), List.of(ours("wayfarer_belt")), "the other one stays");
        hunter.succeed();
    }

    // The files

    @GameTest(template = "room")
    public static void wrongRecipesAreRefused(GameTestHelper helper) {
        var ops = helper.getLevel().registryAccess().createSerializationContext(JsonOps.INSTANCE);
        String start = "{\"type\": \"wyverncraft:forge\", \"category\": \"armour\"";
        String cost = ", \"ingredients\": [{\"item\": \"minecraft:dirt\"}]", result = ", \"result\": {\"id\": \"minecraft:stone\"}",
                base = ", \"base\": {\"item\": \"minecraft:stick\"}", transform = ", \"operation\": \"transform\"", reinforce = ", \"operation\": \"reinforce\"";
        for (var right : List.of(cost + result, transform + base + cost + result, reinforce + base)) {
            helper.assertTrue(Recipe.CODEC.parse(ops, JsonParser.parseString(start + right + "}")).isSuccess(), right);
        }
        for (var wrong : List.of(result, cost, "", ", \"ingredients\": []" + result, cost + base + result, transform + cost + result, transform + base + cost,
                transform + base + result, reinforce, reinforce + base + cost, reinforce + base + result, ", \"operation\": \"melt\"" + cost + result,
                cost + ", \"result\": {\"id\": \"minecraft:not_an_item\"}",
                ", \"ingredients\": [{\"item\": \"minecraft:dirt\", \"count\": 0}]" + result, ", \"ingredients\": [{\"item\": \"minecraft:dirt\", \"count\": -3}]" + result,
                cost + result + ", \"reset\": [\"minecraft:damage\"]")) {
            helper.assertTrue(Recipe.CODEC.parse(ops, JsonParser.parseString(start + wrong + "}")).isError(), "accepted: " + wrong);
        }
        for (var recipe : helper.getLevel().getRecipeManager().getAllRecipesFor(Forge.RECIPES.get())) {
            var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
            Recipe.STREAM_CODEC.encode(buffer, recipe.value());
            var read = (ForgeRecipe) Recipe.STREAM_CODEC.decode(buffer);
            helper.assertTrue(read.category() == recipe.value().category() && read.operation() == recipe.value().operation()
                    && ItemStack.matches(read.result(), recipe.value().result()) && read.requires().equals(recipe.value().requires())
                    && read.reset().equals(recipe.value().reset()) && read.ingredients().stream().map(SizedIngredient::count).toList()
                    .equals(recipe.value().ingredients().stream().map(SizedIngredient::count).toList()), "sent to the client: " + recipe.id());
        }
        helper.succeed();
    }
}
