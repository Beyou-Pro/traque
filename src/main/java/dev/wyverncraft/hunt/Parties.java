package dev.wyverncraft.hunt;

import dev.wyverncraft.hunt.rules.Party;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.server.level.ServerPlayer;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Parties of up to {@link Party#MOST} hunters. Each method answers with what went wrong, or with nothing. Changing a party never changes a
 * hunt that has begun.
 */
public final class Parties {
    /** How long an invitation waits, in ticks. */
    public static final int INVITATION_TICKS = 2 * 60 * 20;

    private record Invitation(UUID from, String name, int until) {}

    /** By the one who is invited: only the last one counts. Not saved. */
    private static final Map<UUID, Invitation> INVITATIONS = new HashMap<>();

    private Parties() {}

    private static Optional<Component> problem(String name, Object... with) {
        return Optional.of(Component.translatable("party.wyverncraft." + name, with));
    }

    /** Only the leader invites. Somebody alone becomes the leader once somebody accepts. */
    public static Optional<Component> invite(ServerPlayer from, ServerPlayer to) {
        HuntBook book = HuntBook.of(from.server);
        Party party = book.partyOrAlone(from.getUUID());
        if (from == to) {
            return problem("yourself");
        }
        if (!party.leader().equals(from.getUUID())) {
            return problem("not_leader");
        }
        if (party.isFull()) {
            return problem("full", Party.MOST);
        }
        if (book.party(to.getUUID()) != null) {
            return problem("has_party", to.getGameProfile().getName());
        }
        INVITATIONS.put(to.getUUID(), new Invitation(from.getUUID(), from.getGameProfile().getName(), from.server.getTickCount() + INVITATION_TICKS));
        from.sendSystemMessage(Component.translatable("party.wyverncraft.sent", to.getGameProfile().getName()));
        to.sendSystemMessage(Component.translatable("party.wyverncraft.invited", from.getGameProfile().getName())
                .append(" ").append(button("accept", ChatFormatting.GREEN)).append(" ").append(button("decline", ChatFormatting.RED)));
        Hunts.tell(to);
        return Optional.empty();
    }

    private static Component button(String answer, ChatFormatting color) {
        String command = "/hunt " + answer;
        return Component.translatable("party.wyverncraft." + answer).withStyle(style -> style.withColor(color)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, command))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal(command))));
    }

    /** Whose invitation waits, or an empty name. */
    static String invitedBy(ServerPlayer player) {
        Invitation invitation = INVITATIONS.get(player.getUUID());
        return invitation == null || player.server.getTickCount() > invitation.until() ? "" : invitation.name();
    }

    static void forget(ServerPlayer player) {
        INVITATIONS.remove(player.getUUID());
    }

    public static Optional<Component> accept(ServerPlayer player) {
        boolean waits = !invitedBy(player).isEmpty();
        Invitation invitation = INVITATIONS.remove(player.getUUID());
        try {
            if (!waits) {
                return problem("no_invitation");
            }
            HuntBook book = HuntBook.of(player.server);
            if (book.party(player.getUUID()) != null) {
                return problem("already");
            }
            Party before = book.party(invitation.from());
            if (before != null && !before.leader().equals(invitation.from())) {
                return problem("no_invitation");
            }
            Party party = before == null ? new Party(UUID.randomUUID(), Party.alone(invitation.from()).members()) : before;
            if (party.isFull()) {
                return problem("full", Party.MOST);
            }
            say(player, party, Component.translatable("party.wyverncraft.joined", player.getGameProfile().getName()));
            player.sendSystemMessage(Component.translatable("party.wyverncraft.welcome", invitation.name()));
            change(player, book, party, party.with(player.getUUID()));
            return Optional.empty();
        } finally {
            Hunts.tell(player);
        }
    }

    public static Optional<Component> decline(ServerPlayer player) {
        boolean waits = !invitedBy(player).isEmpty();
        Invitation invitation = INVITATIONS.remove(player.getUUID());
        Hunts.tell(player);
        if (!waits) {
            return problem("no_invitation");
        }
        ServerPlayer from = player.server.getPlayerList().getPlayer(invitation.from());
        if (from != null) {
            from.sendSystemMessage(Component.translatable("party.wyverncraft.declined", player.getGameProfile().getName()));
        }
        return Optional.empty();
    }

    public static Optional<Component> leave(ServerPlayer player) {
        HuntBook book = HuntBook.of(player.server);
        Party party = book.party(player.getUUID());
        if (party == null) {
            return problem("none");
        }
        say(player, party, Component.translatable("party.wyverncraft.left", player.getGameProfile().getName()));
        change(player, book, party, party.without(player.getUUID()));
        return Optional.empty();
    }

    /** @param member also somebody who is not connected */
    public static Optional<Component> dismiss(ServerPlayer leader, String member) {
        return over(leader, member, (book, party, id) -> {
            say(leader, party, Component.translatable("party.wyverncraft.dismissed", member));
            change(leader, book, party, party.without(id));
        });
    }

    public static Optional<Component> promote(ServerPlayer leader, String member) {
        return over(leader, member, (book, party, id) -> {
            say(leader, party, Component.translatable("party.wyverncraft.leads", member));
            change(leader, book, party, party.ledBy(id));
        });
    }

    private interface Order {
        void give(HuntBook book, Party party, UUID member);
    }

    private static Optional<Component> over(ServerPlayer leader, String member, Order order) {
        HuntBook book = HuntBook.of(leader.server);
        Party party = book.party(leader.getUUID());
        if (party == null) {
            return problem("none");
        }
        if (!party.leader().equals(leader.getUUID())) {
            return problem("not_leader");
        }
        Optional<UUID> id = party.members().stream().filter(other -> book.hunter(other).name().equalsIgnoreCase(member)).findFirst();
        if (id.isEmpty()) {
            return problem("not_member", member);
        }
        if (id.get().equals(leader.getUUID())) {
            return problem("yourself");
        }
        order.give(book, party, id.get());
        return Optional.empty();
    }

    /** A party of one is no party. */
    private static void change(ServerPlayer by, HuntBook book, Party before, Party after) {
        if (after.members().size() > 1) {
            book.put(after);
        } else {
            book.remove(before);
        }
        Hunts.tell(by.server, before.members());
        Hunts.tell(by.server, after.members());
    }

    private static void say(ServerPlayer by, Party party, Component text) {
        for (UUID id : party.members()) {
            ServerPlayer player = by.server.getPlayerList().getPlayer(id);
            if (player != null) {
                player.sendSystemMessage(text);
            }
        }
    }
}
