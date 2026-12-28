package dev.wyverncraft.probe;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.beast.CreaturePart;
import dev.wyverncraft.beast.rules.BodyPart;
import dev.wyverncraft.combat.Combat;
import dev.wyverncraft.combat.Rolls;
import dev.wyverncraft.combat.rules.CombatAction;
import dev.wyverncraft.combat.rules.Stance;
import dev.wyverncraft.content.Greatswords;
import dev.wyverncraft.damage.Strike;
import dev.wyverncraft.damage.Weapons;
import dev.wyverncraft.damage.Zones;
import dev.wyverncraft.damage.rules.Blow;
import dev.wyverncraft.damage.rules.Critical;
import dev.wyverncraft.damage.rules.Element;
import dev.wyverncraft.damage.rules.PhysicalType;
import dev.wyverncraft.damage.rules.Sharpness;
import dev.wyverncraft.damage.rules.WeaponStats;
import dev.wyverncraft.dummy.DamageShown;
import dev.wyverncraft.dummy.SparringDummy;
import dev.wyverncraft.dummy.TrainingDummies;
import dev.wyverncraft.net.ElementImpact;
import dev.wyverncraft.net.RollRequest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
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
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/** Raw strength, zones, elements and affinity, from the item in the hand to the health of the target. */
@GameTestHolder(Wyverncraft.ID)
@PrefixGameTestTemplate(false)
public final class DamageGameTests {
    private static final BlockPos PLACE = new BlockPos(4, 2, 2);

    private static TestHunter drawn(GameTestHelper helper, DeferredItem<Item> weapon) {
        var hunter = new TestHunter(helper, PLACE);
        hold(hunter, weapon);
        draw(hunter);
        helper.assertValueEqual(hunter.stance(), Stance.DRAWN, "stance with " + weapon.getId());
        hunter.packets();
        return hunter;
    }

    private static void draw(TestHunter hunter) {
        Combat.tryStart(hunter.player, CombatAction.DRAW);
        hunter.ticks(10);
    }

    private static void hold(TestHunter hunter, DeferredItem<Item> weapon) {
        hunter.equip(TestHunter.yellow(weapon));
        hunter.ticks(1);
    }

