package dev.wyverncraft.probe;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.beast.BeastPart;
import dev.wyverncraft.beast.Beasts;
import dev.wyverncraft.beast.Corvalith;
import dev.wyverncraft.beast.CorvalithBody;
import dev.wyverncraft.beast.CorvalithPoses;
import dev.wyverncraft.beast.CorvalithTail;
import dev.wyverncraft.beast.CreaturePart;
import dev.wyverncraft.beast.carving.CarveRequest;
import dev.wyverncraft.beast.carving.Carving;
import dev.wyverncraft.beast.carving.CarvingChanged;
import dev.wyverncraft.beast.rules.CorvalithMove;
import dev.wyverncraft.combat.Combat;
import dev.wyverncraft.combat.rules.CombatAction;
import dev.wyverncraft.probe.CorvalithGameTests.Hunt;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/** What breaks on a Corvalith, what it leaves, and who gets it. */
@GameTestHolder(Wyverncraft.ID)
@PrefixGameTestTemplate(false)
public final class CarvingGameTests {
    private static int count(TestHunter hunter) {
        int count = 0;
        for (var material : Beasts.MATERIALS) {
            count += hunter.player.getInventory().countItem(material.get());
        }
        return count;
    }

    private static <T extends Entity> List<T> around(Hunt hunt, Class<T> kind) {
        return hunt.helper.getLevel().getEntitiesOfClass(kind, hunt.beast.getBoundingBox().inflate(9));
    }

    private static <T extends Entity> T reloaded(Hunt hunt, T entity) {
        var saved = new CompoundTag();
        hunt.helper.assertTrue(entity.save(saved), "must be saved");
        entity.discard();
        @SuppressWarnings("unchecked") T loaded = (T) EntityType.loadEntityRecursive(saved, hunt.helper.getLevel(), each -> each);
        hunt.helper.assertTrue(hunt.helper.getLevel().addFreshEntity(loaded), "must be back in the world");
        return loaded;
    }

    /** Another one, who stands there. */
    private static TestHunter another(GameTestHelper helper, int x, int z) {
        return new TestHunter(helper, new BlockPos(x, 2, z));
    }

    // Breaking

    @GameTest(template = "room")
    public static void aBrokenPartPaysEveryHunterWhoHurtIt(GameTestHelper helper) {
        for (BeastPart part : new BeastPart[] {CorvalithBody.HEAD, CorvalithBody.LEFT_LEG, CorvalithBody.RIGHT_LEG}) {
            var hunt = new Hunt(helper, 4);
            TestHunter friend = another(helper, 2, 2), idle = another(helper, 6, 2), stranger = another(helper, 5, 2);
            HuntGameTests.together(helper, hunt.hunter, friend, idle);
            hunt.wound(stranger, CorvalithBody.BODY, 5);
            hunt.wound(friend, CorvalithBody.BODY, 5);
            hunt.wound(hunt.hunter, part, part.strength() - 1);
            helper.assertValueEqual(count(hunt.hunter), 0, "nothing yet");
            helper.assertFalse(hunt.beast.isBroken(part), "not yet");
            hunt.wound(hunt.hunter, part, 5);
            helper.assertTrue(hunt.beast.isBroken(part), part + " must be broken");
            helper.assertValueEqual(hunt.beast.move(), part == CorvalithBody.HEAD ? CorvalithMove.STAGGER : CorvalithMove.TOPPLE, "move");
            helper.assertTrue(count(hunt.hunter) > 0, "the one who broke it");
            helper.assertTrue(count(friend) > 0, "whoever hurt it, even elsewhere");
            helper.assertValueEqual(count(idle), 0, "whoever only looked");
            helper.assertValueEqual(count(stranger), 0, "whoever does not take part in the hunt");
            helper.assertTrue(around(hunt, ItemEntity.class).isEmpty(), "nothing on the ground");
            for (BeastPart other : CorvalithBody.SPECIES.parts()) {
                helper.assertTrue(other == part || !hunt.beast.isBroken(other), "only " + part + ", not " + other);
            }
            int had = count(hunt.hunter);
            hunt.wound(hunt.hunter, part, 100);
            helper.assertValueEqual(count(hunt.hunter), had, "only once");
            hunt.beast = reloaded(hunt, hunt.beast);
            helper.assertTrue(hunt.beast.isBroken(part), "still broken once loaded");
            hunt.beast.discard();
            friend.leave();
            idle.leave();
            stranger.leave();
            hunt.hunter.leave();
        }
        helper.succeed();
    }

