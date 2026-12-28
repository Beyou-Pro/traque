package dev.wyverncraft.hunt;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.beast.rules.Territory;
import dev.wyverncraft.bestiary.Bestiary;
import dev.wyverncraft.hunt.rules.Hunt;
import dev.wyverncraft.hunt.rules.HunterRank;
import dev.wyverncraft.hunt.rules.Order;
import dev.wyverncraft.hunt.rules.Party;
import dev.wyverncraft.net.HuntBookChanged;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * The hunts: a free beast belongs to everybody until one party has taken enough off it, see {@link dev.wyverncraft.hunt.rules.Engagement}.
 * From then on it only fights that party. The server alone decides.
 */
@EventBusSubscriber(modid = Wyverncraft.ID)
public final class Hunts {
    /** Those who are this close learn that a beast is reserved. */
    private static final double HEARD_FROM = 64;

    private Hunts() {}

    /** The hunt of this beast, or null when it is free. */
    @Nullable
    public static Hunt of(Entity beast) {
        MinecraftServer server = beast.getServer();
        return server == null ? null : HuntBook.of(server).huntOf(beast.getUUID());
    }

    /** Whether they may fight each other: always while the beast is free, but only on its territory. */
    public static <T extends LivingEntity & Quarry> boolean mayFight(T beast, LivingEntity other) {
        if (!(other instanceof ServerPlayer player)) {
            return true;
        }
        Hunt hunt = of(beast);
        return isOnTerritory(beast, player) && (hunt == null || hunt.has(player.getUUID()));
    }

    public static boolean isOnTerritory(Quarry beast, Entity other) {
        return Territory.isWithin(other.getX() - beast.home().getX() - 0.5, other.getZ() - beast.home().getZ() - 0.5, Territory.LIMIT);
    }

    /** The player behind a blow: also through what they threw, and through their pets. */
    @Nullable
    private static ServerPlayer hunterBehind(DamageSource source) {
        Entity attacker = source.getEntity();
        return attacker instanceof ServerPlayer player ? player
                : attacker instanceof OwnableEntity pet && pet.getOwner() instanceof ServerPlayer owner ? owner : null;
    }

    // Blows

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void onIncoming(LivingIncomingDamageEvent event) {
        LivingEntity beast = event.getEntity();
        if (!(beast instanceof Quarry quarry) || beast.level().isClientSide || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return;
        }
        ServerPlayer hunter = hunterBehind(event.getSource());
        if (hunter == null) {
            return;
        }
        Hunt hunt = of(beast);
        if (hunt != null && !hunt.has(hunter.getUUID())) {
            event.setCanceled(true);
            hunter.displayClientMessage(Component.translatable("message.wyverncraft.hunt_reserved", names(hunter.server, hunt)), true);
        } else if (!isOnTerritory(quarry, hunter)) {
            event.setCanceled(true);
            hunter.displayClientMessage(Component.translatable("message.wyverncraft.hunt_too_far", beast.getDisplayName()), true);
        }
    }

    /** Neither lava nor a fall takes the end of a hunt from the hunters. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onDamage(LivingDamageEvent.Pre event) {
        LivingEntity beast = event.getEntity();
        if (beast instanceof Quarry && !beast.level().isClientSide && !event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                && hunterBehind(event.getSource()) == null && of(beast) != null) {
            event.setNewDamage(Math.min(event.getNewDamage(), Math.max(0, beast.getHealth() - 1)));
        }
    }

    /**
     * To call once per blow, before the beast dies of it.
     *
     * @param taken what it really took off
     */
    public static <T extends LivingEntity & Quarry> void onStruck(T beast, DamageSource source, float taken) {
        ServerPlayer hunter = hunterBehind(source);
        if (hunter == null || taken <= 0) {
            return;
        }
        HuntBook book = HuntBook.of(hunter.server);
        Hunt hunt = book.huntOf(beast.getUUID());
        if (hunt != null) {
            hunt.struck(hunter.getUUID());
            book.setDirty();
            return;
        }
        Party party = book.partyOrAlone(hunter.getUUID());
        if (!beast.canBeReserved()) {
            return;
        }
        if (book.isBusy(party)) {
            hunter.displayClientMessage(Component.translatable("message.wyverncraft.hunt_busy"), true);
        } else if (beast.engagement().hit(party, taken, beast.getMaxHealth(), beast.level().getGameTime())) {
            open(beast, new Hunt.Place(beast.level().dimension().location().toString(), beast.home().getX() + 0.5, beast.home().getZ() + 0.5), party.members(),
                    Hunt.Terms.FREE);
        }
    }

