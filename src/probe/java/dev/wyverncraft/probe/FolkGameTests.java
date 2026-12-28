package dev.wyverncraft.probe;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.combat.rules.CombatAction;
import dev.wyverncraft.content.Supplies;
import dev.wyverncraft.forge.Forge;
import dev.wyverncraft.forge.ForgeMenu;
import dev.wyverncraft.hub.folk.CookMenu;
import dev.wyverncraft.hub.folk.Dish;
import dev.wyverncraft.hub.folk.Folk;
import dev.wyverncraft.hub.folk.Roles;
import dev.wyverncraft.hub.folk.TownRole;
import dev.wyverncraft.hub.folk.Townsfolk;
import dev.wyverncraft.hub.folk.rules.Order;
import dev.wyverncraft.vitals.Recovery;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.game.ServerboundContainerButtonClickPacket;
import net.minecraft.network.protocol.game.ServerboundInteractPacket;
import net.minecraft.network.protocol.game.ServerboundSelectTradePacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.registries.DeferredHolder;

import java.util.List;
import java.util.Locale;
import java.util.stream.IntStream;

/** The people of the hub: what a right click does with each of them, and that the cook neither keeps the emeralds nor gives twice. */
@GameTestHolder(Wyverncraft.ID)
@PrefixGameTestTemplate(false)
public final class FolkGameTests {
    private static final BlockPos PLACE = new BlockPos(4, 2, 2), FRONT = new BlockPos(4, 2, 4);

    /** What our cook makes. Other mods may add theirs in between. */
    private static final String FISH_SOUP = "fish_soup", CAMP_MEAL = "camp_meal", HEARTY_MEAL = "hearty_meal";
    static final List<DeferredHolder<TownRole, TownRole>> OURS = List.of(Roles.SMITH, Roles.MERCHANT, Roles.COOK, Roles.ANGLER, Roles.CHAMPION);

    static Item egg(ResourceLocation role) {
        return BuiltInRegistries.ITEM.get(role.withSuffix("_spawn_egg"));
    }

    private static int position(TestHunter hunter, String dish) {
        var menu = Dish.menu(hunter.player.registryAccess());
        return IntStream.range(0, menu.size()).filter(i -> menu.get(i).is(Wyverncraft.id(dish))).findFirst().orElseThrow();
    }

    private static Townsfolk folk(GameTestHelper helper, DeferredHolder<TownRole, TownRole> role) {
        Townsfolk one = helper.spawn(Folk.TOWNSFOLK.get(), FRONT);
        one.setRole(role.getId());
        return one;
    }

    /** The packet that a client sends first. */
    private static void click(TestHunter hunter, Entity one) {
        hunter.player.connection.handleInteract(ServerboundInteractPacket.createInteractionPacket(one, false, InteractionHand.MAIN_HAND, new Vec3(0, 1, 0)));
    }

    private static void press(TestHunter hunter, int menu, String dish) {
        hunter.player.connection.handleContainerButtonClick(new ServerboundContainerButtonClickPacket(menu, position(hunter, dish)));
    }

    /** Opens the menu of the cook and asks for this. */
    private static int order(TestHunter hunter, Townsfolk cook, String dish) {
        click(hunter, cook);
        int menu = hunter.player.containerMenu.containerId;
        press(hunter, menu, dish);
        return menu;
    }

    private static void has(GameTestHelper helper, TestHunter hunter, Item item, int count, String when) {
        helper.assertValueEqual(hunter.player.getInventory().countItem(item), count, item + " " + when);
    }

    private static void told(GameTestHelper helper, TestHunter hunter, String key) {
        List<Component> lines = hunter.actionBar();
        helper.assertTrue(lines.stream().anyMatch(line -> line.getContents() instanceof TranslatableContents text && text.getKey().equals(key)),
                key + " in " + lines);
    }

    private static long onTheFloor(GameTestHelper helper, Item item) {
        return helper.getEntities(EntityType.ITEM).stream().filter(one -> one.getItem().is(item)).count();
    }

    // Who they are

