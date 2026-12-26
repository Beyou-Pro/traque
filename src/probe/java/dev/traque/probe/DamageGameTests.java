package dev.traque.probe;

import dev.traque.Traque;
import dev.traque.beast.CreaturePart;
import dev.traque.beast.rules.BodyPart;
import dev.traque.combat.Combat;
import dev.traque.combat.Rolls;
import dev.traque.combat.rules.CombatAction;
import dev.traque.combat.rules.Stance;
import dev.traque.damage.Strike;
import dev.traque.damage.Weapons;
import dev.traque.damage.Zones;
import dev.traque.damage.rules.Blow;
import dev.traque.damage.rules.PhysicalType;
import dev.traque.damage.rules.WeaponStats;
import dev.traque.dummy.DamageShown;
import dev.traque.dummy.SparringDummy;
import dev.traque.dummy.TrainingDummies;
import dev.traque.net.RollRequest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.registries.DeferredItem;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/** Raw strength, zones, from the item in the hand to the health of the target. */
@GameTestHolder(Traque.ID)
@PrefixGameTestTemplate(false)
public final class DamageGameTests {
    private static final BlockPos PLACE = new BlockPos(4, 2, 2);

    private static TestHunter drawn(GameTestHelper helper, DeferredItem<Item> weapon) {
        var hunter = new TestHunter(helper, PLACE);
        hold(hunter, weapon);
        helper.assertTrue(Combat.tryStart(hunter.player, CombatAction.DRAW), "must draw " + weapon.getId());
        hunter.ticks(10);
        hunter.packets();
        return hunter;
    }

    private static void hold(TestHunter hunter, DeferredItem<Item> weapon) {
        hunter.player.setItemInHand(InteractionHand.MAIN_HAND, weapon.toStack());
        hunter.ticks(1);
    }

    private static SparringDummy dummy(GameTestHelper helper) {
        var dummy = TrainingDummies.SPARRING.get().create(helper.getLevel());
        var at = helper.absoluteVec(new Vec3(4.5, 2, 4.7));
        dummy.moveTo(at.x, at.y, at.z, 180, 0);
        helper.getLevel().addFreshEntity(dummy);
        return dummy;
    }

    private static Map<BodyPart, CreaturePart<?>> parts(SparringDummy dummy) {
        Map<BodyPart, CreaturePart<?>> parts = new EnumMap<>(BodyPart.class);
        for (var part : dummy.getParts()) {
            if (part instanceof CreaturePart<?> ours) parts.put(ours.kind(), ours);
        }
        return parts;
    }

    /** What one attack takes from this creature. */
    private static float loss(TestHunter hunter, LivingEntity target, CombatAction... actions) {
        target.setHealth(target.getMaxHealth());
        for (var action : actions) hunter.asks(action);
        hunter.ticks(30);
        return target.getMaxHealth() - target.getHealth();
    }

    private static void near(GameTestHelper helper, double real, double expected, String what) {
        helper.assertTrue(Math.abs(real - expected) < 0.01, what + ": " + real + ", not " + expected);
    }

    // Zones

