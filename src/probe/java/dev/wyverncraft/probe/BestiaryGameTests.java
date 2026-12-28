package dev.wyverncraft.probe;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.beast.Beasts;
import dev.wyverncraft.bestiary.BeastPage.Source;
import dev.wyverncraft.bestiary.Bestiary;
import dev.wyverncraft.bestiary.Materials;
import dev.wyverncraft.bestiary.rules.Observation;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/** Watching the beasts through the binoculars, on the bare ground of the world. Each test plays the ticks itself. */
@GameTestHolder(Wyverncraft.ID)
@PrefixGameTestTemplate(false)
public final class BestiaryGameTests {
    private static Mob beast(GameTestHelper helper, EntityType<? extends Mob> type, BlockPos ground) {
        Mob beast = type.create(helper.getLevel());
        beast.setNoAi(true);
        beast.moveTo(ground.getX() + 0.5, ground.getY(), ground.getZ() + 0.5, 0, 0);
        helper.getLevel().addFreshEntity(beast);
        beast.tick();
        return beast;
    }

    /** With the binoculars in front of the eyes. */
    private static TestHunter watcher(GameTestHelper helper, BlockPos ground) {
        var hunter = new TestHunter(helper, new BlockPos(4, 2, 1));
        hunter.player.teleportTo(helper.getLevel(), ground.getX() + 0.5, ground.getY(), ground.getZ() + 30, 180, 0);
        hunter.player.setItemInHand(InteractionHand.MAIN_HAND, Bestiary.BINOCULARS.toStack());
        hunter.player.gameMode.useItem(hunter.player, helper.getLevel(), hunter.player.getMainHandItem(), InteractionHand.MAIN_HAND);
        helper.assertTrue(hunter.player.isUsingItem() && hunter.player.isScoping(), "looks through them");
        return hunter;
    }

    private static void watch(TestHunter hunter, Vec3 at, int ticks) {
        for (int i = 0; i < ticks; i++) {
            hunter.player.lookAt(Anchor.EYES, at);
            // The level counts them, not the player.
            hunter.player.tickCount++;
            hunter.ticks(1);
        }
    }

    @GameTest(template = "room", timeoutTicks = 200)
    public static void fiveSecondsPutABeastInTheBestiary(GameTestHelper helper) {
        BeastSpawningGameTests.at(helper, 20000, 14000, ground -> {
            for (EntityType<? extends Mob> type : List.of(Beasts.CORVALITH.get(), Beasts.BLOODCLAW.get(), Beasts.GALEVOLT.get())) {
                var hunter = watcher(helper, ground);
                var beast = beast(helper, type, ground);
                Vec3 middle = beast.getBoundingBox().getCenter(), sky = middle.add(0, 200, 0);
                watch(hunter, middle, Observation.NEEDED / 2);
                watch(hunter, sky, 40);
                watch(hunter, middle, Observation.NEEDED - 5);
                helper.assertFalse(Bestiary.knows(hunter.player, type), "it left the view for too long: " + type);
                watch(hunter, sky, 5);
                watch(hunter, middle, 10);
                helper.assertTrue(Bestiary.knows(hunter.player, type), "long enough: " + type);
                beast.discard();
                hunter.leave();
            }
        });
    }

    @GameTest(template = "room", timeoutTicks = 200)
    public static void onlyThroughTheBinoculars(GameTestHelper helper) {
        BeastSpawningGameTests.at(helper, 20000, 14400, ground -> {
            var hunter = watcher(helper, ground);
            var beast = beast(helper, Beasts.CORVALITH.get(), ground);
            hunter.player.stopUsingItem();
            watch(hunter, beast.getBoundingBox().getCenter(), 2 * Observation.NEEDED);
            helper.assertFalse(Bestiary.knows(hunter.player, beast.getType()), "with the naked eye");
            beast.discard();
            hunter.leave();
        });
    }

    @GameTest(template = "room")
    public static void theBestiaryIsSaved(GameTestHelper helper) {
        var hunter = new TestHunter(helper, new BlockPos(4, 2, 1));
        Bestiary.discover(hunter.player, Beasts.GALEVOLT.get());
        CompoundTag saved = hunter.player.saveWithoutId(new CompoundTag());
        hunter.leave();
        var back = new TestHunter(helper, new BlockPos(4, 2, 1), "back");
        helper.assertFalse(Bestiary.knows(back.player, Beasts.GALEVOLT.get()), "each player has their own");
        back.player.load(saved);
        helper.assertTrue(Bestiary.knows(back.player, Beasts.GALEVOLT.get()) && !Bestiary.knows(back.player, Beasts.CORVALITH.get()), "what was written");
        back.leave();
        helper.succeed();
    }

    @GameTest(template = "room")
    public static void theMaterialsComeFromTheLootTables(GameTestHelper helper) {
        var hunter = new TestHunter(helper, new BlockPos(4, 2, 1));
        var found = Materials.of(hunter.player, Beasts.CORVALITH.get());
        var shard = found.stream().filter(material -> material.item() == Beasts.CREST_SHARD.get()).findFirst().orElseThrow();
        helper.assertValueEqual(shard.sources(), List.of(new Source("head", 100, 1, 2), new Source(Source.CARVING, 10, 1, 1)), "the head first, then the body");
        helper.assertValueEqual(found.getFirst().item(), Beasts.FEATHER.get(), "the most common first");
        helper.assertValueEqual(found.getLast().sources().getLast().percent(), 100, "the feathers of the game last");
        for (EntityType<?> type : List.of(Beasts.BLOODCLAW.get(), Beasts.GALEVOLT.get())) {
            helper.assertValueEqual(Materials.of(hunter.player, type).size(), 6, "materials of " + type);
        }
        hunter.leave();
        helper.succeed();
    }
}