    @GameTest(template = "room")
    public static void roleAndFacingComeFromTheSummon(GameTestHelper helper) {
        var hunter = new TestHunter(helper, PLACE);
        Vec3 at = helper.absoluteVec(FRONT.getBottomCenter());
        for (var role : OURS) {
            hunter.command(String.format(Locale.ROOT, "summon wyverncraft:townsfolk %.1f %.1f %.1f {Role:\"%s\",Rotation:[90f,0f]}", at.x, at.y, at.z, role.getId().getPath()));
            Townsfolk one = helper.getEntities(Folk.TOWNSFOLK.get()).getFirst();
            helper.assertValueEqual(one.role(), role.getId(), "role");
            one.tick();
            helper.assertValueEqual(one.getYRot(), 90f, "facing");
            helper.assertValueEqual(one.yBodyRot, 90f, "body");

            var tag = new CompoundTag();
            helper.assertTrue(one.saveAsPassenger(tag), "saved");
            helper.assertTrue(EntityType.create(tag, helper.getLevel()).orElseThrow() instanceof Townsfolk again && again.role().equals(role.getId())
                    && again.getYRot() == 90, "loaded: " + tag);
            helper.assertTrue(one.getPickResult().is(egg(role.getId())), "egg");
            one.discard();
        }
        hunter.succeed();
    }

    /** Worlds of before other mods could add a role, and worlds that lost the mod of one. */
    @GameTest(template = "room")
    public static void aRoleOutlivesItsMod(GameTestHelper helper) {
        var hunter = new TestHunter(helper, PLACE);
        Townsfolk one = folk(helper, Roles.COOK);
        var tag = new CompoundTag();
        one.saveAsPassenger(tag);
        for (String[] names : new String[][] {{"angler", "wyverncraft:angler"}, {"gone:healer", "gone:healer"}, {"Not A Name", "wyverncraft:smith"}}) {
            tag.putString("Role", names[0]);
            var read = (Townsfolk) EntityType.create(tag, helper.getLevel()).orElseThrow();
            helper.assertValueEqual(read.role().toString(), names[1], "read " + names[0]);
        }
        one.setRole(ResourceLocation.fromNamespaceAndPath("gone", "healer"));
        click(hunter, one);
        helper.assertTrue(hunter.player.containerMenu == hunter.player.inventoryMenu && one.isAlive(), "it does nothing");
        helper.assertTrue(one.getPickResult().isEmpty() && one.getOffers().isEmpty(), "and has nothing");
        helper.assertTrue(one.getName().getContents() instanceof TranslatableContents text && text.getKey().equals("entity.wyverncraft.townsfolk"), "its name");
        one.saveAsPassenger(tag);
        helper.assertValueEqual(tag.getString("Role"), "gone:healer", "kept in the save");
        hunter.succeed();
    }

    /** Our file for the merchant is named after the role, one of the probe says whose trades it holds. */
    @GameTest(template = "room")
    public static void everyShopFileOfARoleCounts(GameTestHelper helper) {
        var offers = folk(helper, Roles.ANGLER).getOffers();
        helper.assertTrue(offers.getFirst().getResult().is(Items.FISHING_ROD), "ours come first");
        helper.assertValueEqual(offers.stream().filter(offer -> offer.getResult().is(Items.LILY_PAD)).count(), 1L, "the trade of the probe");
        helper.assertTrue(folk(helper, Roles.MERCHANT).getOffers().stream().noneMatch(offer -> offer.getResult().is(Items.LILY_PAD)), "only for its role");
        helper.succeed();
    }