    @GameTest(template = "room")
    public static void eachPartHasItsZones(GameTestHelper helper) {
        var hunter = new TestHunter(helper, PLACE);
        var dummy = dummy(helper);
        Map<BodyPart, Integer> physical = Map.of(BodyPart.HEAD, 75, BodyPart.BODY, 50, BodyPart.ARM, 30);
        for (var part : parts(dummy).values()) {
            for (var type : PhysicalType.values()) {
                var strike = Strike.of(hunter.player, new WeaponStats(100, type), new Blow(type, 1), part);
                double before = dummy.series().total();
                dummy.invulnerableTime = 0;
                part.hurt(strike, strike.damage.total());
                near(helper, dummy.series().total() - before, physical.get(part.kind()), part.kind() + " " + type);
            }
        }
        dummy.discard();
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void otherBlowsUseTheZonesToo(GameTestHelper helper) {
        var hunter = new TestHunter(helper, PLACE);
        var dummy = dummy(helper);
        var arrow = new Arrow(EntityType.ARROW, helper.getLevel());
        var source = hunter.player.damageSources().arrow(arrow, hunter.player);
        helper.assertValueEqual(Zones.type(source), PhysicalType.PIERCING, "an arrow");
        Map<BodyPart, Integer> expected = Map.of(BodyPart.HEAD, 15, BodyPart.BODY, 10, BodyPart.ARM, 6);
        for (var part : parts(dummy).values()) {
            double before = dummy.series().total();
            dummy.invulnerableTime = 0;
            part.hurt(source, 10);
            near(helper, dummy.series().total() - before, expected.get(part.kind()), "an arrow on " + part.kind());
        }
        var blow = hunter.player.damageSources().playerAttack(hunter.player);
        for (var item : List.of(Items.IRON_SWORD, Items.IRON_AXE, Items.STICK, Items.AIR)) {
            hunter.player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
            helper.assertValueEqual(Zones.type(blow), item == Items.IRON_SWORD || item == Items.IRON_AXE
                    ? PhysicalType.SEVERING : PhysicalType.CRUSHING, "type of " + item);
        }
        dummy.discard();
        hunter.succeed();
    }

    /** Sweep of the hunter's greatsword: 100 x 14 % on 50. */
    @GameTest(template = "room")
    public static void unknownCreaturesAreOrdinary(GameTestHelper helper) {
        var hunter = drawn(helper, Traque.HUNTERS_GREATSWORD);
        near(helper, loss(hunter, hunter.golem(4.5, 4.5), CombatAction.SECONDARY), 7, "health of the golem");
        hunter.succeed();
    }

    // Items

    @GameTest(template = "room")
    public static void everyGreatswordFights(GameTestHelper helper) {
        for (var weapon : Traque.GREATSWORDS) {
            var hunter = drawn(helper, weapon);
            String who = weapon.getId().getPath();
            helper.assertTrue(hunter.asks(CombatAction.GUARD), "guard, " + who);
            hunter.ticks(12);
            helper.assertTrue(hunter.asks(CombatAction.LOWER), "lower, " + who);
            Rolls.answer(hunter.player, new RollRequest(1, 0));
            helper.assertValueEqual(hunter.stance(), Stance.ROLLING, who);
            hunter.ticks(20);
            helper.assertTrue(hunter.asks(CombatAction.PRIMARY), "charge, " + who);
            hunter.ticks(13);
            helper.assertTrue(hunter.asks(CombatAction.RELEASE), "cleave, " + who);
            hunter.ticks(40);
            helper.assertTrue(Combat.tryStart(hunter.player, CombatAction.SHEATHE), "sheathe, " + who);
            hunter.leave();
        }
        helper.succeed();
    }

    private static void command(TestHunter hunter, String command) {
        var player = hunter.player;
        player.getServer().getCommands().performPrefixedCommand(player.createCommandSourceStack().withPermission(4).withSuppressedOutput(), command);
    }

    @GameTest(template = "room")
    public static void commandsCanChangeTheStats(GameTestHelper helper) {
        var hunter = drawn(helper, Traque.HUNTERS_GREATSWORD);
        var golem = hunter.golem(4.5, 4.5);
        String replace = "item replace entity @s weapon.mainhand with traque:hunters_greatsword";
        command(hunter, replace + "[traque:weapon_stats={raw:200,type:\"piercing\"}]");
        helper.assertValueEqual(Weapons.stats(hunter.player.getMainHandItem()),
                new WeaponStats(200, PhysicalType.PIERCING), "stats");
        near(helper, loss(hunter, golem, CombatAction.SECONDARY), 14, "a stronger one");
        for (String wrong : List.of("{raw:-1}", "{raw:1e60}", "{raw:NaN}", "{}")) {
            command(hunter, replace + "[traque:weapon_stats=" + wrong + "]");
            helper.assertValueEqual(Weapons.stats(hunter.player.getMainHandItem()).raw(), 200f, "after " + wrong);
        }
        command(hunter, replace + "[!traque:weapon_stats]");
        helper.assertFalse(hunter.player.getMainHandItem().has(Weapons.STATS.get()), "no stats left");
        near(helper, loss(hunter, golem, CombatAction.SECONDARY), 7, "without stats");
        hunter.succeed();
    }

    // Target

    @GameTest(template = "room")
    public static void dummiesTellTheDetails(GameTestHelper helper) {
        var hunter = drawn(helper, Traque.HUNTERS_GREATSWORD);
        // The server only talks about the entities of chunks it has already sent.
        helper.getLevel().getChunkSource().move(hunter.player);
        hunter.player.connection.chunkSender.onChunkBatchReceivedByClient(64);
        helper.runAfterDelay(10, () -> {
            var dummy = dummy(helper);
            hunter.payloads(DamageShown.class);
            hunter.asks(CombatAction.PRIMARY);
            hunter.asks(CombatAction.RELEASE);
            hunter.ticks(30);
            var expected = new DamageShown(dummy.getId(), BodyPart.HEAD, PhysicalType.SEVERING, 75, 15);
            helper.assertValueEqual(hunter.payloads(DamageShown.class), List.of(expected), "a tap on the head");
            // What was held back is not shown.
            dummy.getAttribute(Attributes.ARMOR).setBaseValue(20);
            dummy.invulnerableTime = 0;
            double before = dummy.series().total();
            hunter.asks(CombatAction.PRIMARY);
            hunter.asks(CombatAction.RELEASE);
            hunter.ticks(30);
            var shown = hunter.payloads(DamageShown.class).getFirst();
            helper.assertTrue(shown.damage() < 9 && shown.damage() > 1, "armour: " + shown);
            near(helper, shown.damage(), dummy.series().total() - before, "really dealt");
            dummy.discard();
            hunter.succeed();
        });
    }

    @GameTest(template = "room")
    public static void attackersReadTheirBlow(GameTestHelper helper) {
        var hunter = drawn(helper, Traque.HUNTERS_GREATSWORD);
        var dummy = dummy(helper);
        hunter.actionBar();
        hunter.asks(CombatAction.PRIMARY);
        hunter.asks(CombatAction.RELEASE);
        hunter.ticks(30);
        var lines = hunter.actionBar();
        helper.assertValueEqual(lines.stream().map(Component::getString).toList(), List.of("Head: 15 severing"), "hunter's greatsword");
        dummy.invulnerableTime = 0;
        hunter.player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        parts(dummy).get(BodyPart.ARM).hurt(hunter.player.damageSources().playerAttack(hunter.player), 10);
        helper.assertValueEqual(hunter.actionBar().getLast().getString(), "Arm: 6 crushing", "a fist");
        dummy.discard();
        hunter.succeed();
    }

    /** For the rest of the game, it is an ordinary attack of the player. */
    @GameTest(template = "room")
    public static void killsBelongToTheHunter(GameTestHelper helper) {
        var hunter = drawn(helper, Traque.HUNTERS_GREATSWORD);
        var pig = helper.spawnWithNoFreeWill(EntityType.PIG, new Vec3(4.5, 2, 4));
        var kills = Stats.CUSTOM.get(Stats.MOB_KILLS);
        int before = hunter.player.getStats().getValue(kills);
        pig.setHealth(1);
        hunter.asks(CombatAction.SECONDARY);
        hunter.ticks(20);
        helper.assertTrue(pig.isDeadOrDying(), "must die");
        helper.assertValueEqual(pig.getLastDamageSource().getEntity(), (Entity) hunter.player, "killer");
        helper.assertValueEqual(hunter.player.getStats().getValue(kills), before + 1, "kills");
        hunter.succeed();
    }

    /** 7 against 10 points. */
    @GameTest(template = "room")
    public static void armourCountsOnce(GameTestHelper helper) {
        var hunter = drawn(helper, Traque.HUNTERS_GREATSWORD);
        var golem = hunter.golem(4.5, 4.5);
        golem.getAttribute(Attributes.ARMOR).setBaseValue(10);
        near(helper, loss(hunter, golem, CombatAction.SECONDARY), 5.18, "behind armour");
        hunter.succeed();
    }

    // Reload

    private static Path pack(MinecraftServer server) {
        return server.getWorldPath(LevelResource.DATAPACK_DIR).resolve("traque_test");
    }

    private static CompletableFuture<Void> reload(MinecraftServer server, String zones) {
        try {
            Path data = pack(server).resolve("data/traque/data_maps/entity_type");
            Files.createDirectories(data);
            Files.writeString(pack(server).resolve("pack.mcmeta"), "{\"pack\": {\"pack_format\": 48, \"description\": \"test\"}}");
            Files.writeString(data.resolve("hit_zones.json"), "{\"values\": {\"minecraft:cow\": {\"body\": " + zones + "}}}");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        var packs = server.getPackRepository();
        packs.reload();
        return server.reloadResources(packs.getAvailableIds());
    }

    /** Alone in its batch: it changes the data of the whole server. */
    @GameTest(template = "room", batch = "reload", timeoutTicks = 1200)
    public static void zonesFollowAReload(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        var cow = helper.spawnWithNoFreeWill(EntityType.COW, new Vec3(4.5, 2, 4.5));
        var before = List.copyOf(server.getPackRepository().getSelectedIds());
        var dummy = dummy(helper);
        var good = reload(server, "{\"severing\": 90}");
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(good.isDone(), "reloading")).thenExecute(() -> {
            helper.assertFalse(good.isCompletedExceptionally(), "must reload");
            helper.assertValueEqual(Zones.of(cow, BodyPart.HEAD).of(PhysicalType.SEVERING), 90f, "zone of a part that is not described");
            helper.assertValueEqual(Zones.of(dummy, BodyPart.HEAD).of(PhysicalType.SEVERING), 75f, "the others stay");
        }).thenExecute(() -> {
            var wrong = reload(server, "{\"severing\": 900}");
            helper.startSequence().thenWaitUntil(() -> helper.assertTrue(wrong.isDone(), "reloading")).thenExecute(() -> {
                helper.assertFalse(wrong.isCompletedExceptionally(), "a wrong file must not stop the reload");
                helper.assertValueEqual(Zones.of(cow, BodyPart.BODY).of(PhysicalType.SEVERING), 50f, "ordinary again");
                helper.assertValueEqual(Zones.of(dummy, BodyPart.HEAD).of(PhysicalType.SEVERING), 75f, "our own file still counts");
                try (var files = Files.walk(pack(server))) {
                    files.sorted(Comparator.reverseOrder()).forEach(file -> file.toFile().delete());
                } catch (IOException e) {
                    throw new UncheckedIOException(e);
                }
                server.getPackRepository().reload();
                var last = server.reloadResources(before);
                dummy.discard();
                helper.startSequence().thenWaitUntil(() -> helper.assertTrue(last.isDone(), "reloading")).thenSucceed();
            });
        });
    }
}