    @GameTest(template = "room")
    public static void aFullInventoryLetsItFallAtTheFeet(GameTestHelper helper) {
        var hunt = new Hunt(helper, 4);
        var items = hunt.hunter.player.getInventory().items;
        for (int i = 0; i < items.size(); i++) items.set(i, new ItemStack(Items.DIRT, 64));
        hunt.wound(hunt.hunter, CorvalithBody.HEAD, CorvalithBody.HEAD.strength() + 1);
        helper.assertValueEqual(count(hunt.hunter), 0, "no room");
        var fallen = helper.getLevel().getEntitiesOfClass(ItemEntity.class, hunt.hunter.player.getBoundingBox().inflate(1.5));
        helper.assertTrue(fallen.stream().anyMatch(item -> item.getItem().is(Beasts.CREST_SHARD.get())), "at their feet");
        fallen.forEach(Entity::discard);
        hunt.end();
    }

    @GameTest(template = "room")
    public static void aBrokenLegThrowsItDownForAWhile(GameTestHelper helper) {
        var hunt = new Hunt(helper, 4);
        double up = hunt.beast.position(CorvalithBody.HEAD).y;
        hunt.wound(hunt.hunter, CorvalithBody.LEFT_LEG, CorvalithBody.LEFT_LEG.strength());
        hunt.ticks(40);
        helper.assertTrue(hunt.beast.position(CorvalithBody.HEAD).y < up - 1.5, "its head is on the ground: " + hunt.beast.position(CorvalithBody.HEAD).y);
        hunt.wound(hunt.hunter, CorvalithBody.HEAD, CorvalithBody.HEAD.strength());
        helper.assertValueEqual(hunt.beast.move(), CorvalithMove.TOPPLE, "it does not get up to stagger");
        helper.assertValueEqual(hunt.loss(), 0f, "it hurts nobody meanwhile");
        hunt.ticks(CorvalithMove.TOPPLE.move().ticks() - 40);
        helper.assertTrue(hunt.beast.move() == null, "up again");
        helper.assertTrue(hunt.beast.isLimping(), "it limps");
        hunt.end();
    }

    // The tail

    @GameTest(template = "room", skyAccess = true)
    public static void theSeveredTailIsCarvedByEach(GameTestHelper helper) {
        var hunt = new Hunt(helper, 4);
        hunt.beast.setHeight(6.5f);
        TestHunter friend = another(helper, 3, 2), stranger = another(helper, 5, 2);
        HuntGameTests.together(helper, hunt.hunter, friend);
        hunt.wound(hunt.hunter, CorvalithBody.TAIL, CorvalithBody.TAIL.strength());
        helper.assertTrue(hunt.beast.isTailBroken(), "severed");
        helper.assertValueEqual(count(hunt.hunter), 0, "what it gives is on the tail");
        var tails = around(hunt, CorvalithTail.class);
        helper.assertValueEqual(tails.size(), 1, "tails");
        CorvalithTail tail = tails.getFirst();
        helper.assertValueEqual(tail.getScale(), hunt.beast.getScale(), "as big as its owner");
        hunt.beast.discard();
        tail.moveTo(hunt.hunter.player.position().add(0, 1.5, 1.8));
        for (int i = 0; i < 40; i++) tail.tick();
        helper.assertTrue(tail.onGround(), "lies on the ground");
        helper.assertFalse(tail.hurt(hunt.hunter.player.damageSources().playerAttack(hunt.hunter.player), 50), "cannot be hurt");
        sheathe(hunt.hunter);
        carve(helper, hunt.hunter, tail);
        int got = hunt.hunter.player.getInventory().countItem(Beasts.TAIL_CRYSTAL.get());
        helper.assertTrue(got > 0, "crystals");
        tail = reloaded(hunt, tail);
        helper.assertTrue(Math.abs(tail.getScale() - 6.5f / 5.8f) < 1e-3, "same size once loaded");
        carve(helper, hunt.hunter, tail);
        helper.assertValueEqual(hunt.hunter.player.getInventory().countItem(Beasts.TAIL_CRYSTAL.get()), got, "one carving each, even once loaded");
        carve(helper, friend, tail);
        helper.assertTrue(friend.player.getInventory().countItem(Beasts.TAIL_CRYSTAL.get()) > 0, "the other one has their own");
        carve(helper, stranger, tail);
        helper.assertValueEqual(stranger.player.getInventory().countItem(Beasts.TAIL_CRYSTAL.get()), 0, "nothing for who does not hunt it");
        friend.leave();
        stranger.leave();
        tail.discard();
        hunt.hunter.succeed();
    }

