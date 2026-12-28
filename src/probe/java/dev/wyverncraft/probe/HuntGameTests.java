package dev.wyverncraft.probe;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.beast.Corvalith;
import dev.wyverncraft.beast.CorvalithBody;
import dev.wyverncraft.beast.rules.CorvalithMove;
import dev.wyverncraft.beast.rules.Territory;
import dev.wyverncraft.bestiary.Bestiary;
import dev.wyverncraft.bestiary.BestiaryChanged;
import dev.wyverncraft.hunt.HuntBook;
import dev.wyverncraft.hunt.Hunts;
import dev.wyverncraft.hunt.Parties;
import dev.wyverncraft.hunt.rules.Party;
import dev.wyverncraft.hunt.rules.Tally;
import dev.wyverncraft.net.HuntBookChanged;
import dev.wyverncraft.probe.CorvalithGameTests.Hunt;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Who may fight a beast, who gets something from it, and what the hunting book keeps. A Corvalith has 500 health: 5 % is 25. */
@GameTestHolder(Wyverncraft.ID)
@PrefixGameTestTemplate(false)
public final class HuntGameTests {
    private static HuntBook book(GameTestHelper helper) {
        return HuntBook.of(helper.getLevel().getServer());
    }

    private static TestHunter hunter(GameTestHelper helper, int x, String name) {
        return new TestHunter(helper, new BlockPos(x, 2, 2), name);
    }

    /** Puts them all in the party of the first one. */
    static void together(GameTestHelper helper, TestHunter leader, TestHunter... others) {
        for (TestHunter other : others) {
            helper.assertTrue(Parties.invite(leader.player, other.player).isEmpty(), "invited");
            helper.assertTrue(Parties.accept(other.player).isEmpty(), "accepted");
        }
    }

    private static long points(GameTestHelper helper, TestHunter hunter) {
        return book(helper).hunter(hunter.player.getUUID()).points();
    }

    // Reservation

    @GameTest(template = "room")
    public static void theFirstToTakeFivePercentKeepsIt(GameTestHelper helper) {
        var hunt = new Hunt(helper, 3);
        var other = hunter(helper, 6, "other");
        hunt.wound(hunt.hunter, CorvalithBody.BODY, 24);
        hunt.wound(other, CorvalithBody.BODY, 20);
        helper.assertTrue(Hunts.of(hunt.beast) == null, "free: nobody has 5 % alone");
        helper.assertValueEqual(hunt.beast.getHealth(), 456f, "both hurt it");
        hunt.wound(other, CorvalithBody.BODY, 5);
        var opened = Hunts.of(hunt.beast);
        helper.assertTrue(opened != null && opened.has(other.player.getUUID()) && !opened.has(hunt.hunter.player.getUUID()), "reserved to the other");
        helper.assertValueEqual(hunt.beast.getHealth(), 451f, "its health does not change");

        hunt.wound(hunt.hunter, CorvalithBody.BODY, 50);
        helper.assertValueEqual(hunt.beast.getHealth(), 451f, "the first one cannot hurt it any more");
        // It does not hurt them either, and forgets them.
        hunt.beast.setTarget(hunt.hunter.player);
        helper.assertFalse(hunt.beast.canAttack(hunt.hunter.player), "no more target");
        helper.assertTrue(hunt.beast.canAttack(other.player), "its hunter is one");
        hunt.beast.begin(CorvalithMove.SWEEP);
        hunt.ticks(CorvalithMove.SWEEP.move().ticks());
        helper.assertValueEqual(hunt.loss(), 0f, "who does not hunt it is not hurt");
        helper.assertTrue(hunt.beast.getTarget() != hunt.hunter.player, "target dropped");
        other.leave();
        hunt.end();
    }

