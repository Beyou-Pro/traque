package dev.wyverncraft.hub;

import com.mojang.brigadier.context.CommandContext;
import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.hub.rules.Grounds;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** {@code /hub build}, for operators, in a world that began without a hub. It replaces what is there, so it asks first. */
@EventBusSubscriber(modid = Wyverncraft.ID)
public final class HubCommand {
    private HubCommand() {}

    @SubscribeEvent
    static void onRegister(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("hub").requires(source -> source.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.literal("build").executes(HubCommand::explain).then(Commands.literal("confirm").executes(HubCommand::build))));
    }

    private static int explain(CommandContext<CommandSourceStack> context) {
        int across = Grounds.SIZE + 2 * Grounds.SLOPE;
        context.getSource().sendSuccess(() -> Component.translatable("command.wyverncraft.hub_warning", across, across), false);
        return 0;
    }

    private static int build(CommandContext<CommandSourceStack> context) {
        ServerLevel level = context.getSource().getLevel();
        if (level.dimension() != Level.OVERWORLD) {
            context.getSource().sendFailure(Component.translatable("command.wyverncraft.hub_overworld"));
            return 0;
        }
        BlockPos middle = HubSite.settle(level, BlockPos.containing(context.getSource().getPosition()));
        Hub.build(level, middle);
        context.getSource().sendSuccess(() -> Component.translatable("command.wyverncraft.hub_built", middle.getX(), middle.getY(), middle.getZ()), true);
        return 1;
    }
}
