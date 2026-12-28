package com.example.huntaddon.probe;

import com.example.huntaddon.ExampleTown;
import com.example.huntaddon.HuntAddon;
import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.forge.Forge;
import dev.wyverncraft.forge.ForgeMenu;
import dev.wyverncraft.forge.ForgeRequest;
import dev.wyverncraft.hub.folk.Dish;
import dev.wyverncraft.hub.folk.Folk;
import dev.wyverncraft.hub.folk.Townsfolk;
import dev.wyverncraft.hub.folk.rules.Order;
import dev.wyverncraft.probe.TestHunter;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ServerboundContainerButtonClickPacket;
import net.minecraft.network.protocol.game.ServerboundInteractPacket;
import net.minecraft.network.protocol.game.ServerboundSelectTradePacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.stream.IntStream;

/** What the example adds to the hub: somebody, a trade, a dish and a recipe of the forge. */
@GameTestHolder(HuntAddon.ID)
@PrefixGameTestTemplate(false)
public final class TownAddonGameTests {
    private static final BlockPos PLACE = new BlockPos(4, 2, 2), FRONT = new BlockPos(4, 2, 4);

    private static Townsfolk click(GameTestHelper helper, TestHunter hunter, ResourceLocation role) {
        Townsfolk one = helper.spawn(Folk.TOWNSFOLK.get(), FRONT);
        one.setRole(role);
        hunter.player.connection.handleInteract(ServerboundInteractPacket.createInteractionPacket(one, false, InteractionHand.MAIN_HAND, new Vec3(0, 1, 0)));
        return one;
    }

    @GameTest(templateNamespace = Wyverncraft.ID, template = "room")
    public static void theHealerHeals(GameTestHelper helper) {
        var hunter = new TestHunter(helper, PLACE);
        hunter.player.setHealth(1);
        Townsfolk healer = click(helper, hunter, ExampleTown.HEALER.getId());
        helper.assertValueEqual(hunter.player.getHealth(), hunter.player.getMaxHealth(), "health");
        helper.assertTrue(healer.getPickResult().is(ExampleTown.HEALER_EGG), "its egg");
        var tag = new CompoundTag();
        healer.saveAsPassenger(tag);
        helper.assertTrue(EntityType.create(tag, helper.getLevel()).orElseThrow() instanceof Townsfolk again
                && again.role().equals(ExampleTown.HEALER.getId()), "kept in the save");
        var born = Folk.TOWNSFOLK.get().spawn(helper.getLevel(), ExampleTown.HEALER_EGG.toStack(), hunter.player, helper.absolutePos(FRONT), MobSpawnType.SPAWN_EGG, false, false);
        helper.assertValueEqual(born.role(), ExampleTown.HEALER.getId(), "from the egg");
        hunter.succeed();
    }

    @GameTest(templateNamespace = Wyverncraft.ID, template = "room")
    public static void theMerchantHasOneMoreTrade(GameTestHelper helper) {
        var hunter = new TestHunter(helper, PLACE);
        var offers = click(helper, hunter, Wyverncraft.id("merchant")).getOffers();
        helper.assertTrue(hunter.player.containerMenu instanceof MerchantMenu, "open");
        helper.assertTrue(offers.size() == 10 && offers.getLast().getResult().is(Items.SPYGLASS), "after the nine of Wyverncraft: " + offers.size());
        hunter.player.getInventory().add(new ItemStack(Items.EMERALD, 2));
        hunter.player.connection.handleSelectTrade(new ServerboundSelectTradePacket(offers.size() - 1));
        hunter.player.containerMenu.clicked(2, 0, ClickType.QUICK_MOVE, hunter.player);
        helper.assertValueEqual(hunter.player.getInventory().countItem(Items.SPYGLASS), 1, "bought");
        hunter.succeed();
    }

    @GameTest(templateNamespace = Wyverncraft.ID, template = "room")
    public static void theCookMakesOneMoreDish(GameTestHelper helper) {
        var hunter = new TestHunter(helper, PLACE);
        hunter.player.getInventory().add(new ItemStack(Items.EMERALD));
        click(helper, hunter, Wyverncraft.id("cook"));
        var menu = Dish.menu(hunter.player.registryAccess());
        int pie = IntStream.range(0, menu.size()).filter(i -> menu.get(i).is(HuntAddon.id("pumpkin_pie"))).findFirst().orElseThrow();
        helper.assertValueEqual(pie, 1, "after our dish of the same price");
        hunter.player.connection.handleContainerButtonClick(new ServerboundContainerButtonClickPacket(hunter.player.containerMenu.containerId, pie));
        hunter.ticks(Order.COOKING_TICKS);
        helper.assertValueEqual(hunter.player.getInventory().countItem(Items.PUMPKIN_PIE), 2, "served");
        helper.assertValueEqual(hunter.player.getInventory().countItem(Items.EMERALD), 0, "paid");
        hunter.succeed();
    }

    @GameTest(templateNamespace = Wyverncraft.ID, template = "room")
    public static void theForgeMakesOneMoreThing(GameTestHelper helper) {
        var hunter = new TestHunter(helper, PLACE);
        helper.setBlock(FRONT, Forge.BLOCK.get());
        BlockPos at = helper.absolutePos(FRONT);
        hunter.player.openMenu(helper.getLevel().getBlockState(at).getMenuProvider(helper.getLevel(), at));
        hunter.player.getInventory().add(new ItemStack(Items.IRON_INGOT, 2));
        hunter.player.getInventory().add(new ItemStack(Items.OAK_PLANKS, 6));
        var forge = (ForgeMenu) hunter.player.containerMenu;
        ForgeMenu.answer(hunter.player, new ForgeRequest(forge.containerId, forge.next(), HuntAddon.id("shield"), -1, BuiltInRegistries.ITEM.getKey(Items.AIR)));
        helper.assertValueEqual(hunter.player.getInventory().countItem(Items.SHIELD), 1, "made");
        hunter.succeed();
    }
}
