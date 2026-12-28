package dev.wyverncraft.probe;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.combat.Combat;
import dev.wyverncraft.combat.Swings;
import dev.wyverncraft.combat.rules.CombatAction;
import dev.wyverncraft.equipment.Equipment;
import dev.wyverncraft.hub.social.ArmWrestling;
import dev.wyverncraft.net.AttackRequest;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.commands.arguments.coordinates.Vec3Argument;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

/**
 * Other players on the pictures of {@link Photos}, moved by its commands: {@code photo hunter <name> <x y z> <yaw>} brings one,
 * {@code photo arm <player> <item>} and {@code photo act <player> <COMBAT ACTION>} make them fight,
 * {@code photo use <player> <x y z>} clicks a block, {@code photo challenge <player> <entity>} and {@code photo pull <player> <ticks>} wrestle.
 */
@EventBusSubscriber(modid = Wyverncraft.ID)
final class PhotoHunters {
    /** Ticks between two presses of each one. */
    private static final Map<ServerPlayer, Integer> PULLING = new HashMap<>();
    private static final List<ServerPlayer> HUNTERS = new ArrayList<>();

    private PhotoHunters() {}

    @SubscribeEvent
    static void onCommands(RegisterCommandsEvent event) {
        if (System.getProperty("wyverncraft.photos", "").isEmpty()) {
            return;
        }
        event.getDispatcher().register(literal("photo")
                .then(literal("hunter").then(argument("name", StringArgumentType.word()).then(argument("at", Vec3Argument.vec3(false))
                        .then(argument("yaw", FloatArgumentType.floatArg()).executes(command -> {
                            var at = Vec3Argument.getVec3(command, "at");
                            var server = command.getSource().getServer();
                            String name = StringArgumentType.getString(command, "name");
                            var cookie = CommonListenerCookie.createInitial(new GameProfile(UUIDUtil.createOfflinePlayerUUID(name), name), false);
                            var player = new ServerPlayer(server, command.getSource().getLevel(), cookie.gameProfile(), cookie.clientInformation());
                            var connection = new Connection(PacketFlow.SERVERBOUND);
                            new EmbeddedChannel(connection);
                            NetworkRegistry.configureMockConnection(connection);
                            server.getPlayerList().placeNewPlayer(connection, player, cookie);
                            player.setGameMode(GameType.SURVIVAL);
                            HUNTERS.add(player);
                            player.teleportTo(command.getSource().getLevel(), at.x, at.y, at.z, FloatArgumentType.getFloat(command, "yaw"), 0);
                            return 1;
                        })))))
                .then(literal("use").then(argument("player", EntityArgument.player()).then(argument("block", BlockPosArgument.blockPos()).executes(command -> {
                    ServerPlayer player = EntityArgument.getPlayer(command, "player");
                    var pos = BlockPosArgument.getBlockPos(command, "block");
                    player.gameMode.useItemOn(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
                            new BlockHitResult(pos.getCenter(), Direction.UP, pos, false));
                    return 1;
                }))))
                .then(literal("arm").then(argument("player", EntityArgument.player()).then(argument("weapon", ResourceLocationArgument.id()).executes(command -> {
                    Equipment.setWeapon(EntityArgument.getPlayer(command, "player"),
                            BuiltInRegistries.ITEM.get(ResourceLocationArgument.getId(command, "weapon")).getDefaultInstance());
                    return 1;
                }))))
                .then(literal("act").then(argument("player", EntityArgument.player()).then(argument("action", StringArgumentType.word())
                        .executes(command -> act(command, false))
                        .then(literal("moving").executes(command -> act(command, true))))))
                .then(literal("challenge").then(argument("player", EntityArgument.player()).then(argument("opponent", EntityArgument.entity()).executes(command ->
                        ArmWrestling.challenge(EntityArgument.getPlayer(command, "player"), (LivingEntity) EntityArgument.getEntity(command, "opponent")) ? 1 : 0))))
                .then(literal("pull").then(argument("player", EntityArgument.player()).then(argument("ticks", IntegerArgumentType.integer(1)).executes(command -> {
                    PULLING.put(EntityArgument.getPlayer(command, "player"), IntegerArgumentType.getInteger(command, "ticks"));
                    return 1;
                })))));
    }

    private static int act(CommandContext<CommandSourceStack> command, boolean moving) throws CommandSyntaxException {
        ServerPlayer player = EntityArgument.getPlayer(command, "player");
        var action = CombatAction.valueOf(StringArgumentType.getString(command, "action"));
        if (action == CombatAction.DRAW || action == CombatAction.SHEATHE) {
            Combat.tryStart(player, action);
        } else {
            Swings.answer(player, new AttackRequest(action, player.getYRot(), moving));
        }
        return 1;
    }

    @SubscribeEvent
    static void onTick(ServerTickEvent.Post event) {
        // Nobody is at the other end of their connection to do it.
        HUNTERS.forEach(ServerPlayer::doTick);
        PULLING.forEach((player, every) -> {
            if (player.tickCount % every == 0) {
                ArmWrestling.pull(player);
            }
        });
    }
}