    @GameTest(template = "room")
    public static void theTailStaysAsLongAsItMust(GameTestHelper helper) {
        for (boolean dies : new boolean[] {false, true}) {
            var hunt = new Hunt(helper, 4);
            hunt.wound(hunt.hunter, CorvalithBody.TAIL, CorvalithBody.TAIL.strength());
            var tail = around(hunt, CorvalithTail.class).getFirst();
            if (dies) hunt.beast.kill();
            int stays = 0;
            while (!tail.isRemoved() && stays < 20000) {
                tail.tick();
                stays++;
            }
            helper.assertValueEqual(stays, dies ? CorvalithPoses.POSES.deathTicks() + CorvalithBody.SPECIES.corpseTicks() + Corvalith.FADE_TICKS : 6000,
                    "ticks, owner " + (dies ? "dead" : "alive"));
            hunt.beast.discard();
            hunt.hunter.leave();
        }
        helper.succeed();
    }

    // The body

    private static Hunt killed(GameTestHelper helper, double distance) {
        var hunt = new Hunt(helper, distance);
        hunt.beast.setHealth(1);
        hunt.wound(hunt.hunter, CorvalithBody.BODY, 10);
        helper.assertTrue(hunt.beast.isDeadOrDying(), "must be dead");
        for (int i = 0; i < CorvalithPoses.POSES.deathTicks() + 1; i++) hunt.beast.tick();
        sheathe(hunt.hunter);
        return hunt;
    }

    private static void sheathe(TestHunter hunter) {
        Combat.tryStart(hunter.player, CombatAction.SHEATHE);
        hunter.ticks(20);
        hunter.packets();
    }

    /** Holds the key for the time of one carving. */
    private static void carve(GameTestHelper helper, TestHunter hunter, Entity target) {
        Carving.answer(hunter.player, new CarveRequest(target.getId(), true));
        hunter.ticks(Carving.TICKS + 1);
    }

    @GameTest(template = "room")
    public static void eachHunterCarvesTheBodyThreeTimes(GameTestHelper helper) {
        var hunt = killed(helper, 3.2);
        helper.assertTrue(around(hunt, ItemEntity.class).isEmpty(), "nothing on the ground");
        helper.assertFalse(around(hunt, ExperienceOrb.class).isEmpty(), "experience at its death");
        around(hunt, ExperienceOrb.class).forEach(Entity::discard);
        for (int i = 1; i <= CorvalithBody.SPECIES.carvings(); i++) {
            int before = count(hunt.hunter);
            carve(helper, hunt.hunter, hunt.beast);
            helper.assertTrue(count(hunt.hunter) > before, "carving " + i);
            var told = hunt.hunter.payloads(CarvingChanged.class);
            helper.assertValueEqual(told.getLast(), new CarvingChanged(hunt.beast.getId(), CorvalithBody.SPECIES.carvings() - i, false), "told");
        }
        int all = count(hunt.hunter);
        hunt.beast = reloaded(hunt, hunt.beast);
        hunt.beast.tick();
        helper.assertTrue(hunt.beast.isDeadOrDying() && hunt.beast.isCarvable(), "still a body once loaded");
        carve(helper, hunt.hunter, hunt.beast);
        helper.assertValueEqual(count(hunt.hunter), all, "nothing left, even once loaded");
        var friend = another(helper, 3, 2);
        for (int i = 0; i < 5; i++) carve(helper, friend, hunt.beast);
        helper.assertTrue(count(friend) >= CorvalithBody.SPECIES.carvings(), "the other one has their own");
        helper.assertValueEqual(hunt.beast.carvings().left(friend.player.getUUID()), 0, "left to the other one");
        helper.assertTrue(around(hunt, ItemEntity.class).isEmpty() && around(hunt, ExperienceOrb.class).isEmpty(), "loading gives nothing again");
        friend.leave();
        hunt.end();
    }

    @GameTest(template = "room")
    public static void carvingIsInterrupted(GameTestHelper helper) {
        var hunt = killed(helper, 3.2);
        var hunter = hunt.hunter;
        var player = hunter.player;
        // Hurt.
        Carving.answer(player, new CarveRequest(hunt.beast.getId(), true));
        hunter.ticks(Carving.TICKS - 5);
        player.hurt(player.damageSources().generic(), 2);
        hunter.ticks(10);
        helper.assertValueEqual(count(hunter), 0, "hurt");
        helper.assertFalse(hunter.payloads(CarvingChanged.class).getLast().running(), "told");
        // Moving away.
        Carving.answer(player, new CarveRequest(hunt.beast.getId(), true));
        hunter.ticks(Carving.TICKS - 5);
        Vec3 before = player.position();
        player.moveTo(before.x + 1.3, before.y, before.z);
        hunter.ticks(10);
        helper.assertValueEqual(count(hunter), 0, "moved away");
        player.moveTo(before);
        // The key goes up.
        Carving.answer(player, new CarveRequest(hunt.beast.getId(), true));
        hunter.ticks(Carving.TICKS - 5);
        Carving.answer(player, new CarveRequest(hunt.beast.getId(), false));
        hunter.ticks(10);
        helper.assertValueEqual(count(hunter), 0, "let go");
        // The same request again and again does not start it over, nor makes it faster.
        for (int i = 0; i < Carving.TICKS - 1; i++) {
            Carving.answer(player, new CarveRequest(hunt.beast.getId(), true));
            hunter.ticks(1);
        }
        helper.assertValueEqual(count(hunter), 0, "not before its time");
        hunter.ticks(1);
        helper.assertTrue(count(hunter) > 0, "at its time");
        // With the weapon out, or from too far.
        Combat.tryStart(player, CombatAction.DRAW);
        hunter.ticks(10);
        int had = count(hunter);
        carve(helper, hunter, hunt.beast);
        helper.assertValueEqual(count(hunter), had, "with the weapon out");
        sheathe(hunter);
        player.moveTo(before.x, before.y, before.z - 8);
        carve(helper, hunter, hunt.beast);
        helper.assertValueEqual(count(hunter), had, "from too far");
        hunt.end();
    }

