package dev.wyverncraft.probe;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.combat.Combat;
import dev.wyverncraft.combat.rules.CombatAction;
import dev.wyverncraft.combat.rules.CombatRules;
import dev.wyverncraft.combat.rules.CombatState;
import dev.wyverncraft.combat.rules.Stamina;
import dev.wyverncraft.combat.rules.Stance;
import dev.wyverncraft.content.Greatswords;
import dev.wyverncraft.net.StanceChanged;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Wyverncraft.ID)
@PrefixGameTestTemplate(false)
public final class DrawGameTests {
    private static final BlockPos CENTER = new BlockPos(4, 2, 4);

    private static TestHunter drawn(GameTestHelper helper) {
        var hunter = new TestHunter(helper, CENTER);
        helper.assertTrue(Combat.tryStart(hunter.player, CombatAction.DRAW), "must draw");
        hunter.ticks(CombatRules.DRAW_TICKS);
        assertStance(helper, hunter, Stance.DRAWN);
        hunter.packets();
        return hunter;
    }

    private static void assertStance(GameTestHelper helper, TestHunter hunter, Stance expected) {
        helper.assertValueEqual(Combat.get(hunter.player).stance(), expected, "stance");
    }

    private static double speed(TestHunter hunter) {
        return hunter.player.getAttributeValue(Attributes.MOVEMENT_SPEED);
    }

    private static void assertPutAway(GameTestHelper helper, TestHunter hunter, double normalSpeed) {
        assertStance(helper, hunter, Stance.SHEATHED);
        helper.assertValueEqual(speed(hunter), normalSpeed, "speed once sheathed");
    }