    // From its beginning to its end

    /** From now on this beast is theirs alone. Its hunters who already struck it have their part. */
    static void open(LivingEntity beast, Hunt.Place place, List<UUID> party, Hunt.Terms terms) {
        MinecraftServer server = beast.getServer();
        Quarry quarry = (Quarry) beast;
        var hunt = new Hunt(beast.getUUID(), BuiltInRegistries.ENTITY_TYPE.getKey(beast.getType()).toString(), place, party, terms);
        party.stream().filter(quarry::wasStruckBy).forEach(hunt::struck);
        HuntBook.of(server).open(hunt);
        quarry.engagement().clear();
        Component name = beast.getType().getDescription(), hunters = names(server, hunt);
        for (ServerPlayer player : ((ServerLevel) beast.level()).players()) {
            if (hunt.has(player.getUUID())) {
                player.displayClientMessage(Component.translatable("message.wyverncraft.hunt_open", name).withStyle(ChatFormatting.GOLD), true);
                sound(player, SoundEvents.BELL_RESONATE, 0.8f);
            } else if (player.distanceToSqr(beast) < HEARD_FROM * HEARD_FROM) {
                player.displayClientMessage(Component.translatable("message.wyverncraft.hunt_others", name, hunters), true);
            }
        }
        tell(server, hunt.hunters().keySet());
    }

    /** The beast has just died. A second call gives nothing more. */
    public static <T extends LivingEntity & Quarry> void onKilled(T beast) {
        MinecraftServer server = beast.getServer();
        HuntBook book = HuntBook.of(server);
        Hunt hunt = book.close(beast.getUUID());
        if (hunt == null) {
            return;
        }
        List<UUID> rewarded = hunt.rewarded();
        beast.wonBy(rewarded);
        HunterPoints points = HunterPoints.of(beast.getType());
        for (UUID id : hunt.hunters().keySet()) {
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            if (!rewarded.contains(id)) {
                message(player, Component.translatable("message.wyverncraft.hunt_absent"));
                continue;
            }
            HuntBook.Hunter before = book.hunter(id);
            int given = before.hunted().contains(hunt.species()) ? points.again() : points.first();
            book.reward(id, hunt.species(), given, beast.getHeight());
            if (player != null) {
                Bestiary.tell(player);
            }
            message(player, Component.translatable("message.wyverncraft.hunt_won", beast.getType().getDescription(), given).withStyle(ChatFormatting.GOLD));
            if (HunterRank.of(before.points() + given) > before.rank()) {
                message(player, Component.translatable("message.wyverncraft.rank_up", book.hunter(id).rank()).withStyle(ChatFormatting.YELLOW));
                sound(player, SoundEvents.PLAYER_LEVELUP, 1);
            }
        }
        if (hunt.terms().isContract()) {
            Contracts.won(server, book, hunt, rewarded);
        }
        tell(server, hunt.hunters().keySet());
    }

    /** The beast is gone for good without dying: nobody gets anything. */
    public static void onLost(Entity beast) {
        cancel(beast.getServer(), HuntBook.of(beast.getServer()), beast.getUUID(), Component.translatable("message.wyverncraft.hunt_lost"));
    }

    /** The beast finds out by itself that nobody hunts it any more, now or when it loads. */
    private static void cancel(MinecraftServer server, HuntBook book, UUID beast, Component why) {
        Hunt hunt = book.close(beast);
        if (hunt != null) {
            hunt.hunters().keySet().forEach(id -> message(server.getPlayerList().getPlayer(id), why));
            tell(server, hunt.hunters().keySet());
        }
    }

    /** @return whether there was a hunt to give up */
    static boolean giveUp(ServerPlayer player) {
        HuntBook book = HuntBook.of(player.server);
        Hunt hunt = book.huntBy(player.getUUID());
        if (hunt == null) {
            return Contracts.giveUp(player);
        }
        if (hunt.giveUp(player.getUUID())) {
            book.close(hunt.beast());
        }
        book.setDirty();
        message(player, Component.translatable("message.wyverncraft.hunt_given_up"));
        tell(player.server, hunt.hunters().keySet());
        tell(player);
        return true;
    }