    @GameTest(template = "room")
    public static void aLivingOneCannotBeCarved(GameTestHelper helper) {
        var hunt = new Hunt(helper, 3.2);
        sheathe(hunt.hunter);
        carve(helper, hunt.hunter, hunt.beast);
        helper.assertValueEqual(count(hunt.hunter), 0, "nothing");
        hunt.end();
    }

    @GameTest(template = "room")
    public static void aBodyIsInNobodysWay(GameTestHelper helper) {
        var hunt = killed(helper, 3.2);
        var player = hunt.hunter.player;
        helper.assertFalse(hunt.beast.hurt(player.damageSources().playerAttack(player), 50), "cannot be hurt");
        for (var part : hunt.beast.getParts()) {
            helper.assertFalse(part.isPickable(), "nor aimed at");
            helper.assertFalse(((CreaturePart<?>) part).hurt(player.damageSources().playerAttack(player), 50), "nor its parts");
        }
        helper.assertFalse(hunt.beast.isPushable(), "nor pushed");
        player.moveTo(hunt.beast.position());
        player.setDeltaMovement(Vec3.ZERO);
        hunt.beast.tick();
        helper.assertValueEqual(player.getDeltaMovement().horizontalDistance(), 0.0, "and pushes nobody");
        var golem = hunt.hunter.golem(4.5, 4.7);
        Combat.tryStart(player, CombatAction.DRAW);
        player.moveTo(golem.getX(), golem.getY(), golem.getZ() - 1.8, 0, 0);
        hunt.hunter.ticks(10);
        hunt.hunter.asks(CombatAction.SECONDARY);
        hunt.hunter.ticks(20);
        helper.assertTrue(golem.getHealth() < golem.getMaxHealth(), "a blade goes through it to what is alive");
        golem.discard();
        hunt.end();
    }

    @GameTest(template = "room")
    public static void theBodyFadesAwayInItsTime(GameTestHelper helper) {
        var hunt = killed(helper, 3.2);
        for (int i = CorvalithPoses.POSES.deathTicks() + 1; i < CorvalithPoses.POSES.deathTicks() + CorvalithBody.SPECIES.corpseTicks(); i++) {
            helper.assertTrue(hunt.beast.isCarvable(), "carved until its end");
            hunt.beast.tick();
        }
        helper.assertFalse(hunt.beast.isCarvable(), "too late");
        helper.assertFalse(hunt.beast.isRemoved(), "fading");
        for (int i = 0; i < Corvalith.FADE_TICKS; i++) hunt.beast.tick();
        helper.assertTrue(hunt.beast.isRemoved(), "gone");
        hunt.end();
    }

    @GameTest(template = "room", batch = "peaceful")
    public static void commandsAndPeaceStillWork(GameTestHelper helper) {
        var hunt = new Hunt(helper, 4);
        hunt.beast.kill();
        helper.assertTrue(hunt.beast.isDeadOrDying() && !hunt.beast.isRemoved(), "leaves a body");
        var server = helper.getLevel().getServer();
        var before = server.getWorldData().getDifficulty();
        server.setDifficulty(Difficulty.PEACEFUL, true);
        hunt.beast.checkDespawn();
        helper.assertFalse(hunt.beast.isRemoved(), "a body does no harm");
        hunt.beast.kill();
        helper.assertTrue(hunt.beast.isRemoved(), "the command takes the body away");
        var living = new Hunt(helper, 4);
        living.beast.checkDespawn();
        helper.assertTrue(living.beast.isRemoved(), "a living one leaves");
        server.setDifficulty(before, true);
        living.hunter.leave();
        hunt.end();
    }
}