    @GameTest(template = "room")
    public static void drawsThenSheathes(GameTestHelper helper) {
        var hunter = new TestHunter(helper, CENTER);
        double normal = speed(hunter);
        helper.assertFalse(Combat.tryStart(hunter.player, CombatAction.SHEATHE), "nothing to sheathe");
        helper.assertTrue(Combat.tryStart(hunter.player, CombatAction.DRAW), "must draw");
        helper.assertFalse(Combat.tryStart(hunter.player, CombatAction.DRAW), "already drawing");
        hunter.ticks(CombatRules.DRAW_TICKS - 1);
        assertStance(helper, hunter, Stance.DRAWING);
        hunter.ticks(1);
        assertStance(helper, hunter, Stance.DRAWN);
        helper.assertTrue(Math.abs(speed(hunter) / normal - CombatRules.DRAWN_SPEED) < 1e-6, "drawn speed");
        helper.assertTrue(Combat.tryStart(hunter.player, CombatAction.SHEATHE), "must sheathe");
        hunter.ticks(CombatRules.SHEATHE_TICKS - 1);
        assertStance(helper, hunter, Stance.SHEATHING);
        hunter.ticks(1);
        assertPutAway(helper, hunter, normal);
        helper.assertValueEqual(hunter.packets(), 4, "one packet per stance");
        hunter.ticks(50);
        helper.assertValueEqual(hunter.packets(), 0, "packets while resting");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void onlyAbleHuntersDraw(GameTestHelper helper) {
        var hunter = new TestHunter(helper, CENTER);
        hunter.equip(ItemStack.EMPTY);
        hunter.player.setItemInHand(InteractionHand.MAIN_HAND, Greatswords.HUNTERS_GREATSWORD.toStack());
        helper.assertFalse(Combat.tryStart(hunter.player, CombatAction.DRAW), "a weapon in the hand is luggage");
        hunter.equip(Greatswords.HUNTERS_GREATSWORD.toStack());
        hunter.player.setGameMode(GameType.SPECTATOR);
        helper.assertFalse(Combat.tryStart(hunter.player, CombatAction.DRAW), "spectators do not fight");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void unequippingPutsAwayAndKeepsStamina(GameTestHelper helper) {
        var hunter = new TestHunter(helper, CENTER);
        double normal = speed(hunter);
        Combat.store(hunter.player, new CombatState(Stance.SHEATHED, 0, new Stamina(10), false));
        Combat.tryStart(hunter.player, CombatAction.DRAW);
        hunter.ticks(3);
        float stamina = hunter.stamina();
        hunter.packets();
        hunter.equip(ItemStack.EMPTY);
        assertPutAway(helper, hunter, normal);
        helper.assertValueEqual(hunter.stamina(), stamina, "stamina");
        helper.assertValueEqual(hunter.packets(), 1, "packets for the change");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void deathPutsAway(GameTestHelper helper) {
        var hunter = drawn(helper);
        hunter.player.kill();
        hunter.ticks(1);
        assertStance(helper, hunter, Stance.SHEATHED);
        helper.assertFalse(hunter.player.getAttribute(Attributes.MOVEMENT_SPEED).hasModifier(Combat.SPEED_MODIFIER), "stale modifier");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void dimensionChangePutsAway(GameTestHelper helper) {
        var hunter = drawn(helper);
        NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerChangedDimensionEvent(hunter.player, Level.OVERWORLD, Level.NETHER));
        assertPutAway(helper, hunter, hunter.player.getAttributeBaseValue(Attributes.MOVEMENT_SPEED));
        helper.assertValueEqual(hunter.payloads(StanceChanged.class).size(), 1, "packets for the new client entity");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void newWatchersLearnTheStance(GameTestHelper helper) {
        var hunter = drawn(helper);
        var watcher = new TestHunter(helper, new BlockPos(2, 2, 2));
        NeoForge.EVENT_BUS.post(new PlayerEvent.StartTracking(watcher.player, hunter.player));
        helper.assertValueEqual(watcher.packets(), 2, "packets about an armed hunter: its weapon and its stance");
        watcher.equip(ItemStack.EMPTY);
        NeoForge.EVENT_BUS.post(new PlayerEvent.StartTracking(hunter.player, watcher.player));
        helper.assertValueEqual(hunter.packets(), 0, "packets about a resting player");
        watcher.leave();
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void logoutSavesNothing(GameTestHelper helper) {
        var hunter = drawn(helper);
        String saved = hunter.player.saveWithoutId(new CompoundTag()).toString();
        helper.assertFalse(saved.contains(Combat.SPEED_MODIFIER.toString()), "the modifier must not be saved");
        helper.assertFalse(saved.contains("wyverncraft:combat"), "the state must not be saved");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void handsAreBusyWhileDrawn(GameTestHelper helper) {
        var hunter = new TestHunter(helper, CENTER);
        var player = hunter.player;
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
        player.startUsingItem(InteractionHand.OFF_HAND);
        Combat.tryStart(player, CombatAction.DRAW);
        helper.assertFalse(player.isUsingItem(), "drawing lowers the shield");
        player.gameMode.useItem(player, player.level(), player.getOffhandItem(), InteractionHand.OFF_HAND);
        helper.assertFalse(player.isUsingItem(), "no shield while the weapon is out");
        player.setSprinting(true);
        hunter.ticks(1);
        helper.assertFalse(player.isSprinting(), "no sprint while the weapon is out");
        var pig = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(4, 2, 5));
        player.attack(pig);
        helper.assertValueEqual(pig.getHealth(), pig.getMaxHealth(), "health of the attacked pig");
        var floor = helper.absolutePos(new BlockPos(4, 1, 4));
        helper.assertTrue(CommonHooks.onLeftClickBlock(player, floor, Direction.UP,
                ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK).isCanceled(), "no mining");
        helper.assertFalse(CommonHooks.onRightClickBlock(player, InteractionHand.MAIN_HAND, floor,
                new BlockHitResult(floor.getCenter(), Direction.UP, floor, false)).isCanceled(), "blocks stay usable");
        hunter.succeed();
    }

    @GameTest(template = "room", batch = "cost")
    public static void tickCost(GameTestHelper helper) {
        var hunter = new TestHunter(helper, CENTER);
        double resting = nanosPerTick(hunter);
        Combat.tryStart(hunter.player, CombatAction.DRAW);
        hunter.ticks(CombatRules.DRAW_TICKS);
        assertStance(helper, hunter, Stance.DRAWN);
        double drawn = nanosPerTick(hunter);
        Wyverncraft.LOGGER.info("COST per player and tick: resting {} ns, drawn {} ns",
                String.format("%.1f", resting), String.format("%.1f", drawn));
        helper.assertTrue(drawn < 10_000, "far too slow");
        hunter.succeed();
    }

    private static double nanosPerTick(TestHunter hunter) {
        int rounds = 1_000_000;
        double best = Double.MAX_VALUE;
        for (int run = 0; run < 5; run++) {
            long start = System.nanoTime();
            for (int i = 0; i < rounds; i++) {
                Combat.tick(hunter.player);
            }
            best = Math.min(best, (System.nanoTime() - start) / (double) rounds);
        }
        return best;
    }
}
