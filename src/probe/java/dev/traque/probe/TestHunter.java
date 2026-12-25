package dev.traque.probe;

import com.mojang.authlib.GameProfile;
import dev.traque.Traque;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

import java.util.UUID;

/**
 * A real server player with a fake connection. The test ticks it, and reads what the server sent.
 * The floor of the room is at y = 1, so players stand at y = 2.
 */
final class TestHunter {
    private static final int SPAWN_PROTECTION_TICKS = 60;

    final ServerPlayer player;
    private final GameTestHelper helper;
    private final EmbeddedChannel channel;

    TestHunter(GameTestHelper helper, BlockPos where) {
        this.helper = helper;
        var cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "test-hunter"), false);
        var server = helper.getLevel().getServer();
        player = new ServerPlayer(server, helper.getLevel(), cookie.gameProfile(), cookie.clientInformation());
        var connection = new Connection(PacketFlow.SERVERBOUND);
        channel = new EmbeddedChannel(connection);
        NetworkRegistry.configureMockConnection(connection);
        server.getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        var feet = helper.absoluteVec(where.getBottomCenter());
        player.teleportTo(helper.getLevel(), feet.x, feet.y, feet.z, 0, 0);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Traque.HUNTERS_GREATSWORD.get()));
        for (int i = 0; i < SPAWN_PROTECTION_TICKS; i++) {
            player.tick();
        }
        ticks(3);
        helper.assertTrue(player.onGround(), "the test player must stand on the floor");
        packets();
    }

    void ticks(int count) {
        for (int i = 0; i < count; i++) {
            player.doTick();
        }
    }

    /** How many Traque packets were sent to this player since the last call. */
    int packets() {
        int count = 0;
        channel.runPendingTasks();
        for (Object sent = channel.readOutbound(); sent != null; sent = channel.readOutbound()) {
            if (sent instanceof ClientboundCustomPayloadPacket custom
                    && custom.payload().type().id().getNamespace().equals(Traque.ID)) {
                count++;
            }
        }
        return count;
    }

    void succeed() {
        leave();
        helper.succeed();
    }

    void leave() {
        helper.getLevel().getServer().getPlayerList().remove(player);
    }
}