    @SubscribeEvent
    static void onTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        HuntBook book = HuntBook.of(server);
        for (Hunt hunt : book.hunts()) {
            tick(server, book, hunt);
        }
    }

    /** One tick of one hunt. */
    public static void tick(MinecraftServer server, HuntBook book, Hunt hunt) {
        if (species(hunt).isEmpty()) {
            cancel(server, book, hunt.beast(), Component.translatable("message.wyverncraft.hunt_lost"));
            return;
        }
        Set<UUID> present = new HashSet<>();
        for (UUID id : hunt.hunters().keySet()) {
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            if (player != null && player.isAlive() && player.level().dimension().location().toString().equals(hunt.place().dimension())
                    && Territory.isWithin(player.getX() - hunt.place().x(), player.getZ() - hunt.place().z(), Territory.LIMIT)) {
                present.add(id);
            }
        }
        Hunt.Outcome outcome = hunt.tick(present);
        book.setDirty();
        if (outcome != Hunt.Outcome.GOES_ON) {
            cancel(server, book, hunt.beast(), Component.translatable(switch (outcome) {
                case OUT_OF_TIME -> "message.wyverncraft.hunt_out_of_time";
                case TOO_MANY_FAINTS -> "message.wyverncraft.hunt_faints";
                default -> "message.wyverncraft.hunt_left";
            }));
        }
    }

    /** Nothing when the mod of the beast was taken away. */
    private static Optional<EntityType<?>> species(Hunt hunt) {
        return Optional.ofNullable(ResourceLocation.tryParse(hunt.species())).flatMap(BuiltInRegistries.ENTITY_TYPE::getOptional);
    }

    // What the players know

    private static void message(@Nullable ServerPlayer player, Component text) {
        if (player != null) {
            player.sendSystemMessage(text);
        }
    }

    private static void sound(@Nullable ServerPlayer player, SoundEvent sound, float pitch) {
        if (player != null) {
            player.playNotifySound(sound, SoundSource.PLAYERS, 1, pitch);
        }
    }

    private static Component names(MinecraftServer server, Hunt hunt) {
        HuntBook book = HuntBook.of(server);
        return Component.literal(String.join(", ", hunt.hunters().keySet().stream().map(id -> book.hunter(id).name()).toList()));
    }

    static void tell(MinecraftServer server, Collection<UUID> hunters) {
        for (UUID id : hunters) {
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            if (player != null) {
                tell(player);
            }
        }
    }

    private static HuntBookChanged.Site site(Hunt.Place place) {
        return new HuntBookChanged.Site(place.dimension(), place.x(), place.z());
    }

    /** Everything the hunting book of this player shows. */
    static void tell(ServerPlayer player) {
        HuntBook book = HuntBook.of(player.server);
        Party party = book.party(player.getUUID());
        List<HuntBookChanged.Member> members = party == null ? List.of() : party.members().stream().map(id ->
                new HuntBookChanged.Member(id, book.hunter(id).name(), book.hunter(id).rank(), player.server.getPlayerList().getPlayer(id) != null)).toList();
        Optional<HuntBookChanged.Current> current = Optional.ofNullable(book.huntBy(player.getUUID())).flatMap(hunt -> species(hunt).map(species ->
                new HuntBookChanged.Current(species, hunt.ticksLeft(), hunt.hunters().size(), true,
                        hunt.terms().isContract() ? Optional.of(site(hunt.place())) : Optional.empty())));
        Order order = book.orderBy(player.getUUID());
        Contract contract = order == null ? null : Contract.of(player.registryAccess(), order.contract());
        if (contract != null) {
            current = Optional.of(new HuntBookChanged.Current(contract.species(), order.ticksLeft(), order.hunters().size(), false,
                    Optional.of(site(order.site()))));
        }
        PacketDistributor.sendToPlayer(player, new HuntBookChanged(book.hunter(player.getUUID()).points(), members, Parties.invitedBy(player), current,
                book.rewards(player.getUUID()).size()));
    }

    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            HuntBook book = HuntBook.of(player.server);
            book.name(player.getUUID(), player.getGameProfile().getName());
            tell(player.server, book.partyOrAlone(player.getUUID()).members());
        }
    }

    @SubscribeEvent
    static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            Parties.forget(player);
            // Still in the list of the players: their party learns it on the next tick.
            player.server.tell(new TickTask(player.server.getTickCount(),
                    () -> tell(player.server, HuntBook.of(player.server).partyOrAlone(player.getUUID()).members())));
        }
    }
}