    @GameTest(template = "room")
    public static void eggsGiveTheirRole(GameTestHelper helper) {
        var hunter = new TestHunter(helper, PLACE);
        for (var role : OURS) {
            var egg = new ItemStack(egg(role.getId()));
            var one = Folk.TOWNSFOLK.get().spawn(helper.getLevel(), egg, hunter.player, helper.absolutePos(FRONT),
                    MobSpawnType.SPAWN_EGG, false, false);
            helper.assertValueEqual(one.role(), role.getId(), "role");
            helper.assertTrue(Math.abs(Math.abs(one.getYRot()) - 180) < 1, "turned to who placed it: " + one.getYRot());
            one.discard();
        }
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void onlyTheHeadFollows(GameTestHelper helper) {
        Townsfolk cook = folk(helper, Roles.COOK);
        var hunter = new TestHunter(helper, FRONT.offset(2, 0, 2));
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(Math.abs(cook.getYHeadRot() + 45) < 2, "head: " + cook.getYHeadRot());
            helper.assertValueEqual(cook.yBodyRot, 0f, "body");
            hunter.succeed();
        });
    }

    @GameTest(template = "room")
    public static void nothingHurtsNorMovesThem(GameTestHelper helper) {
        var hunter = TestHunter.drawn(helper, PLACE);
        Townsfolk smith = folk(helper, Roles.SMITH);
        Vec3 before = smith.position();
        var sources = helper.getLevel().damageSources();
        for (var source : List.of(sources.playerAttack(hunter.player), sources.lava(), sources.inWall(), sources.fall(), sources.drown(),
                sources.lightningBolt(), sources.explosion(null, null))) {
            helper.assertFalse(smith.hurt(source, 1000), source.toString());
        }
        hunter.asks(CombatAction.SECONDARY);
        hunter.ticks(30);
        smith.knockback(3, 1, 1);
        smith.push(hunter.player);
        smith.setDeltaMovement(1, 1, 1);
        helper.assertFalse(smith.canBeLeashed(), "leash");
        helper.setBlock(FRONT.below(), Blocks.AIR);
        helper.runAfterDelay(20, () -> {
            helper.assertValueEqual(smith.position(), before, "place, without a floor");
            helper.assertValueEqual(smith.getHealth(), smith.getMaxHealth(), "health");
            helper.setBlock(FRONT.below(), Blocks.STONE);
            hunter.player.setGameMode(GameType.CREATIVE);
            helper.assertTrue(smith.hurt(sources.playerAttack(hunter.player), 1), "whoever builds can");
            smith.kill();
            helper.assertFalse(smith.isAlive(), "the command kills");
            hunter.succeed();
        });
    }

    // The right clicks

    @GameTest(template = "room")
    public static void smithOpensTheClosestForge(GameTestHelper helper) {
        var hunter = new TestHunter(helper, PLACE);
        Townsfolk smith = folk(helper, Roles.SMITH);
        click(hunter, smith);
        helper.assertTrue(hunter.player.containerMenu == hunter.player.inventoryMenu, "no forge, no menu");
        told(helper, hunter, "message.wyverncraft.no_forge");

        helper.setBlock(FRONT.offset(2, 0, 1), Forge.BLOCK.get());
        click(hunter, smith);
        helper.assertTrue(hunter.player.containerMenu instanceof ForgeMenu menu && menu.stillValid(hunter.player), "the forge");
        hunter.ticks(5);
        helper.assertTrue(hunter.player.containerMenu instanceof ForgeMenu, "it stays open");
        hunter.succeed();
    }

    /** Hands over the price of this offer and takes what it gives, as a client does. */
    private static void trade(TestHunter hunter, int offer) {
        hunter.player.connection.handleSelectTrade(new ServerboundSelectTradePacket(offer));
        hunter.player.containerMenu.clicked(2, 0, ClickType.QUICK_MOVE, hunter.player);
    }

    @GameTest(template = "room")
    public static void merchantSellsForEmeraldsWithoutEnd(GameTestHelper helper) {
        var hunter = new TestHunter(helper, PLACE);
        var other = new TestHunter(helper, PLACE.east(), "other-hunter");
        Townsfolk merchant = folk(helper, Roles.MERCHANT);
        click(hunter, merchant);
        click(other, merchant);
        helper.assertTrue(hunter.player.containerMenu instanceof MerchantMenu && hunter.player.containerMenu.stillValid(hunter.player)
                && other.player.containerMenu instanceof MerchantMenu, "both are served");
        List<MerchantOffer> offers = merchant.getOffers();
        helper.assertTrue(offers.getFirst().getResult().is(Supplies.HUNTING_POTION), "first offer");
        for (int i = 0; i < offers.size(); i++) {
            MerchantOffer offer = offers.get(i);
            hunter.player.getInventory().clearContent();
            hunter.player.getInventory().add(new ItemStack(Items.EMERALD, offer.getCostA().getCount()));
            trade(hunter, i);
            has(helper, hunter, offer.getResult().getItem(), offer.getResult().getCount(), "bought");
            has(helper, hunter, Items.EMERALD, 0, "after " + offer.getResult());
            trade(hunter, i);
            has(helper, hunter, offer.getResult().getItem(), offer.getResult().getCount(), "without a price");
        }
        hunter.player.getInventory().clearContent();
        hunter.player.getInventory().add(new ItemStack(Items.EMERALD, 40));
        trade(hunter, 3);
        hunter.player.closeContainer();
        has(helper, hunter, Items.ARROW, 40 * 16, "in one go");
        helper.assertTrue(offers.stream().noneMatch(MerchantOffer::isOutOfStock), "never out of stock");
        other.player.teleportTo(other.player.getX() + 30, other.player.getY(), other.player.getZ());
        helper.assertFalse(other.player.containerMenu.stillValid(other.player), "too far");
        other.leave();
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void anglerSellsARodAndBuysFish(GameTestHelper helper) {
        var hunter = new TestHunter(helper, PLACE);
        Townsfolk angler = folk(helper, Roles.ANGLER);
        click(hunter, angler);
        hunter.player.getInventory().add(new ItemStack(Items.EMERALD));
        trade(hunter, 0);
        has(helper, hunter, Items.FISHING_ROD, 1, "bought");
        has(helper, hunter, Items.EMERALD, 0, "after the rod");
        for (Item fish : List.of(Items.COD, Items.SALMON, Items.PUFFERFISH, Items.TROPICAL_FISH)) {
            var offers = angler.getOffers();
            int which = IntStream.range(0, offers.size()).filter(i -> offers.get(i).getCostA().is(fish)).findFirst().orElseThrow();
            int count = offers.get(which).getCostA().getCount();
            hunter.player.getInventory().add(new ItemStack(fish, count));
            trade(hunter, which);
            has(helper, hunter, fish, 0, "sold");
            has(helper, hunter, Items.EMERALD, 1, "for " + fish);
            hunter.player.getInventory().clearContent();
        }
        hunter.succeed();
    }

    /** Whoever plays the match gives its own. This test leaves nothing behind. */
    @GameTest(template = "room")
    public static void championIsClickedWithoutAMenu(GameTestHelper helper) {
        var hunter = new TestHunter(helper, PLACE);
        Townsfolk champion = folk(helper, Roles.CHAMPION);
        click(hunter, champion);
        helper.assertTrue(champion.isAlive(), "still there");
        hunter.succeed();
    }

    // The cook

    @GameTest(template = "room")
    public static void cookServesWhatWasPaid(GameTestHelper helper) {
        var hunter = new TestHunter(helper, PLACE);
        for (var known : Dish.menu(hunter.player.registryAccess())) {
            Dish dish = known.value();
            Townsfolk cook = folk(helper, Roles.COOK);
            hunter.player.getInventory().clearContent();
            hunter.player.getInventory().add(new ItemStack(Items.EMERALD, 5));
            Item item = dish.item().getItem();
            click(hunter, cook);
            hunter.player.connection.handleContainerButtonClick(new ServerboundContainerButtonClickPacket(hunter.player.containerMenu.containerId,
                    Dish.menu(hunter.player.registryAccess()).indexOf(known)));
            told(helper, hunter, "cook.wyverncraft.accepted");
            helper.assertTrue(cook.isCooking() && hunter.player.containerMenu == hunter.player.inventoryMenu, "at work, menu closed");
            has(helper, hunter, Items.EMERALD, 5 - dish.price(), "paid");
            hunter.ticks(Order.COOKING_TICKS - 1);
            has(helper, hunter, item, 0, "too early");
            hunter.ticks(1);
            has(helper, hunter, item, dish.item().getCount(), "served");
            hunter.ticks(100);
            has(helper, hunter, item, dish.item().getCount(), "once");
            has(helper, hunter, Items.EMERALD, 5 - dish.price(), "paid once");
            cook.discard();
        }
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void cookWorksThreeSeconds(GameTestHelper helper) {
        var hunter = new TestHunter(helper, PLACE);
        Townsfolk cook = folk(helper, Roles.COOK);
        hunter.player.getInventory().add(new ItemStack(Items.EMERALD, 5));
        order(hunter, cook, FISH_SOUP);
        helper.runAfterDelay(30, () -> helper.assertTrue(cook.isCooking() && cook.swinging, "stirs"));
        helper.runAfterDelay(65, () -> {
            helper.assertFalse(cook.isCooking(), "done");
            hunter.succeed();
        });
    }

    @GameTest(template = "room")
    public static void cookRefusesWithoutTakingAnything(GameTestHelper helper) {
        var hunter = new TestHunter(helper, PLACE);
        var other = new TestHunter(helper, PLACE.east(), "other-hunter");
        Townsfolk cook = folk(helper, Roles.COOK);
        hunter.player.getInventory().add(new ItemStack(Items.EMERALD, 2));
        order(hunter, cook, HEARTY_MEAL);
        told(helper, hunter, "cook.wyverncraft.too_poor");
        has(helper, hunter, Items.EMERALD, 2, "too poor");
        helper.assertFalse(cook.isCooking() || hunter.player.hasData(Folk.ORDER), "nothing ordered");

        order(hunter, cook, FISH_SOUP);
        hunter.actionBar();
        order(hunter, cook, FISH_SOUP);
        told(helper, hunter, "cook.wyverncraft.already_ordered");
        has(helper, hunter, Items.EMERALD, 1, "one order at a time");
        other.player.getInventory().add(new ItemStack(Items.EMERALD, 2));
        order(other, cook, FISH_SOUP);
        told(helper, other, "cook.wyverncraft.cook_busy");
        has(helper, other, Items.EMERALD, 2, "the cook is busy");
        other.leave();
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void cookIgnoresForgedAndRepeatedRequests(GameTestHelper helper) {
        var hunter = new TestHunter(helper, PLACE);
        Townsfolk cook = folk(helper, Roles.COOK);
        var player = hunter.player;
        player.getInventory().add(new ItemStack(Items.EMERALD, 10));
        press(hunter, 7, FISH_SOUP);
        press(hunter, 0, FISH_SOUP);
        has(helper, hunter, Items.EMERALD, 10, "no menu");

        int menu = order(hunter, cook, FISH_SOUP);
        press(hunter, menu, FISH_SOUP);
        hunter.ticks(Order.COOKING_TICKS);
        press(hunter, menu, FISH_SOUP);
        hunter.ticks(Order.COOKING_TICKS);
        has(helper, hunter, Items.EMERALD, 9, "sent again");
        has(helper, hunter, Folk.FISH_SOUP.get(), 1, "sent again");

        Townsfolk second = folk(helper, Roles.COOK);
        click(hunter, second);
        helper.assertTrue(player.containerMenu instanceof CookMenu, "open");
        menu = player.containerMenu.containerId;
        for (int button : new int[] {-1, Dish.menu(player.registryAccess()).size(), 1000}) {
            player.connection.handleContainerButtonClick(new ServerboundContainerButtonClickPacket(menu, button));
        }
        has(helper, hunter, Items.EMERALD, 9, "no such dish");
        Vec3 near = player.position();
        player.teleportTo(near.x + 40, near.y, near.z);
        press(hunter, menu, FISH_SOUP);
        has(helper, hunter, Items.EMERALD, 9, "too far");
        player.teleportTo(near.x, near.y, near.z);
        second.discard();
        press(hunter, menu, FISH_SOUP);
        has(helper, hunter, Items.EMERALD, 9, "nobody cooks");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void aFullInventoryDropsTheDish(GameTestHelper helper) {
        var hunter = new TestHunter(helper, PLACE);
        Townsfolk cook = folk(helper, Roles.COOK);
        for (int i = 0; i < 36; i++) {
            hunter.player.getInventory().setItem(i, new ItemStack(i == 0 ? Items.EMERALD : Items.DIRT, 64));
        }
        order(hunter, cook, CAMP_MEAL);
        hunter.ticks(Order.COOKING_TICKS);
        has(helper, hunter, Supplies.CAMP_MEAL.get(), 0, "no room");
        has(helper, hunter, Items.EMERALD, 62, "paid");
        helper.assertValueEqual(onTheFloor(helper, Supplies.CAMP_MEAL.get()), 1L, "at their feet");
        helper.getEntities(EntityType.ITEM).forEach(ItemEntity::discard);
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void whoWalksAwayIsServedAnyway(GameTestHelper helper) {
        var hunter = new TestHunter(helper, PLACE);
        Townsfolk cook = folk(helper, Roles.COOK);
        hunter.player.getInventory().add(new ItemStack(Items.EMERALD, 2));
        order(hunter, cook, CAMP_MEAL);
        cook.discard();
        hunter.player.teleportTo(hunter.player.getX() + 30, hunter.player.getY(), hunter.player.getZ());
        hunter.ticks(Order.COOKING_TICKS);
        has(helper, hunter, Supplies.CAMP_MEAL.get(), 1, "far away, without a cook");
        has(helper, hunter, Items.EMERALD, 0, "far away");
        hunter.succeed();
    }

    /** The file of the player holds the order and what is left of the emeralds. */
    @GameTest(template = "room")
    public static void whoDisconnectsIsServedOnReturn(GameTestHelper helper) {
        var hunter = new TestHunter(helper, PLACE);
        Townsfolk cook = folk(helper, Roles.COOK);
        hunter.player.getInventory().add(new ItemStack(Items.EMERALD, 5));
        order(hunter, cook, HEARTY_MEAL);
        hunter.ticks(20);
        hunter.leave();
        CompoundTag saved = hunter.player.saveWithoutId(new CompoundTag());

        var back = new TestHunter(helper, PLACE);
        back.player.load(saved);
        has(helper, back, Items.EMERALD, 2, "back");
        has(helper, back, Supplies.HEARTY_MEAL.get(), 0, "back");
        back.ticks(Order.COOKING_TICKS - 20);
        has(helper, back, Supplies.HEARTY_MEAL.get(), 1, "served");
        back.ticks(100);
        has(helper, back, Supplies.HEARTY_MEAL.get(), 1, "once");
        has(helper, back, Items.EMERALD, 2, "no refund on top");
        back.succeed();
    }

    /** An order of before other mods could add dishes, and one whose dish is gone. */
    @GameTest(template = "room")
    public static void anOldOrderIsStillServed(GameTestHelper helper) {
        for (String dish : List.of("hearty_meal", "gone:pie")) {
            var hunter = new TestHunter(helper, PLACE);
            hunter.player.setData(Folk.ORDER, Order.of("wyverncraft:camp_meal"));
            CompoundTag saved = hunter.player.saveWithoutId(new CompoundTag());
            saved.getCompound("neoforge:attachments").getCompound("wyverncraft:dish_order").putString("dish", dish);
            hunter.player.load(saved);
            hunter.ticks(Order.COOKING_TICKS);
            helper.assertFalse(hunter.player.hasData(Folk.ORDER), "no more order, so that another one can be made");
            has(helper, hunter, Supplies.HEARTY_MEAL.get(), dish.equals("hearty_meal") ? 1 : 0, "for " + dish);
            hunter.leave();
        }
        helper.succeed();
    }

    /** The dead are served when they come back. */
    @GameTest(template = "room")
    public static void whoDiesIsServedAfterwards(GameTestHelper helper) {
        var hunter = new TestHunter(helper, PLACE);
        Townsfolk cook = folk(helper, Roles.COOK);
        hunter.player.getInventory().add(new ItemStack(Items.EMERALD, 1));
        order(hunter, cook, FISH_SOUP);
        hunter.player.kill();
        hunter.ticks(Order.COOKING_TICKS + 5);
        has(helper, hunter, Folk.FISH_SOUP.get(), 0, "dead");
        var again = helper.getLevel().getServer().getPlayerList().respawn(hunter.player, false, Entity.RemovalReason.KILLED);
        helper.assertTrue(again.hasData(Folk.ORDER), "still ordered");
        for (int i = 0; i < Order.COOKING_TICKS; i++) {
            again.doTick();
        }
        helper.assertValueEqual(again.getInventory().countItem(Folk.FISH_SOUP.get()), 1, "served");
        helper.getLevel().getServer().getPlayerList().remove(again);
        helper.succeed();
    }

    // The new dish

    @GameTest(template = "room")
    public static void fishSoupIsAMealOfThirtyMinutes(GameTestHelper helper) {
        var grid = CraftingInput.of(3, 1, List.of(new ItemStack(Items.COOKED_COD), new ItemStack(Items.POTATO), new ItemStack(Items.BOWL)));
        var recipe = helper.getLevel().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, grid, helper.getLevel());
        helper.assertTrue(recipe.isPresent() && recipe.get().value().assemble(grid, helper.getLevel().registryAccess()).is(Folk.FISH_SOUP), "recipe");
        var hunter = new TestHunter(helper, PLACE);
        ItemStack soup = Folk.FISH_SOUP.toStack();
        soup.finishUsingItem(helper.getLevel(), hunter.player);
        helper.assertValueEqual(hunter.player.getMaxHealth(), 150f, "health");
        helper.assertValueEqual(Recovery.get(hunter.player).mealTicks(), 30 * 1200, "30 minutes");
        hunter.succeed();
    }
}