    @GameTest(template = "room")
    public static void theBlowsOfAPartyAddUp(GameTestHelper helper) {
        var hunt = new Hunt(helper, 3);
        TestHunter friend = hunter(helper, 6, "friend"), idle = hunter(helper, 2, "idle");
        together(helper, hunt.hunter, friend, idle);
        hunt.wound(hunt.hunter, CorvalithBody.BODY, 15);
        hunt.wound(friend, CorvalithBody.BODY, 10);
        var opened = Hunts.of(hunt.beast);
        helper.assertValueEqual(opened == null ? 0 : opened.hunters().size(), 3, "hunters");
        // Another beast meanwhile: it can be fought, but not reserved.
        var second = new Hunt(helper, 3);
        second.wound(friend, CorvalithBody.BODY, 40);
        helper.assertValueEqual(second.beast.getHealth(), 460f, "hurt all the same");
        helper.assertTrue(Hunts.of(second.beast) == null, "one hunt at a time");
        // Somebody who joins the party now does not join the hunt.
        var late = hunter(helper, 5, "late");
        together(helper, hunt.hunter, late);
        float before = hunt.beast.getHealth();
        hunt.wound(late, CorvalithBody.BODY, 30);
        helper.assertValueEqual(hunt.beast.getHealth(), before, "the hunters do not change any more");

        hunt.beast.kill();
        helper.assertValueEqual(points(helper, hunt.hunter), 100L, "points of the first one");
        helper.assertValueEqual(points(helper, friend), 100L, "points of the friend");
        helper.assertValueEqual(points(helper, idle), 0L, "neither a blow nor 20 seconds there");
        helper.assertValueEqual(points(helper, late), 0L, "came too late");
        helper.assertTrue(hunt.beast.carvings().left(friend.player.getUUID()) > 0, "may carve");
        helper.assertValueEqual(hunt.beast.carvings().left(late.player.getUUID()), 0, "may not carve");
        helper.assertValueEqual(hunt.beast.carvings().left(idle.player.getUUID()), 0, "took no part in it");
        List.of(friend, idle, late, second.hunter).forEach(TestHunter::leave);
        second.beast.discard();
        hunt.end();
    }

    @GameTest(template = "room")
    public static void eachHuntGivesPointsOnce(GameTestHelper helper) {
        var hunt = new Hunt(helper, 3);
        // One blow opens the hunt and ends it.
        hunt.wound(hunt.hunter, CorvalithBody.BODY, 600);
        helper.assertTrue(hunt.beast.isDeadOrDying(), "dead");
        helper.assertValueEqual(points(helper, hunt.hunter), 100L, "first of its species");
        helper.assertValueEqual(book(helper).hunter(hunt.hunter.player.getUUID()).rank(), 2, "rank");
        helper.assertTrue(Hunts.of(hunt.beast) == null, "over");
        Hunts.onKilled(hunt.beast);
        hunt.beast.discard();
        helper.assertValueEqual(points(helper, hunt.hunter), 100L, "nothing more for the same one");
        var told = hunt.hunter.payloads(HuntBookChanged.class).getLast();
        helper.assertTrue(told.points() == 100 && told.hunt().isEmpty(), "the client knows: " + told);

        var again = new Hunt(helper, 3);
        again.wound(hunt.hunter, CorvalithBody.BODY, 30);
        again.wound(hunt.hunter, CorvalithBody.BODY, 600);
        helper.assertValueEqual(points(helper, hunt.hunter), 180L, "the next ones");
        helper.assertValueEqual(book(helper).hunter(hunt.hunter.player.getUUID()).rank(), 3, "rank");
        again.hunter.leave();
        again.beast.discard();
        hunt.end();
    }

