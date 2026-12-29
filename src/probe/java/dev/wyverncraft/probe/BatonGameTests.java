package dev.wyverncraft.probe;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.beast.BeastCondition;
import dev.wyverncraft.beast.Beasts;
import dev.wyverncraft.beast.GreatBeast;
import dev.wyverncraft.beast.SeveredPart;
import dev.wyverncraft.beast.baton.BatonChange;
import dev.wyverncraft.beast.Sight;
import dev.wyverncraft.beast.baton.BatonOrder;
import dev.wyverncraft.beast.baton.BeastBaton;
import dev.wyverncraft.beast.rules.BeastAction;
import dev.wyverncraft.beast.rules.GalevoltMove;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/** The orders of the baton, on the bare ground of the world. Each test plays the ticks itself. */
@GameTestHolder(Wyverncraft.ID)
@PrefixGameTestTemplate(false)
public final class BatonGameTests {
    private static <B extends GreatBeast<?, ?>> B beast(GameTestHelper helper, EntityType<B> type, BlockPos ground) {
        B beast = type.create(helper.getLevel());
        beast.moveTo(ground.getX() + 0.5, ground.getY(), ground.getZ() + 0.5, 0, 0);
        helper.getLevel().addFreshEntity(beast);
        play(beast, 3);
        return beast;
    }

    private static void play(GreatBeast<?, ?> beast, int ticks) {
        for (int i = 0; i < ticks; i++) {
            beast.tickCount++;
            beast.setOldPosAndRot();
            beast.tick();
        }
    }

    /** Whatever it was doing, wherever it was, and without anybody to fight. */
    @GameTest(template = "room", timeoutTicks = 200)
    public static void everyBeastDoesEveryMoveItIsTold(GameTestHelper helper) {
        BeastSpawningGameTests.at(helper, 20000, 12400, ground -> {
            for (var type : List.of(Beasts.CORVALITH.get(), Beasts.BLOODCLAW.get(), Beasts.GALEVOLT.get())) {
                var beast = beast(helper, type, ground);
                List<? extends BeastAction> moves = beast.species().moves();
                for (int i = 0; i < moves.size(); i++) {
                    beast.direct(true, false, i);
                    play(beast, 12);
                    helper.assertTrue(beast.move() == moves.get(i), type + " " + moves.get(i) + ", but " + beast.move());
                }
                beast.direct(true, false, 0);
                play(beast, 200);
                var there = beast.position();
                for (int i = 0; i < 200; i++) {
                    play(beast, 1);
                    helper.assertTrue(beast.move() == null, "it waits, but " + beast.move());
                }
                helper.assertTrue(beast.position().distanceTo(there) < 0.5, type + " stays there");
                beast.direct(false, true, 0);
                int begins = 0;
                for (int i = 0; i < 400; i++) {
                    boolean waited = beast.move() == null;
                    play(beast, 1);
                    if (waited && beast.move() == moves.getFirst()) begins++;
                }
                helper.assertTrue(begins >= 2, type + " again and again, " + begins);
                beast.discard();
            }
        });
    }

    @GameTest(template = "room", timeoutTicks = 200)
    public static void theGalevoltGoesWhereItsMoveBegins(GameTestHelper helper) {
        BeastSpawningGameTests.at(helper, 20000, 12800, ground -> {
            var beast = beast(helper, Beasts.GALEVOLT.get(), ground);
            beast.direct(true, false, GalevoltMove.AIR_BEAM.ordinal());
            play(beast, 100);
            helper.assertTrue(beast.isAirborne() && beast.getY() > ground.getY() + 6 && beast.beamEnd() != null, "its beam, from the sky");
            play(beast, 200);
            double high = beast.getY();
            play(beast, 100);
            helper.assertTrue(beast.isAirborne() && Math.abs(beast.getY() - high) < 0.5, "it waits up there");
            beast.direct(true, false, GalevoltMove.LEFT_SLAM.ordinal());
            play(beast, 5);
            helper.assertTrue(!beast.isAirborne() && beast.getY() < ground.getY() + 0.5, "on the ground, " + beast.getY());
            beast.discard();
        });
    }

