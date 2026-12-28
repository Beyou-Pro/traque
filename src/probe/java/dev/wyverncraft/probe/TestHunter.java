package dev.wyverncraft.probe;

import com.mojang.authlib.GameProfile;
import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.armour.Armour;
import dev.wyverncraft.combat.Combat;
import dev.wyverncraft.combat.Knockdowns;
import dev.wyverncraft.combat.Swings;
import dev.wyverncraft.combat.rules.CombatAction;
import dev.wyverncraft.combat.rules.CombatRules;
import dev.wyverncraft.combat.rules.GreatswordMoves;
import dev.wyverncraft.combat.rules.Move;
import dev.wyverncraft.combat.rules.Stamina;
import dev.wyverncraft.combat.rules.Stance;
import dev.wyverncraft.content.Greatswords;
import dev.wyverncraft.damage.Weapons;
import dev.wyverncraft.damage.rules.Edge;
import dev.wyverncraft.damage.rules.WeaponStats;
import dev.wyverncraft.equipment.Equipment;
import dev.wyverncraft.net.AttackRequest;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.registration.NetworkRegistry;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * A real server player with a fake connection. The test ticks it, and reads what the server sent.
 * The floor of the room is at y = 1, so players stand at y = 2.
 */
public final class TestHunter {
    private static final int SPAWN_PROTECTION_TICKS = 60;
    /** A greatsword held this long leaves by itself. */
    public static final int FORCED_RELEASE_TICKS = GreatswordMoves.MOVES.charge("charge").hold().released();

    public final ServerPlayer player;
    private final GameTestHelper helper;
    private final EmbeddedChannel channel;

    public TestHunter(GameTestHelper helper, BlockPos where) {
        this(helper, where, "test-hunter");
    }