    @GameTest(template = "room")
    public static void theHuntsAndTheTallestAreCounted(GameTestHelper helper) {
        var hunt = new Hunt(helper, 3);
        UUID id = hunt.hunter.player.getUUID();
        String species = "wyverncraft:corvalith";
        Bestiary.discover(hunt.hunter.player, hunt.beast.getType());
        hunt.beast.setHeight(6.4f);
        hunt.wound(hunt.hunter, CorvalithBody.BODY, 600);
        hunt.beast.discard();
        var smaller = new Hunt(helper, 3);
        smaller.beast.setHeight(5.2f);
        smaller.wound(hunt.hunter, CorvalithBody.BODY, 600);
        smaller.hunter.leave();
        smaller.beast.discard();
        Tally tally = book(helper).hunter(id).tally(species);
        helper.assertTrue(tally.hunts() == 2 && Math.abs(tally.tallest() - 6.4f) < 0.01f, "counted: " + tally);
        helper.assertValueEqual(hunt.hunter.payloads(BestiaryChanged.class).getLast().known().getFirst().tally(), tally, "the client knows");

        var access = helper.getLevel().registryAccess();
        CompoundTag saved = book(helper).save(new CompoundTag(), access);
        helper.assertValueEqual(HuntBook.load(saved, access).hunter(id).tally(species), tally, "saved");
        // As it was saved before anything was counted.
        saved.getCompound("book").getCompound("hunters").getCompound(id.toString()).remove("tallies");
        HuntBook.Hunter old = HuntBook.load(saved, access).hunter(id);
        helper.assertValueEqual(old.tally(species), Tally.UNCOUNTED, "at least one");
        helper.assertValueEqual(old.tally("wyverncraft:galevolt"), Tally.NONE, "never hunted");
        helper.assertValueEqual(old.points(), book(helper).hunter(id).points(), "nothing else is lost");
        hunt.end();
    }

    @GameTest(template = "room")
    public static void nothingElseFinishesAReservedBeast(GameTestHelper helper) {
        var hunt = new Hunt(helper, 3);
        hunt.wound(hunt.hunter, CorvalithBody.BODY, 450);
        for (int i = 0; i < 3; i++) {
            hunt.beast.invulnerableTime = 0;
            hunt.beast.hurt(hunt.beast.damageSources().lava(), 100);
        }
        helper.assertValueEqual(hunt.beast.getHealth(), 1f, "lava leaves the end to the hunters");
        hunt.wound(hunt.hunter, CorvalithBody.BODY, 5);
        helper.assertTrue(hunt.beast.isDeadOrDying(), "dead");
        helper.assertValueEqual(points(helper, hunt.hunter), 100L, "points");
        hunt.beast.discard();

        // Free, it dies of anything, for nobody. Everybody may carve it.
        var free = new Hunt(helper, 3);
        free.beast.hurt(free.beast.damageSources().lava(), 1000);
        helper.assertTrue(free.beast.isDeadOrDying(), "dead");
        helper.assertValueEqual(points(helper, free.hunter), 0L, "no points");
        helper.assertTrue(free.beast.carvings().left(free.hunter.player.getUUID()) > 0, "may carve");
        free.beast.discard();
        free.hunter.leave();
        hunt.end();
    }

    @GameTest(template = "room")
    public static void aHuntGivenUpFreesTheBeast(GameTestHelper helper) {
        var hunt = new Hunt(helper, 3);
        hunt.wound(hunt.hunter, CorvalithBody.LEFT_LEG, 200);
        hunt.beast.tick();
        hunt.hunter.command("hunt abandon");
        helper.assertTrue(Hunts.of(hunt.beast) == null, "free");
        hunt.beast.tick();
        helper.assertValueEqual(hunt.beast.getHealth(), 500f, "it has its strength back");
        helper.assertTrue(hunt.beast.isBroken(CorvalithBody.LEFT_LEG), "what it already gave is not given again");
        helper.assertFalse(hunt.beast.canBeReserved(), "it rests");
        hunt.wound(hunt.hunter, CorvalithBody.BODY, 100);
        helper.assertTrue(Hunts.of(hunt.beast) == null, "nobody reserves it yet");
        helper.assertValueEqual(points(helper, hunt.hunter), 0L, "no points");
        hunt.end();
    }