    @GameTest(template = "room", timeoutTicks = 200)
    public static void theBatonIsForOperators(GameTestHelper helper) {
        BeastSpawningGameTests.at(helper, 20000, 13200, ground -> {
            var hunter = TestHunter.drawn(helper, new BlockPos(4, 2, 1));
            var player = hunter.player;
            var beast = beast(helper, Beasts.GALEVOLT.get(), ground);
            player.teleportTo(helper.getLevel(), ground.getX() + 0.5, ground.getY(), ground.getZ() + 30, 180, -5);
            player.lookAt(Anchor.EYES, beast.getBoundingBox().getCenter());
            helper.assertTrue(Sight.beast(player, 64) == beast, "seen from far away");
            player.lookAt(Anchor.EYES, new Vec3(player.getX(), 300, player.getZ()));
            helper.assertTrue(Sight.beast(player, 64) == null, "nobody up there");
            player.setItemInHand(InteractionHand.MAIN_HAND, BeastBaton.ITEM.toStack());
            helper.assertFalse(player.hasPermissions(2), "an ordinary player");
            BeastBaton.answer(player, new BatonOrder(beast.getId(), GalevoltMove.ROAR.ordinal(), true, false));
            BeastBaton.change(player, new BatonChange(beast.getId(), BatonChange.Kind.BREAK, 0));
            BeastBaton.change(player, new BatonChange(beast.getId(), BatonChange.Kind.WOUND, 0));
            BeastBaton.change(player, new BatonChange(beast.getId(), BatonChange.Kind.CONDITION, 1));
            helper.assertFalse(beast.isWounded(), "nor to wound it");
            helper.assertTrue(beast.move() == null && !beast.isHeld(), "not for them");
            helper.assertTrue(beast.getHealth() == beast.getMaxHealth() && beast.species().parts().stream().noneMatch(beast::isBroken), "nor to break it");
            beast.discard();
            hunter.leave();
        });
    }

    @GameTest(template = "room", timeoutTicks = 200)
    public static void theBatonBreaksEveryPartAndMendsThem(GameTestHelper helper) {
        BeastSpawningGameTests.at(helper, 20000, 14800, ground -> {
            for (var type : List.of(Beasts.CORVALITH.get(), Beasts.BLOODCLAW.get(), Beasts.GALEVOLT.get())) {
                var beast = beast(helper, type, ground);
                beast.direct(true, false, BatonOrder.NONE);
                for (var part : beast.species().parts()) {
                    beast.breakNow(part);
                    helper.assertTrue(beast.isBroken(part) == part.canBreak(), type + " " + part);
                    play(beast, 5);
                }
                put(beast, "dying");
                helper.assertTrue(beast.getHealth() > 0 && beast.getHealth() <= beast.getMaxHealth() / 10, type + " has " + beast.getHealth());
                helper.assertTrue(on(beast, "dying") && !on(beast, "whole"), type + " tells it");
                put(beast, "whole");
                helper.assertTrue(on(beast, "whole") && beast.getHealth() == beast.getMaxHealth(), type + " is as new");
                helper.assertTrue(beast.species().parts().stream().noneMatch(beast::isBroken), type + " is whole");
                helper.assertTrue(helper.getLevel().getEntitiesOfClass(SeveredPart.class, beast.getBoundingBox().inflate(20)).isEmpty(), "its tail is on it");
                beast.discard();
            }
        });
    }

    @GameTest(template = "room", timeoutTicks = 200)
    public static void theBatonWoundsAnyPart(GameTestHelper helper) {
        BeastSpawningGameTests.at(helper, 20000, 18400, ground -> {
            for (var type : List.of(Beasts.CORVALITH.get(), Beasts.BLOODCLAW.get(), Beasts.GALEVOLT.get())) {
                var beast = beast(helper, type, ground);
                beast.direct(true, false, BatonOrder.NONE);
                for (var part : beast.species().parts()) {
                    beast.switchWound(part);
                    helper.assertTrue(beast.isWounded(part) && beast.wounds().stream().anyMatch(wound -> wound.part().equals(part.name())), type + " " + part);
                    play(beast, 3);
                    beast.switchWound(part);
                    helper.assertFalse(beast.isWounded(), type + " " + part + " closes");
                }
                beast.discard();
            }
        });
    }

    @GameTest(template = "room", timeoutTicks = 200)
    public static void theBatonChangesTheirMood(GameTestHelper helper) {
        BeastSpawningGameTests.at(helper, 20000, 15200, ground -> {
            for (var type : List.of(Beasts.BLOODCLAW.get(), Beasts.GALEVOLT.get())) {
                var beast = beast(helper, type, ground);
                beast.direct(true, false, BatonOrder.NONE);
                put(beast, "dying");
                for (var condition : beast.conditions()) {
                    if (condition.name().equals("whole")) continue;
                    condition.put().run();
                    // Its health calls for a fury too: it must not come on top of what was asked.
                    play(beast, 5);
                    helper.assertTrue(condition.now().getAsBoolean(), type + " " + condition.name());
                }
                helper.assertTrue(beast.report().size() >= 5, "all is written");
                beast.discard();
            }
        });
    }

    private static BeastCondition condition(GreatBeast<?, ?> beast, String name) {
        return beast.conditions().stream().filter(condition -> condition.name().equals(name)).findFirst().orElseThrow();
    }

    private static void put(GreatBeast<?, ?> beast, String name) {
        condition(beast, name).put().run();
    }

    private static boolean on(GreatBeast<?, ?> beast, String name) {
        return condition(beast, name).now().getAsBoolean();
    }
}
