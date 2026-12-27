package dev.wyverncraft.net;

import dev.wyverncraft.Wyverncraft;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.EntityType;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Server to one client: everything its hunting book shows.
 *
 * @param party     the leader first, empty without a party
 * @param invitedBy a name, or nothing
 */
public record HuntBookChanged(long points, List<Member> party, String invitedBy, Optional<Current> hunt) implements CustomPacketPayload {
    public static final HuntBookChanged EMPTY = new HuntBookChanged(0, List.of(), "", Optional.empty());

    public record Member(UUID id, String name, int rank, boolean online) {
        private static final StreamCodec<RegistryFriendlyByteBuf, Member> CODEC = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC, Member::id,
                ByteBufCodecs.STRING_UTF8, Member::name,
                ByteBufCodecs.VAR_INT, Member::rank,
                ByteBufCodecs.BOOL, Member::online,
                Member::new);
    }

    /** The hunt that this player takes part in. */
    public record Current(EntityType<?> species, int ticksLeft, int hunters) {
        private static final StreamCodec<RegistryFriendlyByteBuf, Current> CODEC = StreamCodec.composite(
                ByteBufCodecs.registry(Registries.ENTITY_TYPE), Current::species,
                ByteBufCodecs.VAR_INT, Current::ticksLeft,
                ByteBufCodecs.VAR_INT, Current::hunters,
                Current::new);
    }

    public static final Type<HuntBookChanged> TYPE = new Type<>(Wyverncraft.id("hunt_book_changed"));
    public static final StreamCodec<RegistryFriendlyByteBuf, HuntBookChanged> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_LONG, HuntBookChanged::points,
            Member.CODEC.apply(ByteBufCodecs.list()), HuntBookChanged::party,
            ByteBufCodecs.STRING_UTF8, HuntBookChanged::invitedBy,
            ByteBufCodecs.optional(Current.CODEC), HuntBookChanged::hunt,
            HuntBookChanged::new);

    @Override
    public Type<HuntBookChanged> type() {
        return TYPE;
    }
}
