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
 * @param rewards   how many wait for room in the inventory
 */
public record HuntBookChanged(long points, List<Member> party, String invitedBy, Optional<Current> hunt, int rewards) implements CustomPacketPayload {
    public static final HuntBookChanged EMPTY = new HuntBookChanged(0, List.of(), "", Optional.empty(), 0);

    public record Member(UUID id, String name, int rank, boolean online) {
        private static final StreamCodec<RegistryFriendlyByteBuf, Member> CODEC = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC, Member::id,
                ByteBufCodecs.STRING_UTF8, Member::name,
                ByteBufCodecs.VAR_INT, Member::rank,
                ByteBufCodecs.BOOL, Member::online,
                Member::new);
    }

    /** Where to go. */
    public record Site(String dimension, double x, double z) {
        private static final StreamCodec<RegistryFriendlyByteBuf, Site> CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Site::dimension,
                ByteBufCodecs.DOUBLE, Site::x,
                ByteBufCodecs.DOUBLE, Site::z,
                Site::new);
    }

    /**
     * The hunt that this player takes part in.
     *
     * @param open whether the beast is there: until then the time does not count
     * @param site of a contract: where to go
     */
    public record Current(EntityType<?> species, int ticksLeft, int hunters, boolean open, Optional<Site> site) {
        private static final StreamCodec<RegistryFriendlyByteBuf, Current> CODEC = StreamCodec.composite(
                ByteBufCodecs.registry(Registries.ENTITY_TYPE), Current::species,
                ByteBufCodecs.VAR_INT, Current::ticksLeft,
                ByteBufCodecs.VAR_INT, Current::hunters,
                ByteBufCodecs.BOOL, Current::open,
                ByteBufCodecs.optional(Site.CODEC), Current::site,
                Current::new);
    }

    public static final Type<HuntBookChanged> TYPE = new Type<>(Wyverncraft.id("hunt_book_changed"));
    public static final StreamCodec<RegistryFriendlyByteBuf, HuntBookChanged> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_LONG, HuntBookChanged::points,
            Member.CODEC.apply(ByteBufCodecs.list()), HuntBookChanged::party,
            ByteBufCodecs.STRING_UTF8, HuntBookChanged::invitedBy,
            ByteBufCodecs.optional(Current.CODEC), HuntBookChanged::hunt,
            ByteBufCodecs.VAR_INT, HuntBookChanged::rewards,
            HuntBookChanged::new);

    @Override
    public Type<HuntBookChanged> type() {
        return TYPE;
    }
}
