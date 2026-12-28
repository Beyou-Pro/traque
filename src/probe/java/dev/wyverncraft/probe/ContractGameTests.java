package dev.wyverncraft.probe;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.beast.BeastSpawning;
import dev.wyverncraft.beast.Beasts;
import dev.wyverncraft.beast.Corvalith;
import dev.wyverncraft.beast.rules.Appearing;
import dev.wyverncraft.hunt.Board;
import dev.wyverncraft.hunt.Contracts;
import dev.wyverncraft.hunt.HuntBook;
import dev.wyverncraft.hunt.Hunts;
import dev.wyverncraft.hunt.rules.Hunt;
import dev.wyverncraft.hunt.rules.Order;
import dev.wyverncraft.net.HuntBookChanged;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/** The board, and a contract from the moment it is taken to its reward. The beasts are far from the rooms, on the bare ground of the world. */
@GameTestHolder(Wyverncraft.ID)
@PrefixGameTestTemplate(false)
public final class ContractGameTests {
    private static final ResourceLocation CORVALITH = Wyverncraft.id("corvalith");

    private static HuntBook book(GameTestHelper helper) {
        return HuntBook.of(helper.getLevel().getServer());
    }

    private static TestHunter hunter(GameTestHelper helper, String name) {
        return new TestHunter(helper, new BlockPos(4, 2, 2), name);
    }

    /** Each run in another region: the world of the tests is kept, and a region that lost its beast stays empty for a while. */
    private static int far(GameTestHelper helper, int start) {
        return start + Appearing.REGION * helper.getLevel().random.nextInt(2000);
    }

    private static void near(GameTestHelper helper, TestHunter hunter, BlockPos ground, int blocks) {
        hunter.player.teleportTo(helper.getLevel(), ground.getX() + blocks, ground.getY(), ground.getZ(), 0, 0);
    }

    private static Order take(GameTestHelper helper, TestHunter leader, BlockPos ground) {
        helper.assertTrue(Contracts.take(leader.player, CORVALITH).isEmpty(), "taken");
        Order order = book(helper).orderBy(leader.player.getUUID());
        order.move(new Hunt.Place(order.site().dimension(), ground.getX() + 0.5, ground.getZ() + 0.5));
        return order;
    }

    private static List<Corvalith> beasts(GameTestHelper helper, BlockPos ground) {
        return helper.getLevel().getEntitiesOfClass(Corvalith.class, new AABB(ground).inflate(100));
    }

    /** The beast of a contract taken by this party, whose leader stands 80 blocks from the site. */
    private static Corvalith begin(GameTestHelper helper, TestHunter leader, BlockPos ground) {
        Order order = take(helper, leader, ground);
        near(helper, leader, ground, 80);
        Contracts.tick(helper.getLevel().getServer(), book(helper), order);
        helper.assertValueEqual(beasts(helper, ground).size(), 1, "beasts");
        return beasts(helper, ground).getFirst();
    }