    @GameTest(template = "room")
    public static void aHuntEndsWhenEverybodyLeaves(GameTestHelper helper) {
        var hunt = new Hunt(helper, 3);
        hunt.wound(hunt.hunter, CorvalithBody.BODY, 30);
        var server = helper.getLevel().getServer();
        var opened = Hunts.of(hunt.beast);
        var at = hunt.hunter.player.position();
        for (int i = 0; i < 30; i++) Hunts.tick(server, book(helper), opened);
        helper.assertValueEqual(opened.absentTicks(), 0, "somebody is there");
        helper.assertValueEqual(opened.hunters().get(hunt.hunter.player.getUUID()).presentTicks(), 30, "counted");
        hunt.hunter.player.teleportTo(at.x + Territory.LIMIT + 10, at.y, at.z);
        for (int i = 1; i < dev.wyverncraft.hunt.rules.Hunt.ABSENT_TICKS; i++) Hunts.tick(server, book(helper), opened);
        helper.assertTrue(Hunts.of(hunt.beast) != null, "not yet");
        Hunts.tick(server, book(helper), opened);
        helper.assertTrue(Hunts.of(hunt.beast) == null, "given up");
        hunt.hunter.player.teleportTo(at.x, at.y, at.z);

        // One that disappears takes its hunt with it.
        var second = new Hunt(helper, 3);
        second.wound(second.hunter, CorvalithBody.BODY, 30);
        helper.assertTrue(Hunts.of(second.beast) != null, "reserved");
        second.beast.discard();
        helper.assertTrue(book(helper).huntBy(second.hunter.player.getUUID()) == null, "no hunt without a beast");
        second.hunter.leave();
        hunt.end();
    }

    @GameTest(template = "room")
    public static void theHuntOutlivesASave(GameTestHelper helper) {
        var hunt = new Hunt(helper, 3);
        var friend = hunter(helper, 6, "saved-friend");
        together(helper, hunt.hunter, friend);
        hunt.wound(hunt.hunter, CorvalithBody.BODY, 30);
        hunt.beast.tick();
        var access = helper.getLevel().registryAccess();
        HuntBook loaded = HuntBook.load(book(helper).save(new CompoundTag(), access), access);
        var kept = loaded.huntOf(hunt.beast.getUUID());
        helper.assertTrue(kept != null && kept.has(friend.player.getUUID()) && kept.rewarded().equals(List.of(hunt.hunter.player.getUUID())), "hunt");
        helper.assertValueEqual(loaded.party(friend.player.getUUID()), book(helper).party(friend.player.getUUID()), "party");
        helper.assertValueEqual(loaded.hunter(friend.player.getUUID()).name(), "saved-friend", "name");

        var saved = hunt.beast.saveWithoutId(new CompoundTag());
        saved.putString("id", "wyverncraft:corvalith");
        Corvalith same = (Corvalith) EntityType.loadEntityRecursive(saved, helper.getLevel(), entity -> entity);
        helper.assertValueEqual(same.home(), hunt.beast.home(), "home");
        helper.assertTrue(Hunts.of(same) == Hunts.of(hunt.beast), "the same hunt");
        // Its hunters gave up while it was not loaded.
        hunt.hunter.command("hunt abandon");
        friend.command("hunt abandon");
        hunt.beast.discard();
        helper.getLevel().addFreshEntity(same);
        same.tick();
        helper.assertValueEqual(same.getHealth(), 500f, "it finds out when it loads");
        same.discard();
        friend.leave();
        hunt.end();
    }

    // Territory

