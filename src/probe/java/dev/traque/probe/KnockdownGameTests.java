package dev.traque.probe;

import dev.traque.Traque;
import dev.traque.combat.Combat;
import dev.traque.combat.Rolls;
import dev.traque.combat.rules.CombatAction;
import dev.traque.combat.rules.CombatRules;
import dev.traque.combat.rules.Stance;
import dev.traque.dummy.SparringDummy;
import dev.traque.net.RollRequest;
import dev.traque.net.StanceChanged;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/** Heavy blows, whoever gives them, and the time spent on the ground. */
@GameTestHolder(Traque.ID)
@PrefixGameTestTemplate(false)
public final class KnockdownGameTests {
    private static final BlockPos PLACE = new BlockPos(4, 2, 6);

    private static TestHunter hunter(GameTestHelper helper, boolean drawn) {
        var hunter = drawn ? TestHunter.drawn(helper, PLACE) : new TestHunter(helper, PLACE);
        // Too hungry to heal, so that every loss of health can be read.
        hunter.player.getFoodData().setFoodLevel(10);
        return hunter;
    }

    private static TestHunter guarding(GameTestHelper helper, int ticks) {
        var hunter = hunter(helper, true);
        helper.assertTrue(hunter.asks(CombatAction.GUARD), "must guard");
        hunter.ticks(ticks);
        hunter.packets();
        return hunter;
    }

    /** From two blocks away, that many degrees to the right of the view. Returns the health lost. */
    private static float blow(TestHunter hunter, double degrees, float damage, ResourceKey<DamageType> type) {
        var player = hunter.player;
        var from = player.position().add(Vec3.directionFromRotation(0, player.getYRot() + (float) degrees).scale(2));
        var holder = player.level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(type);
        float before = player.getHealth();
        player.hurt(new DamageSource(holder, from), damage);
        return before - player.getHealth();
    }

    private static float heavy(TestHunter hunter, float damage) {
        return blow(hunter, 0, damage, SparringDummy.CRUSHING);
    }

    private static double speed(TestHunter hunter) {
        return hunter.player.getDeltaMovement().horizontalDistance();
    }

    private static void near(GameTestHelper helper, double real, double expected, String what) {
        helper.assertTrue(Math.abs(real - expected) < 0.01, what + ": " + real + ", not " + expected);
    }