    @GameTest(template = "room")
    public static void theBoardShowsTheContracts(GameTestHelper helper) {
        var hunter = hunter(helper, "board");
        BlockPos at = new BlockPos(4, 2, 4);
        helper.setBlock(at, Board.BLOCK.get());
        helper.useBlock(at, hunter.player);
        helper.assertValueEqual(hunter.payloads(Board.Opened.class).size(), 1, "opened");
        helper.assertTrue(helper.getLevel().getRecipeManager().byKey(Wyverncraft.id("hunting_board")).isPresent(), "can be made");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void aContractSendsThePartySomewhere(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TestHunter leader = hunter(helper, "leader"), friend = hunter(helper, "friend");
        HuntGameTests.together(helper, leader, friend);
        helper.assertTrue(Contracts.take(friend.player, CORVALITH).isPresent(), "only the leader takes it");
        helper.assertTrue(Contracts.take(leader.player, Wyverncraft.id("nothing")).isPresent(), "no such contract");
        leader.command("hunt contract wyverncraft:corvalith");
        Order order = book(helper).orderBy(friend.player.getUUID());
        helper.assertTrue(order != null && order.hunters().size() == 2, "both have it");
        BlockPos site = BlockPos.containing(order.site().x(), leader.player.getY(), order.site().z());
        double away = Math.sqrt(site.distToCenterSqr(leader.player.position()));
        helper.assertTrue(away > Order.NEAREST - 2 && away < Order.FURTHEST + 2, "blocks away: " + away);
        helper.assertFalse(level.isPositionEntityTicking(site), "nothing was loaded for it");
        helper.assertTrue(BeastSpawning.isFarFromHomes(level, site), "far from homes");
        helper.assertTrue(Contracts.isKept(level, site.offset(100, 0, 100)) && !Contracts.isKept(level, site.offset(300, 0, 0)), "nothing else appears there");
        var told = friend.payloads(HuntBookChanged.class).getLast();
        helper.assertValueEqual(told.hunt().orElseThrow().site().orElseThrow().x(), order.site().x(), "the friend sees where");

        // Twice at once, or by the other hunter: still one.
        helper.assertTrue(Contracts.take(leader.player, CORVALITH).isPresent(), "one at a time");
        helper.assertValueEqual(book(helper).orders().stream().filter(one -> one.hunters().contains(leader.player.getUUID())).count(), 1L, "contracts");
        var access = level.registryAccess();
        HuntBook loaded = HuntBook.load(book(helper).save(new CompoundTag(), access), access);
        helper.assertValueEqual(loaded.orderBy(friend.player.getUUID()).site(), order.site(), "kept in a save");

        friend.command("hunt abandon");
        helper.assertTrue(book(helper).orderBy(friend.player.getUUID()) == null && book(helper).orderBy(leader.player.getUUID()) != null, "one gave up");
        for (int left = order.ticksLeft(); left > 20; left -= 20) order.wait(20);
        Contracts.tick(level.getServer(), book(helper), order);
        helper.assertTrue(book(helper).orderBy(leader.player.getUUID()) == null, "nobody went there for an hour");
        friend.leave();
        leader.succeed();
    }

    @GameTest(template = "room", timeoutTicks = 200)
    public static void theBeastWaitsForThem(GameTestHelper helper) {
        int far = far(helper, 10000);
        BeastSpawningGameTests.at(helper, far, far, ground -> {
            MinecraftServer server = helper.getLevel().getServer();
            TestHunter leader = hunter(helper, "leader"), friend = hunter(helper, "friend");
            HuntGameTests.together(helper, leader, friend);
            Order order = take(helper, leader, ground);
            Contracts.tick(server, book(helper), order);
            helper.assertValueEqual(beasts(helper, ground).size(), 0, "nobody is there");
            near(helper, leader, ground, 80);
            Contracts.tick(server, book(helper), order);
            var beast = beasts(helper, ground).getFirst();
            helper.assertValueEqual(beast.getMaxHealth(), 775f, "health for two");
            helper.assertValueEqual(beast.getHealth(), 775f, "all of it");
            Hunt hunt = Hunts.of(beast);
            helper.assertTrue(hunt != null && hunt.hunters().size() == 2 && hunt.terms().isContract(), "theirs at once");
            helper.assertValueEqual(hunt.ticksLeft(), 30000, "the time starts now");
            helper.assertTrue(book(helper).orderBy(leader.player.getUUID()) == null, "no more waiting");
            var told = friend.payloads(HuntBookChanged.class).getLast().hunt().orElseThrow();
            helper.assertTrue(told.open() && told.site().orElseThrow().x() == hunt.place().x(), "the friend sees where it is: " + told);
            helper.assertTrue(Contracts.take(leader.player, CORVALITH).isPresent(), "no other one meanwhile");

            // Saved and loaded, it is still the one of the contract.
            var access = helper.getLevel().registryAccess();
            var kept = HuntBook.load(book(helper).save(new CompoundTag(), access), access).huntOf(beast.getUUID());
            helper.assertValueEqual(kept.terms(), hunt.terms(), "terms");
            var saved = beast.saveWithoutId(new CompoundTag());
            saved.putString("id", "wyverncraft:corvalith");
            leader.command("hunt abandon");
            friend.command("hunt abandon");
            beast.tick();
            helper.assertTrue(beast.isRemoved(), "it goes with its contract");
            var same = (Corvalith) EntityType.loadEntityRecursive(saved, helper.getLevel(), entity -> entity);
            helper.getLevel().addFreshEntity(same);
            same.tick();
            helper.assertTrue(same.isRemoved(), "also when it loads later");
            leader.leave();
            friend.leave();
        });
    }

    @GameTest(template = "room", timeoutTicks = 200)
    public static void anObstructedSiteIsReplaced(GameTestHelper helper) {
        int far = far(helper, 10100);
        BeastSpawningGameTests.at(helper, far, far, ground -> {
            MinecraftServer server = helper.getLevel().getServer();
            var hunter = hunter(helper, "blocked");
            Order order = take(helper, hunter, ground);
            // Its hunter camps on the site: nothing appears that close to somebody.
            near(helper, hunter, ground, 0);
            var before = order.site();
            for (int i = 20; i < Order.STUCK_TICKS; i += 20) Contracts.tick(server, book(helper), order);
            helper.assertValueEqual(order.site(), before, "not yet");
            Contracts.tick(server, book(helper), order);
            helper.assertFalse(order.site().equals(before), "elsewhere");
            helper.assertValueEqual(beasts(helper, ground).size(), 0, "nothing appeared");
            hunter.command("hunt abandon");
            hunter.leave();
        });
    }

    /** This book as a save that somebody or something changed: the entry of this kind that this hunter is in has another value there. */
    private static HuntBook changed(GameTestHelper helper, String list, String entry, String field, String value) {
        var access = helper.getLevel().registryAccess();
        CompoundTag saved = book(helper).save(new CompoundTag(), access);
        saved.getCompound("book").getList(list, Tag.TAG_COMPOUND).stream().map(CompoundTag.class::cast)
                .filter(one -> one.toString().contains(entry)).forEach(one -> one.putString(field, value));
        return HuntBook.load(saved, access);
    }

    private static boolean wasTold(TestHunter hunter, String key) {
        return hunter.all(ClientboundSystemChatPacket.class).stream()
                .anyMatch(line -> line.content().getContents() instanceof TranslatableContents text && text.getKey().equals(key));
    }

    @GameTest(template = "room")
    public static void onlyWhatCanBeHuntedIsOffered(GameTestHelper helper) {
        var hunter = hunter(helper, "careful");
        for (String contract : List.of("pig", "homeless")) {
            helper.assertTrue(Contracts.take(hunter.player, ResourceLocation.fromNamespaceAndPath("probe", contract)).isPresent(), contract + " is refused");
        }
        helper.assertTrue(book(helper).orderBy(hunter.player.getUUID()) == null, "nothing was taken");
        hunter.succeed();
    }

    /** A pig is no quarry, the cow has no habitat, and the others are not contracts. */
    @GameTest(template = "room", timeoutTicks = 200)
    public static void anImpossibleContractEndsCleanly(GameTestHelper helper) {
        int far = far(helper, 10400);
        BeastSpawningGameTests.at(helper, far, far, ground -> {
            var hunter = hunter(helper, "unlucky");
            helper.assertTrue(BeastSpawning.habitat(EntityType.PIG) != null && BeastSpawning.habitat(EntityType.COW) == null, "habitats of the probe");
            Order real = take(helper, hunter, ground);
            near(helper, hunter, ground, 80);
            var around = new AABB(ground).inflate(100);
            int before = helper.getLevel().getEntitiesOfClass(Mob.class, around).size();
            for (String contract : List.of("probe:pig", "probe:homeless", "probe:gone", "Not An Id!")) {
                HuntBook book = changed(helper, "orders", NbtUtils.createUUID(real.id()).toString(), "contract", contract);
                Order order = book.orderBy(hunter.player.getUUID());
                helper.assertValueEqual(order.contract(), contract, "contract of the save");
                hunter.packets();
                Contracts.tick(helper.getLevel().getServer(), book, order);
                helper.assertTrue(book.orderBy(hunter.player.getUUID()) == null, contract + " is over");
                helper.assertTrue(wasTold(hunter, contract.equals("probe:pig") || contract.equals("probe:homeless") ? "message.wyverncraft.contract_cancelled"
                        : "message.wyverncraft.contract_expired"), "told about " + contract);
                helper.assertValueEqual(helper.getLevel().getEntitiesOfClass(Mob.class, around).size(), before, "creatures after " + contract);
            }
            hunter.command("hunt abandon");
            hunter.leave();
        });
    }

    @GameTest(template = "room", timeoutTicks = 200)
    public static void aHuntWhoseBeastIsUnknownEnds(GameTestHelper helper) {
        int far = far(helper, 10500);
        BeastSpawningGameTests.at(helper, far, far, ground -> {
            var hunter = hunter(helper, "puzzled");
            var beast = begin(helper, hunter, ground);
            for (String species : List.of("gone:beast", "Not An Id!")) {
                HuntBook book = changed(helper, "hunts", NbtUtils.createUUID(beast.getUUID()).toString(), "species", species);
                hunter.packets();
                Hunts.tick(helper.getLevel().getServer(), book, book.huntOf(beast.getUUID()));
                helper.assertTrue(book.huntOf(beast.getUUID()) == null && wasTold(hunter, "message.wyverncraft.hunt_lost"), "over for " + species);
            }
            hunter.command("hunt abandon");
            hunter.leave();
        });
    }

    @GameTest(template = "room", timeoutTicks = 200)
    public static void theRewardIsGivenOnce(GameTestHelper helper) {
        int far = far(helper, 10200);
        BeastSpawningGameTests.at(helper, far, far, ground -> {
            var hunter = hunter(helper, "winner");
            var inventory = hunter.player.getInventory();
            var beast = begin(helper, hunter, ground);
            beast.hurt(hunter.player.damageSources().playerAttack(hunter.player), 10);
            for (int i = 0; i < inventory.items.size(); i++) inventory.items.set(i, Items.STONE.getDefaultInstance());
            beast.kill();
            helper.assertValueEqual(book(helper).rewards(hunter.player.getUUID()).size(), 1, "kept: no room");
            helper.assertValueEqual(hunter.payloads(HuntBookChanged.class).getLast().rewards(), 1, "the client knows");
            helper.assertValueEqual(book(helper).hunter(hunter.player.getUUID()).points(), 100L, "points");
            var access = helper.getLevel().registryAccess();
            helper.assertValueEqual(HuntBook.load(book(helper).save(new CompoundTag(), access), access).rewards(hunter.player.getUUID()).size(), 1, "saved");
            inventory.clearContent();
            hunter.command("hunt claim");
            var talon = Beasts.TALON.get();
            helper.assertValueEqual(inventory.countItem(talon), 1, "talons");
            helper.assertTrue(inventory.countItem(Items.EMERALD) > 0, "emeralds");
            hunter.command("hunt claim");
            helper.assertValueEqual(inventory.countItem(talon), 1, "once");
            hunter.leave();
        });
    }

    @GameTest(template = "room", timeoutTicks = 200)
    public static void theThirdFaintLosesIt(GameTestHelper helper) {
        int far = far(helper, 10300);
        BeastSpawningGameTests.at(helper, far, far, ground -> {
            MinecraftServer server = helper.getLevel().getServer();
            var hunter = hunter(helper, "fainter");
            var beast = begin(helper, hunter, ground);
            for (int i = 1; i <= 3; i++) {
                hunter.player.setHealth(1);
                hunter.player.invulnerableTime = 0;
                hunter.player.kill();
                Hunt hunt = Hunts.of(beast);
                helper.assertValueEqual(hunt.faints(), i, "faints");
                Hunts.tick(server, book(helper), hunt);
                helper.assertTrue((Hunts.of(beast) == null) == (i == 3), "after " + i);
            }
            beast.tick();
            helper.assertTrue(beast.isRemoved(), "it leaves");
            helper.assertValueEqual(book(helper).rewards(hunter.player.getUUID()).size(), 0, "no reward");
            hunter.leave();
        });
    }
}