    public TestHunter(GameTestHelper helper, BlockPos where, String name) {
        this.helper = helper;
        var cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), name), false);
        var server = helper.getLevel().getServer();
        player = new ServerPlayer(server, helper.getLevel(), cookie.gameProfile(), cookie.clientInformation());
        var connection = new Connection(PacketFlow.SERVERBOUND);
        channel = new EmbeddedChannel(connection);
        NetworkRegistry.configureMockConnection(connection);
        server.getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        var feet = helper.absoluteVec(where.getBottomCenter());
        player.teleportTo(helper.getLevel(), feet.x, feet.y, feet.z, 0, 0);
        equip(yellow(Greatswords.HUNTERS_GREATSWORD));
        for (int i = 0; i < SPAWN_PROTECTION_TICKS; i++) {
            player.tick();
        }
        ticks(3);
        helper.assertTrue(player.onGround(), "the test player must stand on the floor");
        packets();
    }

    /** Without skill, and with an edge that changes no physical damage and does not wear out. Its element is as strong as if it were green. */
    public static ItemStack yellow(DeferredItem<Item> weapon) {
        var stack = weapon.toStack();
        var stats = Weapons.stats(stack);
        stack.remove(Armour.PIECE);
        stack.set(Weapons.EDGE, new Edge(List.of(0, 0, 10000)));
        stack.set(Weapons.STATS, new WeaponStats(stats.raw(), stats.type(), stats.element()
                .map(charge -> new WeaponStats.Charge(charge.type(), charge.value() / 0.75f)), stats.affinity()));
        return stack;
    }

    /** One of our own jewels: "keen_eye" or "keen_eye_jewel_ii". */
    public static ItemStack jewel(String name) {
        return jewel(name, 1);
    }

    public static ItemStack jewel(String name, int count) {
        return new ItemStack(BuiltInRegistries.ITEM.get(Wyverncraft.id(name.contains("_jewel") ? name : name + "_jewel")), count);
    }

    /** In the slot. The hands stay empty. */
    public void equip(ItemStack weapon) {
        Equipment.setWeapon(player, weapon);
    }

    public ItemStack weapon() {
        return Equipment.weapon(player);
    }

    public void command(String command) {
        player.getServer().getCommands().performPrefixedCommand(
                player.createCommandSourceStack().withPermission(4).withSuppressedOutput(), command);
    }

    public static TestHunter drawn(GameTestHelper helper, BlockPos where) {
        var hunter = new TestHunter(helper, where);
        Combat.tryStart(hunter.player, CombatAction.DRAW);
        hunter.ticks(CombatRules.DRAW_TICKS);
        helper.assertValueEqual(hunter.stance(), Stance.DRAWN, "stance");
        hunter.packets();
        return hunter;
    }

    public Stance stance() {
        return Combat.get(player).stance();
    }

    /** Name of the attack or of the charge, empty outside them. */
    public String move() {
        return Combat.get(player).move();
    }

    public void stamina(float value) {
        Combat.store(player, Combat.get(player).withStamina(new Stamina(value)));
    }

    public float stamina() {
        return Combat.get(player).stamina().current();
    }

    /** Sends the request of a client, and tells whether the server accepted it. */
    public boolean asks(CombatAction action) {
        var before = Combat.get(player);
        Swings.answer(player, new AttackRequest(action, player.getYRot()));
        return Combat.get(player) != before;
    }

    /** A golem has 100 health, no armour, and does not move. */
    public IronGolem golem(double x, double z) {
        var golem = helper.spawnWithNoFreeWill(EntityType.IRON_GOLEM, new Vec3(x, 2, z));
        golem.setNoGravity(true);
        return golem;
    }

    public void ticks(int count) {
        for (int i = 0; i < count; i++) {
            player.doTick();
        }
    }

    /** What the attacking client does on each tick, with the real physics. */
    public void fight(int count) {
        for (int i = 0; i < count; i++) {
            Swings.push(player);
            Knockdowns.push(player);
            ticks(1);
        }
    }

    /** Timings of an attack of the greatsword, whatever they become. */
    public static Move move(String attack) {
        return GreatswordMoves.MOVES.attack(attack).move();
    }

    /** How many Wyverncraft packets were sent to this player since the last call. */
    public int packets() {
        return (int) sent().stream().filter(sent -> sent instanceof ClientboundCustomPayloadPacket custom
                && custom.payload().type().id().getNamespace().equals(Wyverncraft.ID)).count();
    }

    /** The Wyverncraft packets of this kind sent to this player since the last call. */
    public <T> List<T> payloads(Class<T> kind) {
        return sent().stream().filter(sent -> sent instanceof ClientboundCustomPayloadPacket)
                .map(sent -> ((ClientboundCustomPayloadPacket) sent).payload()).filter(kind::isInstance).map(kind::cast).toList();
    }

    /** The packets of this kind sent to this player since the last call. */
    public <T> List<T> all(Class<T> kind) {
        return sent().stream().filter(kind::isInstance).map(kind::cast).toList();
    }

    /** The action bar lines sent to this player since the last call. */
    public List<Component> actionBar() {
        return sent().stream().filter(sent -> sent instanceof ClientboundSystemChatPacket chat && chat.overlay())
                .map(sent -> ((ClientboundSystemChatPacket) sent).content()).toList();
    }

    /** How many times this player was sent this sound since the last call. */
    public int sounds(SoundEvent sound) {
        return (int) sent().stream().filter(sent -> sent instanceof ClientboundSoundPacket played && played.getSound().value() == sound).count();
    }

    /** Takes every packet out of the channel. */
    private List<Object> sent() {
        var all = new ArrayList<>();
        channel.runPendingTasks();
        // During a tick the server holds its packets back.
        channel.flush();
        for (Object sent = channel.readOutbound(); sent != null; sent = channel.readOutbound()) {
            all.add(sent);
        }
        return all;
    }

    public void succeed() {
        leave();
        helper.succeed();
    }

    public void leave() {
        helper.getLevel().getServer().getPlayerList().remove(player);
    }
}