    @GameTest(template = "room")
    public static void heavyBlowsThrowEveryone(GameTestHelper helper) {
        for (String who : List.of("drawn", "charging", "sheathed", "sheathing", "empty hand", "bow")) {
            boolean out = who.equals("drawn") || who.equals("charging");
            var hunter = hunter(helper, out || who.equals("sheathing"));
            if (who.equals("charging")) hunter.asks(CombatAction.PRIMARY);
            if (who.equals("sheathing")) Combat.tryStart(hunter.player, CombatAction.SHEATHE);
            if (who.equals("empty hand")) hunter.player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            if (who.equals("bow")) hunter.player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BOW));
            helper.assertValueEqual(heavy(hunter, 10), 10f, "health lost, " + who);
            helper.assertValueEqual(hunter.stance(), Stance.DOWNED, who);
            // The push of the vanilla knockback would add 0.4.
            near(helper, speed(hunter), CombatRules.thrown(0), "one push only, " + who);
            var from = hunter.player.position();
            hunter.fight(CombatRules.DOWNED_TICKS - 1);
            helper.assertValueEqual(hunter.stance(), Stance.DOWNED, who + " until the last tick");
            hunter.fight(1);
            helper.assertValueEqual(hunter.stance(), out ? Stance.DRAWN : Stance.SHEATHED, who + " afterwards");
            var thrown = hunter.player.position().subtract(from);
            helper.assertTrue(thrown.z < -2.7 && thrown.z > -3.4 && Math.abs(thrown.x) < 0.01, "thrown by " + thrown + ", " + who);
            helper.assertTrue(hunter.player.onGround(), "on the ground");
            hunter.leave();
        }
        helper.succeed();
    }

    @GameTest(template = "room")
    public static void thrownAwayFromTheBlow(GameTestHelper helper) {
        for (int degrees : new int[] {0, 90, 180, -90}) {
            var hunter = hunter(helper, true);
            hunter.packets();
            blow(hunter, degrees, 5, SparringDummy.CRUSHING);
            var last = hunter.payloads(StanceChanged.class).getLast();
            helper.assertValueEqual(last.state().stance(), Stance.DOWNED, "message");
            near(helper, Mth.wrapDegrees(last.yaw() - degrees), 0, "the body faces the blow");
            var away = Vec3.directionFromRotation(0, degrees).scale(-1);
            helper.assertTrue(hunter.player.getDeltaMovement().multiply(1, 0, 1).normalize().dot(away) > 0.99, "away from " + degrees);
            helper.assertValueEqual(hunter.player.getYRot(), 0f, "the view does not turn");
            hunter.leave();
        }
        helper.succeed();
    }

    @GameTest(template = "room")
    public static void guardTakesPartOfAHeavyBlow(GameTestHelper helper) {
        var hunter = guarding(helper, 10);
        near(helper, heavy(hunter, 10), 3, "health lost");
        helper.assertValueEqual(hunter.stance(), Stance.GUARDING, "stance");
        helper.assertValueEqual(Combat.get(hunter.player).stamina(), 70f, "stamina for the whole blow");
        near(helper, speed(hunter), 0.4, "pushed twice as far");
        // The same blow again, on the next tick, is already paid but not harmless.
        hunter.ticks(1);
        hunter.player.invulnerableTime = 0;
        near(helper, heavy(hunter, 10), 3, "health lost again");
        helper.assertValueEqual(Combat.get(hunter.player).stamina(), 70f, "paid once");
        // From behind, there is no guard.
        hunter.player.invulnerableTime = 0;
        hunter.player.setHealth(20);
        near(helper, blow(hunter, 180, 10, SparringDummy.CRUSHING), 10, "health lost from behind");
        helper.assertValueEqual(hunter.stance(), Stance.DOWNED, "stance");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void aBrokenGuardDoesNotHelp(GameTestHelper helper) {
        var hunter = guarding(helper, 10);
        blow(hunter, 0, 25, DamageTypes.MOB_ATTACK);
        hunter.ticks(10);
        near(helper, heavy(hunter, 10), 10, "health lost");
        helper.assertValueEqual(hunter.stance(), Stance.DOWNED, "stance");
        helper.assertValueEqual(Combat.get(hunter.player).stamina(), 0f, "stamina");
        near(helper, speed(hunter), CombatRules.thrown(0), "one push only");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void aPerfectGuardStopsHeavyBlows(GameTestHelper helper) {
        var hunter = guarding(helper, 2);
        near(helper, heavy(hunter, 10), 0, "health lost");
        helper.assertValueEqual(Combat.get(hunter.player).opening(), CombatRules.OPENING_TICKS, "opening");
        helper.assertValueEqual(Combat.get(hunter.player).stamina(), 100f, "stamina");
        near(helper, speed(hunter), 0, "push");
        hunter.ticks(4);
        near(helper, heavy(hunter, 10), 0, "the same blow a little later");
        hunter.ticks(10);
        // The opening is still there, but this one is an ordinary guard.
        helper.assertTrue(Combat.get(hunter.player).opening() > 0, "still open");
        near(helper, heavy(hunter, 10), 3, "health lost to another blow");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void tacklesGoThroughHeavyBlows(GameTestHelper helper) {
        var hunter = hunter(helper, true);
        hunter.asks(CombatAction.PRIMARY);
        hunter.asks(CombatAction.SECONDARY);
        hunter.ticks(5);
        hunter.player.setDeltaMovement(Vec3.ZERO);
        near(helper, heavy(hunter, 10), 5, "health lost");
        helper.assertValueEqual(hunter.stance(), Stance.TACKLING, "stance");
        near(helper, speed(hunter), 0, "push");
        hunter.ticks(8);
        hunter.player.invulnerableTime = 0;
        near(helper, heavy(hunter, 10), 10, "health lost once the shoulder is back");
        helper.assertValueEqual(hunter.stance(), Stance.DOWNED, "stance");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void rollsAvoidHeavyBlows(GameTestHelper helper) {
        var hunter = hunter(helper, true);
        Rolls.answer(hunter.player, new RollRequest(1, 0));
        hunter.ticks(3);
        near(helper, heavy(hunter, 10), 0, "health lost");
        helper.assertValueEqual(hunter.stance(), Stance.ROLLING, "stance");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void otherBlowsDoNotThrow(GameTestHelper helper) {
        for (var type : List.of(DamageTypes.MOB_ATTACK, DamageTypes.SONIC_BOOM, SparringDummy.BLOW)) {
            var hunter = hunter(helper, true);
            near(helper, blow(hunter, 0, 5, type), 5, "health lost");
            helper.assertValueEqual(hunter.stance(), Stance.DRAWN, "stance after " + type.location());
            hunter.leave();
        }
        helper.succeed();
    }

    @GameTest(template = "room")
    public static void harmlessBlowsDoNotThrow(GameTestHelper helper) {
        var hunter = hunter(helper, true);
        heavy(hunter, 0);
        helper.assertValueEqual(hunter.stance(), Stance.DRAWN, "a blow of no strength");
        hunter.player.invulnerableTime = 0;
        blow(hunter, 0, 12, DamageTypes.MOB_ATTACK);
        near(helper, heavy(hunter, 10), 0, "health lost right after a stronger blow");
        helper.assertValueEqual(hunter.stance(), Stance.DRAWN, "right after another blow");
        hunter.player.setGameMode(GameType.CREATIVE);
        hunter.player.invulnerableTime = 0;
        heavy(hunter, 10);
        helper.assertValueEqual(hunter.stance(), Stance.DRAWN, "creative");
        hunter.player.setGameMode(GameType.SURVIVAL);
        heavy(hunter, 1000);
        helper.assertTrue(hunter.player.isDeadOrDying(), "must die");
        helper.assertTrue(hunter.stance() != Stance.DOWNED, "the dead are not thrown");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void absorbedAndSavedAreThrown(GameTestHelper helper) {
        var hunter = hunter(helper, true);
        hunter.player.getAttribute(Attributes.MAX_ABSORPTION).setBaseValue(20);
        hunter.player.setAbsorptionAmount(20);
        near(helper, heavy(hunter, 10), 0, "health lost behind the absorption");
        helper.assertValueEqual(hunter.stance(), Stance.DOWNED, "absorbed");
        hunter.leave();

        hunter = hunter(helper, true);
        hunter.player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.TOTEM_OF_UNDYING));
        heavy(hunter, 1000);
        helper.assertTrue(hunter.player.isAlive(), "saved by the totem");
        helper.assertValueEqual(hunter.stance(), Stance.DOWNED, "saved");
        near(helper, speed(hunter), CombatRules.thrown(0), "one push only");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void swimmersAndRidersAreOnlyHurt(GameTestHelper helper) {
        var hunter = hunter(helper, true);
        var pig = helper.spawnWithNoFreeWill(EntityType.PIG, new Vec3(4.5, 2, 6.5));
        helper.assertTrue(hunter.player.startRiding(pig, true), "must ride");
        near(helper, heavy(hunter, 5), 5, "health lost by a rider");
        helper.assertValueEqual(hunter.stance(), Stance.DRAWN, "riding");
        helper.assertTrue(hunter.player.isPassenger(), "still riding");
        hunter.player.stopRiding();
        pig.discard();
        hunter.leave();

        hunter = hunter(helper, true);
        helper.setBlock(PLACE, Blocks.WATER);
        hunter.ticks(2);
        helper.assertTrue(hunter.player.isInWater(), "in water");
        near(helper, heavy(hunter, 5), 5, "health lost by a swimmer");
        helper.assertValueEqual(hunter.stance(), Stance.DRAWN, "in water");
        helper.setBlock(PLACE, Blocks.AIR);
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void nothingHappensOnTheGround(GameTestHelper helper) {
        var hunter = hunter(helper, true);
        var golem = hunter.golem(4.5, 4);
        heavy(hunter, 5);
        for (int tick = 0; tick < CombatRules.DOWNED_TICKS; tick++) {
            hunter.player.invulnerableTime = 0;
            near(helper, heavy(hunter, 5) + blow(hunter, 90, 5, DamageTypes.MOB_ATTACK), 0, "health lost at " + tick);
            for (var action : CombatAction.values()) {
                helper.assertFalse(hunter.asks(action) || Combat.tryStart(hunter.player, action), action + " at " + tick);
            }
            Rolls.answer(hunter.player, new RollRequest(1, 0));
            helper.assertValueEqual(hunter.stance(), Stance.DOWNED, "stance at " + tick);
            helper.assertValueEqual(Combat.get(hunter.player).ticks(), tick, "must not start again");
            hunter.player.attack(golem);
            hunter.ticks(1);
        }
        helper.assertValueEqual(golem.getHealth(), 100f, "health of the golem");
        helper.assertValueEqual(hunter.stance(), Stance.DRAWN, "stance afterwards");
        near(helper, heavy(hunter, 5), 5, "health lost once up again");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void changingItemDoesNotHelp(GameTestHelper helper) {
        var hunter = hunter(helper, true);
        heavy(hunter, 5);
        hunter.ticks(5);
        hunter.player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        hunter.ticks(CombatRules.DOWNED_TICKS - 6);
        helper.assertValueEqual(hunter.stance(), Stance.DOWNED, "without the weapon");
        hunter.ticks(1);
        helper.assertValueEqual(hunter.stance(), Stance.SHEATHED, "afterwards");
        helper.assertFalse(Combat.get(hunter.player).armed(), "not armed");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void spectatorsAndTravellersGetUp(GameTestHelper helper) {
        var hunter = hunter(helper, true);
        heavy(hunter, 5);
        hunter.player.setGameMode(GameType.SPECTATOR);
        hunter.ticks(1);
        helper.assertValueEqual(hunter.stance(), Stance.SHEATHED, "spectator");
        hunter.leave();

        hunter = hunter(helper, true);
        heavy(hunter, 5);
        var nether = helper.getLevel().getServer().getLevel(Level.NETHER);
        hunter.player.teleportTo(nether, 0.5, 100, 0.5, 0, 0);
        helper.assertTrue(hunter.player.level() == nether, "must have left");
        helper.assertValueEqual(hunter.stance(), Stance.SHEATHED, "in another dimension");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void thrownOutOfChestsAndGlides(GameTestHelper helper) {
        var hunter = hunter(helper, true);
        hunter.player.containerMenu = ChestMenu.threeRows(1, hunter.player.getInventory());
        hunter.player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.ELYTRA));
        hunter.player.startFallFlying();
        heavy(hunter, 5);
        helper.assertTrue(hunter.player.containerMenu == hunter.player.inventoryMenu, "chest closed");
        helper.assertFalse(hunter.player.isFallFlying(), "must not glide");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void wallsStopTheThrow(GameTestHelper helper) {
        for (int x = 3; x <= 5; x++) for (int y = 2; y <= 4; y++) helper.setBlock(new BlockPos(x, y, 4), Blocks.STONE);
        var hunter = hunter(helper, true);
        heavy(hunter, 5);
        hunter.fight(CombatRules.DOWNED_TICKS);
        double z = helper.relativeVec(hunter.player.position()).z;
        near(helper, z, 5.3, "against the wall");
        for (int x = 3; x <= 5; x++) for (int y = 2; y <= 4; y++) helper.setBlock(new BlockPos(x, y, 4), Blocks.AIR);
        hunter.succeed();
    }
}
