package dev.wyverncraft.probe;

import com.mojang.blaze3d.platform.InputConstants;
import dev.wyverncraft.HunterData;
import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.api.WeaponFamilies;
import dev.wyverncraft.beast.CreaturePart;
import dev.wyverncraft.beast.rules.SparringMove;
import dev.wyverncraft.combat.Combat;
import dev.wyverncraft.combat.rules.Stance;
import dev.wyverncraft.content.Greatswords;
import dev.wyverncraft.damage.Weapons;
import dev.wyverncraft.dummy.DamageShown;
import dev.wyverncraft.dummy.SparringDummy;
import dev.wyverncraft.equipment.Equipment;
import dev.wyverncraft.equipment.HunterSlot;
import dev.wyverncraft.equipment.Place;
import dev.wyverncraft.net.ElementImpact;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ComputeFovModifierEvent;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** The hunter presses the real keys and mouse buttons for every move. The watcher checks that it sees all of it. */
@EventBusSubscriber(modid = Wyverncraft.ID, value = Dist.CLIENT)
final class ProbeClient {
    private static final String ROLE = System.getProperty("wyverncraft.probe", "");
    /** Without the stances that only last a moment between two others. */
    private static final List<String> EXPECTED = List.of("SHEATHED",
            // Drawn by a click that stays down
            "DRAWING", "charge", "cleave", "DRAWN",
            // Main combo
            "charge", "cleave", "heavy_charge", "heavy_cleave", "last_charge", "mountainfall", "DRAWN",
            // Three right clicks
            "sweep", "tackle", "bound", "DRAWN",
            // Both buttons
            "upswing_charge", "upswing", "DRAWN",
            // Guard and kick, then a perfect guard and its answer
            "GUARDING", "kick", "GUARDING", "DRAWN",
            "GUARDING", "last_charge", "mountainfall", "DRAWN",
            // Sheathed, inventory, drawn by a tap, tackle out of a charge, roll, sheathed
            "SHEATHING", "SHEATHED", "DRAWING", "cleave", "DRAWN",
            "charge", "tackle", "heavy_charge", "heavy_cleave", "DRAWN",
            "ROLLING", "DRAWN", "SHEATHING", "SHEATHED",
            // Wakes the sparring dummy, then guards its first blow
            "DRAWING", "cleave", "DRAWN", "GUARDING", "DRAWN",
            // Three heavy blows: thrown, behind the guard, through with a tackle
            "DOWNED", "DRAWN", "GUARDING", "DRAWN", "charge", "tackle", "DRAWN");
    private static final List<SparringMove> EXPECTED_MOVES = List.of(SparringMove.SLAM, SparringMove.SLAM, SparringMove.SPIN,
            SparringMove.SLAM, SparringMove.CRUSH, SparringMove.CRUSH, SparringMove.CRUSH);
    private static final int MOMENT = 4;
    /** Tap; three cleaves at level 1; sweep, tackle, bound; upswing at level 1; kick; mountainfall; tap; tackle, heavy cleave held too long. */
    private static final List<Float> EXPECTED_HEALTH =
            List.of(1000f, 990f, 974f, 954f, 922f, 915f, 910f, 895f, 876f, 874f, 856f, 846f, 841f, 811f);
    /** The tap of the ember greatsword that wakes the dummy: what both clients are told about it. */
    private static final String EXPECTED_BLOW = "HEAD SEVERING 75.0: 16.2 + 5.7 FIRE, NONE";
    private static final List<String> BLOWS = Collections.synchronizedList(new ArrayList<>());
    private static final List<String> SEEN = new ArrayList<>();
    private static final List<Float> HEALTH = new ArrayList<>();
    private static final List<SparringMove> MOVES = new ArrayList<>();
    private static SparringMove lastMove;
    private static boolean gateOpened;
    private static int together, sinceChange;
    private static Vec3 rollFrom, chargedFrom, thrownFrom;
    private static float healthBefore;
    private static int released;

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (ROLE.isEmpty() || mc.level == null || mc.player == null) return;
        AbstractClientPlayer other = mc.level.players().stream().filter(p -> p != mc.player).findFirst().orElse(null);
        if (other == null) {
            if (ROLE.equals("hunter") && together > 0) mc.stop();
            return;
        }
        if (together++ == 0) listen(mc);
        AbstractClientPlayer hunter = ROLE.equals("hunter") ? mc.player : other;
        if (ROLE.equals("hunter")) pressKeys();
        else useCreativeInventory(mc);
        follow(mc, hunter);
        if (!ROLE.equals("watcher")) return;
        if (SEEN.equals(EXPECTED) && HEALTH.equals(EXPECTED_HEALTH) && MOVES.equals(EXPECTED_MOVES) && isBlowRight() && lastMove == null && gateOpened && sinceChange > 20) {
            Wyverncraft.LOGGER.info("PROBE PASS");
            mc.stop();
        } else if (together > 1950) {
            Wyverncraft.LOGGER.error("PROBE FAIL: saw {}, health {}, moves {}, blows {}, gate opened: {}", SEEN, HEALTH, MOVES, BLOWS, gateOpened);
            mc.stop();
        }
    }

    private static void pressKeys() {
        var mc = Minecraft.getInstance();
        // The answer to the first click takes a variable time: let go once the charge has begun.
        if (together > 120 && together < 170 && Combat.get(mc.player).stance() == Stance.CHARGING && Combat.get(mc.player).ticks() == 6) {
            mouse(0, false);
        }
        var options = mc.options;
        switch (together) {
            case 60 -> {
                mc.setWindowActive(true);
                mouse(1, true);
            }
            case 61 -> mouse(1, false);
            case 75 -> check(Equipment.weapon(mc.player).is(Greatswords.HUNTERS_GREATSWORD) && mc.player.getMainHandItem().isEmpty(), "equipped from the hand");
            case 120 -> {
                mouse(0, true);
            }
            // Main combo. The next click comes early and stays down.
            case 180 -> mouse(0, true);
            case 182 -> {
                chargedFrom = mc.player.position();
                options.keyUp.setDown(true);
                options.keyJump.setDown(true);
            }
            case 190 -> {
                options.keyUp.setDown(false);
                options.keyJump.setDown(false);
                check(mc.player.position().distanceTo(chargedFrom) < 0.01, "no step nor jump while charging");
            }
            case 195 -> mouse(0, false);
            case 200 -> mouse(0, true);
            case 226 -> mouse(0, false);
            case 236 -> mouse(0, true);
            // The button stays down, only the screen ends this charge.
            case 262 -> mc.setScreen(new ChatScreen(""));
            case 275 -> {
                mc.setScreen(null);
                mouse(0, false);
            }
            // Nothing of this may move anything, here or on the server.
            case 300 -> {
                check(Equipment.weapon(mc.level.players().stream().filter(p -> p != mc.player).findFirst().orElseThrow()).is(Greatswords.TIDE_GREATSWORD),
                        "knows the weapon of the other player");
                press(GLFW.GLFW_KEY_5);
                press(GLFW.GLFW_KEY_F);
                press(GLFW.GLFW_KEY_Q);
                call(MouseHandler.class, mc.mouseHandler, "onScroll", new Class<?>[] {long.class, double.class, double.class}, mc.getWindow().getWindow(), 0.0, -1.0);
            }
            case 303 -> check(isHotbarUntouched(mc), "locked hotbar");
            // As if another mod did it.
            case 304 -> mc.player.getInventory().selected = 6;
            case 318 -> check(isHotbarUntouched(mc), "the server gives the slot back");
            // Three right clicks, the last two a little too early.
            case 330, 339, 350 -> mouse(1, true);
            case 332, 341, 352 -> mouse(1, false);
            case 400 -> mouse(0, true);
            case 401 -> mouse(1, true);
            case 417 -> mouse(1, false);
            case 419 -> mouse(0, false);
            case 460 -> key(GLFW.GLFW_KEY_R, true);
            case 475 -> mouse(0, true);
            case 477 -> mouse(0, false);
            case 505 -> key(GLFW.GLFW_KEY_R, false);
            // The server strikes a perfect blow at this guard.
            case 530 -> key(GLFW.GLFW_KEY_R, true);
            case 542 -> {
                check(Combat.get(mc.player).opening() > 0, "the client knows about its perfect guard");
                mouse(0, true);
            }
            case 547 -> key(GLFW.GLFW_KEY_R, false);
            case 550 -> mouse(0, false);
            case 615, 645, 926 -> press(GLFW.GLFW_KEY_E);
            // On the back, the items work again.
            case 635 -> press(GLFW.GLFW_KEY_3);
            case 637 -> mouse(1, true);
            case 638 -> mouse(1, false);
            case 643 -> {
                check(mc.screen == null, "sheathing does not open the inventory");
                check(mc.player.getMainHandItem().getCount() == 15, "threw a snowball: " + mc.player.getMainHandItem());
            }
            case 650 -> {
                var sheathe = Arrays.stream(options.keyMappings).filter(key -> key.getName().equals("key.wyverncraft.sheathe")).findFirst().get();
                check(sheathe.getKey().equals(options.keyInventory.getKey()) && !sheathe.same(options.keyInventory)
                        && !options.keyInventory.same(sheathe) && options.keyInventory.same(options.keyInventory), "no false key conflict");
                check(mc.screen instanceof InventoryScreen, "the inventory opens with the weapon on the back");
                mc.setScreen(null);
            }
            case 651, 1015 -> press(GLFW.GLFW_KEY_1);
            // A bare hand digs. It only draws when no block is aimed at.
            case 653 -> mc.player.setXRot(80);
            case 654 -> mouse(0, true);
            case 657 -> {
                check(mc.gameMode.isDestroying() && Combat.get(mc.player).stance() == Stance.SHEATHED, "digs with the bare hand");
                mouse(0, false);
                mc.player.setXRot(0);
            }
            case 660 -> mouse(0, true);
            case 661 -> mouse(0, false);
            // Held through a tackle: charges again. Held until the forced release: does not.
            case 704 -> mouse(0, true);
            case 714 -> mouse(1, true);
            case 716 -> mouse(1, false);
            case 845 -> mouse(0, false);
            // Now there is a gate in front instead of the golem.
            case 875 -> mouse(1, true);
            case 877 -> mouse(1, false);
            // Walk while asking for a sprint, then roll to the right.
            case 885 -> {
                options.keyDown.setDown(true);
                options.keySprint.setDown(true);
            }
            case 895 -> {
                check(!mc.player.isSprinting(), "no sprint with the weapon out");
                options.keyDown.setDown(false);
                options.keySprint.setDown(false);
            }
            case 903 -> options.keyRight.setDown(true);
            case 905 -> press(GLFW.GLFW_KEY_LEFT_ALT);
            case 909 -> options.keyRight.setDown(false);
            // The stone in the main hand, held down.
            case 946 -> press(GLFW.GLFW_KEY_2);
            case 949 -> {
                check(Weapons.edgeLost(Equipment.weapon(mc.player)) == 100, "a worn weapon on the back");
                mouse(1, true);
            }
            case 1014 -> {
                mouse(1, false);
                check(Weapons.edgeLost(Equipment.weapon(mc.player)) == 0, "the client knows that its weapon is sharp");
            }
            case 1018 -> mouse(0, true);
            case 1019 -> mouse(0, false);
            case 1050 -> check(Weapons.edgeLost(Equipment.weapon(mc.player)) == 1, "the client knows that its weapon is worn");
            case 1051 -> check(isBlowRight(), "the details of its blow: " + BLOWS);
            default -> {}
        }
    }

    private static boolean isHotbarUntouched(Minecraft mc) {
        var inventory = mc.player.getInventory();
        return inventory.selected == 0 && inventory.getItem(0).isEmpty() && inventory.offhand.getFirst().is(Items.TORCH);
    }

    /** The other player is in creative mode: its weapon goes in and out of the slot, and ends in it. */
    private static void useCreativeInventory(Minecraft mc) {
        if (together == 20) {
            mc.setScreen(new CreativeModeInventoryScreen(mc.player, mc.player.connection.enabledFeatures(), false));
        }
        if (!(mc.screen instanceof CreativeModeInventoryScreen screen)) return;
        int weapon = HunterSlot.in(mc.player.inventoryMenu, Place.WEAPON).index;
        switch (together) {
            case 22 -> call(CreativeModeInventoryScreen.class, screen, "selectTab", new Class<?>[] {CreativeModeTab.class},
                    BuiltInRegistries.CREATIVE_MODE_TAB.get(CreativeModeTabs.INVENTORY));
            case 25 -> click(screen, 36, 0, ClickType.QUICK_MOVE);
            case 35 -> {
                checkCreative(mc, 1, 0, "equipped by a shift-click");
                click(screen, weapon, 0, ClickType.PICKUP);
            }
            case 40 -> click(screen, 20, 0, ClickType.PICKUP);
            case 50 -> {
                checkCreative(mc, 0, 1, "taken out");
                click(screen, 20, 0, ClickType.PICKUP);
                click(screen, weapon, 0, ClickType.PICKUP);
                click(screen, weapon, 3, ClickType.SWAP);
            }
            case 60 -> {
                checkCreative(mc, 0, 1, "swapped with a number key");
                click(screen, weapon, 3, ClickType.SWAP);
            }
            case 70 -> {
                checkCreative(mc, 1, 0, "swapped again");
                mc.setScreen(null);
            }
            default -> {}
        }
    }

    private static void click(CreativeModeInventoryScreen screen, int slot, int button, ClickType type) {
        call(CreativeModeInventoryScreen.class, screen, "slotClicked", new Class<?>[] {Slot.class, int.class, int.class, ClickType.class},
                screen.getMenu().slots.get(slot), slot, button, type);
    }

    private static void checkCreative(Minecraft mc, int equipped, int carried, String what) {
        int inSlot = WeaponFamilies.isWeapon(Equipment.weapon(mc.player)) ? 1 : 0;
        long all = mc.player.inventoryMenu.slots.stream().filter(slot -> WeaponFamilies.isWeapon(slot.getItem())).count();
        Wyverncraft.LOGGER.info("PROBE watcher {}: {}, {} of {} in the slot", inSlot == equipped && all == equipped + carried ? "ok" : "FAIL", what, inSlot, all);
    }

    /** Reads what the server says without touching what the game does with it. */
    private static void listen(Minecraft mc) {
        mc.getConnection().getConnection().channel().pipeline().addBefore("packet_handler", "probe", new ChannelInboundHandlerAdapter() {
            @Override
            public void channelRead(ChannelHandlerContext context, Object message) throws Exception {
                if (message instanceof ClientboundCustomPayloadPacket packet) {
                    if (packet.payload() instanceof DamageShown blow) {
                        BLOWS.add(blow.part() + " " + blow.physicalType() + " " + blow.zone() + ": " + blow.physical() + " + " + blow.elemental()
                                + " " + blow.element() + ", " + blow.critical());
                    } else if (packet.payload() instanceof ElementImpact impact) {
                        BLOWS.add(impact.element() + " " + impact.strong());
                    }
                }
                super.channelRead(context, message);
            }
        });
    }

    /** The other blow is a tackle, without fire. */
    private static boolean isBlowRight() {
        return BLOWS.contains(EXPECTED_BLOW) && Collections.frequency(BLOWS, "FIRE true") == 1;
    }

    private static void spar(Minecraft mc, AbstractClientPlayer hunter, SparringDummy dummy) {
        var move = dummy.move();
        int ticks = (int) dummy.moveTicks(0);
        if (move != lastMove) {
            lastMove = move;
            if (move != null) MOVES.add(move);
            Wyverncraft.LOGGER.info("PROBE {} sees the dummy play {} at tick {}, game time {}", ROLE, move, ticks, mc.level.getGameTime());
        }
        if (move != null && (ticks == 12 || ticks == move.move().hitsFrom() - 1 || ticks == move.move().hitsTo() + 2)) {
            Screenshot.grab(mc.gameDirectory, ROLE + "-dummy-" + MOVES.size() + "-" + move + "-" + ticks + ".png", mc.getMainRenderTarget(), text -> {});
        }
        if (!ROLE.equals("hunter")) return;
        // The blows before this one pushed the hunter away: it walks back.
        if (MOVES.size() >= 5) {
            mc.options.keyUp.setDown(Combat.get(mc.player).stance() == Stance.DRAWN && (move == null || ticks < 28) && hunter.distanceTo(dummy) > 2.5);
        }
        if (Combat.get(mc.player).stance() == Stance.DOWNED) lieDown(mc);
        if (released == mc.player.tickCount) mouse(0, false);
        if (move == null) return;
        if (move == SparringMove.CRUSH) heavy(mc, hunter, dummy, ticks);
        if (MOVES.size() == 1) {
            switch (ticks) {
                case 21 -> key(GLFW.GLFW_KEY_R, true);
                case 30 -> {
                    check(Combat.get(mc.player).opening() > 0, "perfect guard against the dummy");
                    check(hunter.getHealth() == hunter.getMaxHealth(), "not hurt behind the guard");
                }
                case 38 -> key(GLFW.GLFW_KEY_R, false);
                default -> {}
            }
        } else if (MOVES.size() == 2 && ticks == 30) {
            check(hunter.getHealth() < hunter.getMaxHealth(), "hurt without a guard");
        } else if (MOVES.size() == 2 && ticks == 10) {
            check(mc.crosshairPickEntity instanceof CreaturePart<?>, "aims at a part: " + mc.crosshairPickEntity);
        }
    }

    /** Everything is pressed on the ground. None of it may do anything, then or later. */
    private static void lieDown(Minecraft mc) {
        switch (sinceChange) {
            case 3 -> check(mc.screen == null, "inventory closed by the throw");
            case 12 -> mouse(0, true);
            case 14 -> mouse(1, true);
            case 16 -> mouse(1, false);
            case 20 -> mc.options.keyJump.setDown(true);
            case 25 -> mc.options.keyJump.setDown(false);
            case 34 -> press(GLFW.GLFW_KEY_LEFT_ALT);
            default -> {}
        }
        // The left button is still down when the hunter is up again.
        if (Combat.get(mc.player).ticks() == 43) released = mc.player.tickCount + 6;
    }

    private static void heavy(Minecraft mc, AbstractClientPlayer hunter, SparringDummy dummy, int ticks) {
        int time = MOVES.size();
        if (ticks == 1) Wyverncraft.LOGGER.info("PROBE hunter {} blocks away", hunter.distanceTo(dummy));
        if (ticks == 38) healthBefore = hunter.getHealth();
        if (ticks == 44) {
            float lost = healthBefore - hunter.getHealth();
            // Players heal at most once meanwhile in a peaceful world.
            float expected = time == 5 ? 12 : time == 6 ? 3.6f : 6;
            String doing = time == 5 ? "DOWNED" : time == 6 ? "GUARDING" : "tackle";
            check(lost <= expected + 0.01 && lost > expected - 1.1 && doing(mc.player).equals(doing),
                    "heavy blow " + time + ": lost " + lost + ", " + doing(mc.player));
        }
        if (time == 5 && ticks == 36) mc.setScreen(new InventoryScreen(mc.player));
        if (time == 6 && ticks == 28) key(GLFW.GLFW_KEY_R, true);
        if (time == 6 && ticks == 56) key(GLFW.GLFW_KEY_R, false);
        if (time == 7 && ticks == 28) mouse(0, true);
        if (time == 7 && ticks == 35) mouse(1, true);
        if (time == 7 && ticks == 36) {
            mouse(1, false);
            mouse(0, false);
        }
    }

    private static void check(boolean right, String what) {
        Wyverncraft.LOGGER.info("PROBE hunter {}: {}", right ? "ok" : "FAIL", what);
    }

    private static void key(int key, boolean down) {
        if (down) press(key);
        KeyMapping.set(InputConstants.Type.KEYSYM.getOrCreate(key), down);
    }

    /** Goes through the same method as a real click. */
    private static void mouse(int button, boolean down) {
        var mc = Minecraft.getInstance();
        call(MouseHandler.class, mc.mouseHandler, "onPress", new Class<?>[] {long.class, int.class, int.class, int.class},
                mc.getWindow().getWindow(), button, down ? 1 : 0, 0);
    }

    private static void call(Class<?> owner, Object target, String name, Class<?>[] types, Object... values) {
        try {
            var method = owner.getDeclaredMethod(name, types);
            method.setAccessible(true);
            method.invoke(target, values);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onFov(ComputeFovModifierEvent event) {
        float zoom = event.getNewFovModifier();
        if (ROLE.equals("hunter") && !(Math.abs(zoom - 1) < 0.02)) {
            Wyverncraft.LOGGER.error("PROBE FAIL: field of view x{} while {}", zoom, Combat.get(event.getPlayer()).stance());
        }
    }

    private static void press(int key) {
        KeyMapping.click(InputConstants.Type.KEYSYM.getOrCreate(key));
    }

    /** The attack or the charge by its name, or the stance. */
    private static String doing(AbstractClientPlayer hunter) {
        var state = Combat.get(hunter);
        return state.move().isEmpty() ? state.stance().name() : state.move();
    }

    private static void follow(Minecraft mc, AbstractClientPlayer hunter) {
        for (var golem : mc.level.getEntitiesOfClass(IronGolem.class, hunter.getBoundingBox().inflate(8))) {
            if (HEALTH.isEmpty() || HEALTH.getLast() != golem.getHealth()) {
                HEALTH.add(golem.getHealth());
                Wyverncraft.LOGGER.info("PROBE {} sees the golem at {} health", ROLE, golem.getHealth());
            }
        }
        var gate = mc.level.getBlockState(ProbeServer.gateInFrontOf(hunter));
        if (!gateOpened && gate.getBlock() instanceof FenceGateBlock && gate.getValue(FenceGateBlock.OPEN)) {
            gateOpened = true;
            Wyverncraft.LOGGER.info("PROBE {} sees the gate open", ROLE);
        }
        mc.level.getEntitiesOfClass(SparringDummy.class, hunter.getBoundingBox().inflate(8), dummy -> true)
                .stream().findFirst().ifPresent(dummy -> spar(mc, hunter, dummy));
        Stance stance = Combat.get(hunter).stance();
        String doing = doing(hunter);
        if (SEEN.isEmpty() || !SEEN.getLast().equals(doing)) {
            if (!SEEN.isEmpty() && sinceChange <= MOMENT && List.of("DRAWN", "charge", "heavy_charge", "last_charge").contains(SEEN.getLast())) {
                SEEN.removeLast();
            }
            SEEN.add(doing);
            sinceChange = 0;
            Wyverncraft.LOGGER.info("PROBE {} sees {} at x={}, stamina {}", ROLE, doing, hunter.getX(), Combat.get(hunter).stamina().current());
            if (rollFrom != null && (stance == Stance.SHEATHING || stance == Stance.ROLLING)) {
                double rolled = rollFrom.distanceTo(hunter.position());
                boolean right = Math.abs(rolled - 3) < 0.5;
                Wyverncraft.LOGGER.info("PROBE {} {}: rolled {} blocks", ROLE, right ? "ok" : "FAIL", rolled);
            }
        }
        if (stance == Stance.ROLLING && sinceChange == 0) rollFrom = hunter.position();
        if (stance == Stance.DOWNED && sinceChange == 0) thrownFrom = hunter.position();
        if (stance == Stance.DOWNED && sinceChange == 40) {
            double thrown = thrownFrom.distanceTo(hunter.position());
            Wyverncraft.LOGGER.info("PROBE {} {}: thrown {} blocks, body at {}", ROLE, Math.abs(thrown - 3) < 0.6 ? "ok" : "FAIL", thrown,
                    hunter.getData(HunterData.SWING).yaw());
        }
        if (sinceChange == 3 && SEEN.size() > 1) {
            var weapon = Equipment.weapon(hunter);
            boolean inHand = !weapon.isEmpty() && hunter.getMainHandItem() == weapon;
            if (weapon.isEmpty() || inHand != Equipment.isHotbarLocked(hunter) || inHand == (stance == Stance.SHEATHED)) {
                Wyverncraft.LOGGER.error("PROBE {} FAIL: {} with {} equipped, {} in the hand", ROLE, stance, weapon, hunter.getMainHandItem());
            }
        }
        if (stance == Stance.DOWNED && List.of(15, 30, 40).contains(sinceChange) || sinceChange == 5 || sinceChange == 16) Screenshot.grab(mc.gameDirectory, ROLE + "-" + SEEN.size() + "-" + doing + "-" + sinceChange + ".png",
                mc.getMainRenderTarget(), text -> {});
        sinceChange++;
    }
}
