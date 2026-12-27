package dev.wyverncraft.hunt;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.hunt.rules.Party;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.List;
import java.util.Optional;
import java.util.function.Function;

/** {@code /hunt}, for everybody. The buttons of the hunting book send the same commands, so that one place checks them. */
@EventBusSubscriber(modid = Wyverncraft.ID)
public final class HuntCommand {
    private static final String PLAYER = "player", CONTRACT = "contract";

    private HuntCommand() {}

    @SubscribeEvent
    static void onRegister(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("hunt").requires(CommandSourceStack::isPlayer)
                .then(Commands.literal("invite").then(name().suggests((context, builder) ->
                                SharedSuggestionProvider.suggest(context.getSource().getOnlinePlayerNames(), builder))
                        .executes(context -> answer(context, player -> {
                            String name = StringArgumentType.getString(context, PLAYER);
                            ServerPlayer invited = player.server.getPlayerList().getPlayerByName(name);
                            return invited == null ? Optional.of(Component.translatable("party.wyverncraft.unknown", name)) : Parties.invite(player, invited);
                        }))))
                .then(Commands.literal("accept").executes(context -> answer(context, Parties::accept)))
                .then(Commands.literal("decline").executes(context -> answer(context, Parties::decline)))
                .then(Commands.literal("leave").executes(context -> answer(context, Parties::leave)))
                .then(Commands.literal("dismiss").then(member()
                        .executes(context -> answer(context, player -> Parties.dismiss(player, StringArgumentType.getString(context, PLAYER))))))
                .then(Commands.literal("promote").then(member()
                        .executes(context -> answer(context, player -> Parties.promote(player, StringArgumentType.getString(context, PLAYER))))))
                .then(Commands.literal("claim").executes(context -> answer(context, Contracts::claim)))
                .then(Commands.literal("contract").then(Commands.argument(CONTRACT, ResourceLocationArgument.id())
                        .suggests((context, builder) -> SharedSuggestionProvider.suggestResource(Contract.all(context.getSource().registryAccess()).keySet(), builder))
                        .executes(context -> answer(context, player -> Contracts.take(player, ResourceLocationArgument.getId(context, CONTRACT))))))
                .then(Commands.literal("abandon").executes(context -> answer(context, player -> Hunts.giveUp(player) ? Optional.empty()
                        : Optional.of(Component.translatable("party.wyverncraft.no_hunt"))))));
    }

    private static RequiredArgumentBuilder<CommandSourceStack, String> name() {
        return Commands.argument(PLAYER, StringArgumentType.word());
    }

    private static RequiredArgumentBuilder<CommandSourceStack, String> member() {
        return name().suggests((context, builder) -> {
            ServerPlayer player = context.getSource().getPlayer();
            HuntBook book = player == null ? null : HuntBook.of(player.server);
            Party party = book == null ? null : book.party(player.getUUID());
            return SharedSuggestionProvider.suggest(party == null ? List.of() : party.members().stream().filter(id -> !id.equals(player.getUUID()))
                    .map(id -> book.hunter(id).name()).toList(), builder);
        });
    }

    private static int answer(CommandContext<CommandSourceStack> context, Function<ServerPlayer, Optional<Component>> order) throws CommandSyntaxException {
        Optional<Component> problem = order.apply(context.getSource().getPlayerOrException());
        problem.ifPresent(context.getSource()::sendFailure);
        return problem.isEmpty() ? 1 : 0;
    }
}