    @GameTest(template = "room")
    public static void itStaysOnItsTerritory(GameTestHelper helper) {
        var hunt = new Hunt(helper, 3);
        hunt.beast.tick();
        BlockPos home = hunt.beast.home();
        helper.assertValueEqual(home, hunt.beast.blockPosition(), "home");
        var player = hunt.hunter.player;
        var at = player.position();
        hunt.beast.setTarget(player);
        player.teleportTo(at.x + Territory.LIMIT + 2, at.y, at.z);
        hunt.wound(hunt.hunter, CorvalithBody.BODY, 40);
        helper.assertValueEqual(hunt.beast.getHealth(), 500f, "nothing hurts it from outside");
        helper.assertTrue(Hunts.of(hunt.beast) == null, "nor reserves it");
        hunt.beast.tick();
        helper.assertTrue(hunt.beast.getTarget() == null, "it lets go");
        hunt.beast.tick();
        helper.assertFalse(hunt.beast.isReturning(), "it was at home already");

        // Lured to the edge: it goes back, and does not turn round before it is there.
        hunt.beast.setPos(home.getX() + Territory.LIMIT + 1, hunt.beast.getY(), home.getZ());
        hunt.beast.setTarget(player);
        hunt.beast.tick();
        helper.assertTrue(hunt.beast.isReturning(), "goes home");
        player.teleportTo(at.x, at.y, at.z);
        helper.assertFalse(hunt.beast.canAttack(player), "nobody stops it");
        hunt.beast.setPos(home.getX() + Territory.LIMIT - 5, hunt.beast.getY(), home.getZ());
        hunt.beast.tick();
        helper.assertTrue(hunt.beast.isReturning(), "still far");
        hunt.beast.setPos(home.getX() + Territory.HOME - 5, hunt.beast.getY(), home.getZ());
        hunt.beast.tick();
        helper.assertFalse(hunt.beast.isReturning(), "home");
        helper.assertTrue(hunt.beast.canAttack(player), "ready again");
        helper.assertValueEqual(hunt.beast.home(), home, "its home does not move");
        hunt.end();
    }

    // Parties

    @GameTest(template = "room")
    public static void aPartyHasALeaderAndEightHuntersAtMost(GameTestHelper helper) {
        var leader = hunter(helper, 4, "party-leader");
        var book = book(helper);
        List<TestHunter> others = new ArrayList<>();
        for (int i = 1; i < Party.MOST; i++) {
            others.add(hunter(helper, 1 + i % 7, "party-" + i));
        }
        var ninth = hunter(helper, 4, "party-ninth");
        ServerPlayer first = others.getFirst().player;
        leader.command("hunt invite party-1");
        var told = others.getFirst().payloads(HuntBookChanged.class).getLast();
        helper.assertValueEqual(told.invitedBy(), "party-leader", "the invited one knows");
        helper.assertTrue(book.party(first.getUUID()) == null, "not yet");
        others.getFirst().command("hunt decline");
        helper.assertTrue(book.party(leader.player.getUUID()) == null, "declined");
        helper.assertTrue(Parties.accept(first).isPresent(), "nothing to accept any more");

        together(helper, leader, others.toArray(TestHunter[]::new));
        helper.assertValueEqual(book.party(leader.player.getUUID()).members().size(), Party.MOST, "hunters");
        helper.assertTrue(Parties.invite(leader.player, ninth.player).isPresent(), "the ninth is refused");
        helper.assertTrue(Parties.invite(first, ninth.player).isPresent(), "only the leader invites");
        helper.assertTrue(Parties.dismiss(first, "party-2").isPresent(), "only the leader dismisses");
        helper.assertTrue(Parties.invite(ninth.player, first).isPresent(), "already in a party");

        leader.command("hunt dismiss party-2");
        helper.assertTrue(book.party(others.get(1).player.getUUID()) == null, "dismissed");
        leader.command("hunt promote party-1");
        helper.assertValueEqual(book.party(leader.player.getUUID()).leader(), first.getUUID(), "leader");
        others.getFirst().command("hunt leave");
        helper.assertValueEqual(book.party(leader.player.getUUID()).leader(), leader.player.getUUID(), "the next one leads");
        for (int i = 2; i < others.size(); i++) others.get(i).command("hunt leave");
        helper.assertTrue(book.party(leader.player.getUUID()) == null, "a party of one is no party");
        others.forEach(TestHunter::leave);
        ninth.leave();
        leader.succeed();
    }
}