    private static void change(TestHunter hunter, WeaponStats stats) {
        hunter.weapon().set(Weapons.STATS.get(), stats);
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
        Map<BodyPart, Integer> fire = Map.of(BodyPart.HEAD, 30, BodyPart.BODY, 20, BodyPart.ARM, 5);
        Map<Element, Integer> others = Map.of(Element.WATER, 5, Element.THUNDER, 15, Element.ICE, 10, Element.VOID, 0);
        for (var part : parts(dummy).values()) {
            for (var type : PhysicalType.values()) {
                for (var element : Element.values()) {
                    var weapon = new WeaponStats(100, type, Optional.of(new WeaponStats.Charge(element, 4000 / 3f)), 0);
                    var strike = Strike.of(hunter.player, weapon, Sharpness.YELLOW, new Blow(type, 1, 1), part, part.position());
                    double before = dummy.series().total();
                    dummy.invulnerableTime = 0;
                    part.hurt(strike, strike.damage.total());
                    int expected = physical.get(part.kind()) + (element == Element.FIRE ? fire.get(part.kind()) : others.get(element));
                    near(helper, dummy.series().total() - before, expected, part.kind() + " " + type + " " + element);
                }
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

    // Elements

    /** Sweep of the ember greatsword: 90 x 14 % on 50, and 30 x 0.54 on 15. */
    @GameTest(template = "room")
    public static void unknownCreaturesAreOrdinary(GameTestHelper helper) {
        var hunter = drawn(helper, Greatswords.EMBER_GREATSWORD);
        near(helper, loss(hunter, hunter.golem(4.5, 4.5), CombatAction.SECONDARY), 6.3 + 2.4, "health of the golem");
        var impacts = hunter.payloads(ElementImpact.class);
        helper.assertTrue(impacts.size() == 1 && impacts.getFirst().element() == Element.FIRE && !impacts.getFirst().strong(), "seen: " + impacts);
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void fireproofCreaturesTakeNoFire(GameTestHelper helper) {
        var hunter = drawn(helper, Greatswords.EMBER_GREATSWORD);
        var blaze = helper.spawnWithNoFreeWill(EntityType.BLAZE, new Vec3(4.5, 2, 4.5));
        blaze.setNoGravity(true);
        near(helper, loss(hunter, blaze, CombatAction.SECONDARY), 6.3, "fire on a blaze");
        helper.assertValueEqual(hunter.payloads(ElementImpact.class).size(), 0, "impacts");
        change(hunter, new WeaponStats(90, PhysicalType.SEVERING, Optional.of(new WeaponStats.Charge(Element.WATER, 400)), 0));
        near(helper, loss(hunter, blaze, CombatAction.SECONDARY), 6.3 + 2.4, "water on a blaze");
        var straw = TrainingDummies.ENTITY.get().create(helper.getLevel());
        helper.assertTrue(straw.fireImmune(), "does not burn either");
        helper.assertValueEqual(Zones.of(straw, BodyPart.BODY).of(Element.FIRE), 15f, "but it is described");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void shoulderAndFootCarryNoElement(GameTestHelper helper) {
        var hunter = drawn(helper, Greatswords.EMBER_GREATSWORD);
        var golem = hunter.golem(4.5, 4.2);
        near(helper, loss(hunter, golem, CombatAction.PRIMARY, CombatAction.SECONDARY), 4.5, "tackle");
        near(helper, loss(hunter, golem, CombatAction.GUARD, CombatAction.PRIMARY), 1.8, "kick");
        helper.assertValueEqual(hunter.payloads(ElementImpact.class).size(), 0, "impacts");
        hunter.succeed();
    }

    // Affinity

    @GameTest(template = "room")
    public static void affinityChangesThePhysicalPart(GameTestHelper helper) {
        var hunter = drawn(helper, Greatswords.KEEN_GREATSWORD);
        helper.assertValueEqual(Weapons.stats(hunter.weapon()).affinity(), 40f, "affinity of the keen greatsword");
        var golem = hunter.golem(4.5, 4.5);
        var fire = Optional.of(new WeaponStats.Charge(Element.FIRE, 400));
        change(hunter, new WeaponStats(100, PhysicalType.SEVERING, fire, 100));
        near(helper, loss(hunter, golem, CombatAction.SECONDARY), 8.8 + 2.4, "critical");
        change(hunter, new WeaponStats(100, PhysicalType.SEVERING, fire, -100));
        near(helper, loss(hunter, golem, CombatAction.SECONDARY), 5.3 + 2.4, "feeble");
        change(hunter, new WeaponStats(100, PhysicalType.SEVERING, fire, 0));
        near(helper, loss(hunter, golem, CombatAction.SECONDARY), 7 + 2.4, "neither");
        hunter.succeed();
    }

    /** Heads or tails for two golems hit by the same sweeps: sooner or later they differ. */
    @GameTest(template = "room")
    public static void eachTargetHasItsOwnLuck(GameTestHelper helper) {
        var hunter = drawn(helper, Greatswords.KEEN_GREATSWORD);
        change(hunter, new WeaponStats(100, PhysicalType.SEVERING, Optional.empty(), 50));
        var left = hunter.golem(5.6, 4.2);
        var right = hunter.golem(3.4, 4.2);
        boolean different = false;
        for (int i = 0; i < 40 && !different; i++) {
            right.setHealth(100);
            float lost = loss(hunter, left, CombatAction.SECONDARY), other = 100 - right.getHealth();
            helper.assertTrue(lost > 0 && other > 0, "both hit: " + lost + ", " + other);
            different = Math.abs(lost - other) > 1;
        }
        helper.assertTrue(different, "must not share one roll");
        hunter.succeed();
    }

    // Items

    @GameTest(template = "room")
    public static void everyGreatswordFights(GameTestHelper helper) {
        for (var weapon : Greatswords.GREATSWORDS) {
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

    @GameTest(template = "room")
    public static void anotherGreatswordIsNotDrawn(GameTestHelper helper) {
        var hunter = drawn(helper, Greatswords.HUNTERS_GREATSWORD);
        hold(hunter, Greatswords.HUNTERS_GREATSWORD);
        helper.assertValueEqual(hunter.stance(), Stance.DRAWN, "the same weapon");
        hunter.asks(CombatAction.PRIMARY);
        hold(hunter, Greatswords.EMBER_GREATSWORD);
        helper.assertValueEqual(hunter.stance(), Stance.SHEATHED, "another one in the middle of a charge");
        helper.assertFalse(hunter.asks(CombatAction.RELEASE), "the charge is lost");
        var golem = hunter.golem(4.5, 4.5);
        hold(hunter, Greatswords.HUNTERS_GREATSWORD);
        Combat.tryStart(hunter.player, CombatAction.DRAW);
        hunter.ticks(10);
        hunter.asks(CombatAction.SECONDARY);
        hunter.ticks(2);
        hold(hunter, Greatswords.EMBER_GREATSWORD);
        hunter.ticks(20);
        helper.assertValueEqual(golem.getHealth(), 100f, "health after a blow that changed weapon");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void commandsCanChangeTheStats(GameTestHelper helper) {
        var hunter = drawn(helper, Greatswords.HUNTERS_GREATSWORD);
        var golem = hunter.golem(4.5, 4.5);
        String replace = "item replace entity @s weapon.mainhand with wyverncraft:hunters_greatsword";
        hunter.command(replace + "[wyverncraft:weapon_stats={raw:200,type:\"piercing\",affinity:-500},wyverncraft:edge=[0,0,99],!wyverncraft:armour]");
        helper.assertValueEqual(Weapons.stats(hunter.weapon()),
                new WeaponStats(200, PhysicalType.PIERCING, Optional.empty(), -100), "stats");
        draw(hunter);
        near(helper, loss(hunter, golem, CombatAction.SECONDARY), 10.5, "a stronger, clumsy one");
        for (String wrong : List.of("{raw:-1}", "{raw:1e60}", "{raw:NaN}", "{raw:5,element:{type:\"steam\",value:3}}", "{}")) {
            hunter.command(replace + "[wyverncraft:weapon_stats=" + wrong + "]");
            helper.assertValueEqual(Weapons.stats(hunter.weapon()).raw(), 200f, "after " + wrong);
        }
        hunter.command(replace + "[!wyverncraft:weapon_stats,wyverncraft:edge=[0,0,99],!wyverncraft:armour]");
        helper.assertFalse(hunter.weapon().has(Weapons.STATS.get()), "no stats left");
        draw(hunter);
        near(helper, loss(hunter, golem, CombatAction.SECONDARY), 7, "without stats");
        hunter.succeed();
    }

    // Target

    @GameTest(template = "room")
    public static void dummiesTellTheDetails(GameTestHelper helper) {
        var hunter = drawn(helper, Greatswords.EMBER_GREATSWORD);
        // The server only talks about the entities of chunks it has already sent.
        helper.getLevel().getChunkSource().move(hunter.player);
        hunter.player.connection.chunkSender.onChunkBatchReceivedByClient(64);
        helper.runAfterDelay(10, () -> {
            var dummy = dummy(helper);
            hunter.payloads(DamageShown.class);
            hunter.asks(CombatAction.PRIMARY);
            hunter.asks(CombatAction.RELEASE);
            hunter.ticks(30);
            var expected = new DamageShown(dummy.getId(), BodyPart.HEAD, PhysicalType.SEVERING, 75, 13.5f, Element.FIRE, 5.4f, Critical.NONE);
            helper.assertValueEqual(hunter.payloads(DamageShown.class), List.of(expected), "a tap on the head");
            // Armour holds back the same share of both.
            dummy.getAttribute(Attributes.ARMOR).setBaseValue(20);
            dummy.invulnerableTime = 0;
            double before = dummy.series().total();
            hunter.asks(CombatAction.PRIMARY);
            hunter.asks(CombatAction.RELEASE);
            hunter.ticks(30);
            var shown = hunter.payloads(DamageShown.class).getFirst();
            helper.assertTrue(shown.physical() < 9 && shown.physical() > 1, "armour: " + shown);
            near(helper, shown.physical() / shown.elemental(), 13.5 / 5.4, "same share");
            near(helper, shown.physical() + shown.elemental(), dummy.series().total() - before, "really dealt");
            dummy.discard();
            hunter.succeed();
        });
    }

    @GameTest(template = "room")
    public static void attackersReadTheirLuck(GameTestHelper helper) {
        var hunter = drawn(helper, Greatswords.EMBER_GREATSWORD);
        var dummy = dummy(helper);
        for (int affinity : new int[] {100, -100}) {
            hunter.weapon().set(Weapons.STATS.get(), new WeaponStats(90, PhysicalType.SEVERING, Optional.empty(), affinity));
            hunter.actionBar();
            dummy.invulnerableTime = 0;
            hunter.asks(CombatAction.PRIMARY);
            hunter.asks(CombatAction.RELEASE);
            hunter.ticks(60);
            helper.assertValueEqual(hunter.actionBar().getFirst().getString(),
                    affinity > 0 ? "Head: 16.9 cutting, critical" : "Head: 10.1 cutting, feeble", "affinity " + affinity);
        }
        dummy.discard();
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void attackersReadTheirBlow(GameTestHelper helper) {
        var hunter = drawn(helper, Greatswords.EMBER_GREATSWORD);
        var dummy = dummy(helper);
        hunter.actionBar();
        hunter.asks(CombatAction.PRIMARY);
        hunter.asks(CombatAction.RELEASE);
        hunter.ticks(30);
        var lines = hunter.actionBar();
        helper.assertValueEqual(lines.stream().map(Component::getString).toList(), List.of("Head: 13.5 cutting + 5.4 Fire"), "ember greatsword");
        dummy.invulnerableTime = 0;
        hunter.equip(ItemStack.EMPTY);
        parts(dummy).get(BodyPart.ARM).hurt(hunter.player.damageSources().playerAttack(hunter.player), 10);
        helper.assertValueEqual(hunter.actionBar().getLast().getString(), "Arm: 6 crushing", "a fist");
        dummy.discard();
        hunter.succeed();
    }

    /** For the rest of the game, it is an ordinary attack of the player. */
    @GameTest(template = "room")
    public static void killsBelongToTheHunter(GameTestHelper helper) {
        var hunter = drawn(helper, Greatswords.EMBER_GREATSWORD);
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

    /** Armour counts once, on both kinds of damage: 8.7 against 10 points. */
    @GameTest(template = "room")
    public static void armourAndThornsAnswer(GameTestHelper helper) {
        var hunter = drawn(helper, Greatswords.EMBER_GREATSWORD);
        var golem = hunter.golem(4.5, 4.5);
        golem.getAttribute(Attributes.ARMOR).setBaseValue(10);
        var spikes = new ItemStack(Items.LEATHER_CHESTPLATE);
        spikes.enchant(helper.getLevel().registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(Enchantments.THORNS), 10);
        golem.setItemSlot(EquipmentSlot.CHEST, spikes);
        // Not the health: a light sting has already healed by the end of the swing.
        var taken = Stats.CUSTOM.get(Stats.DAMAGE_TAKEN);
        int before = hunter.player.getStats().getValue(taken);
        near(helper, loss(hunter, golem, CombatAction.SECONDARY), 6.73, "behind armour");
        helper.assertTrue(hunter.player.getStats().getValue(taken) > before, "thorns must sting");
        hunter.succeed();
    }

    // Reload

    private static Path pack(MinecraftServer server) {
        return server.getWorldPath(LevelResource.DATAPACK_DIR).resolve("wyverncraft_test");
    }

    private static CompletableFuture<Void> reload(MinecraftServer server, String zones) {
        try {
            Path data = pack(server).resolve("data/wyverncraft/data_maps/entity_type");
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
        var good = reload(server, "{\"severing\": 90, \"ice\": 45}");
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(good.isDone(), "reloading")).thenExecute(() -> {
            helper.assertFalse(good.isCompletedExceptionally(), "must reload");
            helper.assertValueEqual(Zones.of(cow, BodyPart.HEAD).of(PhysicalType.SEVERING), 90f, "zone of a part that is not described");
            helper.assertValueEqual(Zones.of(cow, BodyPart.BODY).of(Element.ICE), 45f, "ice");
            helper.assertValueEqual(Zones.of(cow, BodyPart.BODY).of(Element.FIRE), 0f, "an element that is not described");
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
