package dev.wyverncraft.hunt;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.beast.BeastSpawning;
import dev.wyverncraft.beast.carving.Rewards;
import dev.wyverncraft.hunt.rules.Hunt;
import dev.wyverncraft.hunt.rules.Order;
import dev.wyverncraft.hunt.rules.Party;
import dev.wyverncraft.vitals.Recovery;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * The contracts: a leader takes one, the party goes to its site, the beast appears there when they come close, already reserved to them. The
 * board and the hunting book both send {@code /hunt contract}, so that everything is checked here.
 */
@EventBusSubscriber(modid = Wyverncraft.ID)
public final class Contracts {
    private static final int TICKS = 20;
    /** Slots that must be free before a reward is given. */
    private static final int ROOM = 3;

    private Contracts() {}

    private static Optional<Component> problem(String name, Object... with) {
        return Optional.of(Component.translatable("contract_problem.wyverncraft." + name, with));
    }

    /** @return what went wrong, or nothing */
    public static Optional<Component> take(ServerPlayer leader, ResourceLocation id) {
        HuntBook book = HuntBook.of(leader.server);
        Contract contract = Contract.all(leader.registryAccess()).get(id);
        Party party = book.partyOrAlone(leader.getUUID());
        if (contract == null) {
            return problem("unknown", id.toString());
        }
        if (!party.leader().equals(leader.getUUID())) {
            return Optional.of(Component.translatable("party.wyverncraft.not_leader"));
        }
        if (book.isBusy(party)) {
            return Optional.of(Component.translatable("message.wyverncraft.hunt_busy"));
        }
        if (Recovery.get(leader).engagedTicks() > 0) {
            return problem("fighting");
        }
        ServerLevel level = leader.serverLevel();
        if (!contract.isHuntable(level)) {
            return problem("not_huntable");
        }
        BeastSpawning.Habitat habitat = BeastSpawning.habitat(contract.species());
        BlockPos site = habitat == null || level.getDifficulty() == Difficulty.PEACEFUL ? null
                : Sites.find(level, leader.blockPosition(), habitat);
        if (site == null) {
            return problem(level.getDifficulty() == Difficulty.PEACEFUL ? "peaceful" : "no_site");
        }
        var order = new Order(UUID.randomUUID(), id.toString(), Sites.place(level, site), party.members(), Order.TICKS);
        book.put(order);
        say(leader.server, order.hunters(), Component.translatable("message.wyverncraft.contract_taken", Contract.name(id)).withStyle(ChatFormatting.GOLD));
        Hunts.tell(leader.server, order.hunters());
        return Optional.empty();
    }

    @SubscribeEvent
    static void onTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % TICKS == 0) {
            HuntBook book = HuntBook.of(server);
            book.orders().forEach(order -> tick(server, book, order));
        }
    }

    /** One second of a contract that waits for its hunters. */
    public static void tick(MinecraftServer server, HuntBook book, Order order) {
        Contract contract = Contract.of(server.registryAccess(), order.contract());
        ServerLevel level = level(server, order.site());
        book.setDirty();
        if (order.wait(TICKS) || contract == null || level == null) {
            end(server, book, order, "contract_expired");
            return;
        }
        BeastSpawning.Habitat habitat = BeastSpawning.habitat(contract.species());
        if (habitat == null) {
            // A data pack took it away since the contract was taken.
            end(server, book, order, "contract_cancelled");
            return;
        }
        double nearest = Double.MAX_VALUE;
        for (UUID hunter : order.hunters()) {
            ServerPlayer player = server.getPlayerList().getPlayer(hunter);
            if (player != null && player.isAlive() && player.level() == level) {
                nearest = Math.min(nearest, Math.sqrt(Mth.lengthSquared(player.getX() - order.site().x(), player.getZ() - order.site().z())));
            }
        }
        if (nearest > Order.NEAR || level.getDifficulty() == Difficulty.PEACEFUL) {
            return;
        }
        BlockPos at = Sites.ready(level, order.site());
        if (at != null) {
            begin(level, book, order, contract, at);
        } else if (order.stuck(nearest < Order.CLOSE, TICKS)) {
            BlockPos other = Sites.find(level, BlockPos.containing(order.site().x(), 0, order.site().z()), habitat);
            if (other != null) {
                order.move(Sites.place(level, other));
                say(server, order.hunters(), Component.translatable("message.wyverncraft.contract_moved"));
                Hunts.tell(server, order.hunters());
            }
        }
    }

    /** Whether a contract waits for its beast around there: no other one appears in the way. */
    public static boolean isKept(ServerLevel level, BlockPos at) {
        return Sites.isKept(level, at);
    }

    /** Without its beast, and the hunters learn why. */
    private static void end(MinecraftServer server, HuntBook book, Order order, String why) {
        book.remove(order);
        say(server, order.hunters(), Component.translatable("message.wyverncraft." + why, Contract.name(order.contract())));
        Hunts.tell(server, order.hunters());
    }

    @Nullable
    private static ServerLevel level(MinecraftServer server, Hunt.Place site) {
        for (ServerLevel level : server.getAllLevels()) {
            if (level.dimension().location().toString().equals(site.dimension())) {
                return level;
            }
        }
        return null;
    }

    private static void begin(ServerLevel level, HuntBook book, Order order, Contract contract, BlockPos at) {
        if (!contract.isHuntable(level)) {
            Wyverncraft.LOGGER.error("Contract {} asks for {}, which cannot be hunted", order.contract(), contract.species());
            end(level.getServer(), book, order, "contract_cancelled");
            return;
        }
        Mob beast = BeastSpawning.appear(level, contract.species(), at, MobSpawnType.EVENT);
        ((Quarry) beast).setForContract();
        var health = beast.getAttribute(Attributes.MAX_HEALTH);
        health.setBaseValue(health.getBaseValue() * Order.strength(order.hunters().size()));
        beast.setHealth(beast.getMaxHealth());
        book.remove(order);
        Hunts.open(beast, Sites.place(level, at), order.hunters(), Hunt.Terms.contract(order.contract(), contract.ticks(), contract.faints()));
    }

    /** One hunter less for a contract that waits. */
    static boolean giveUp(ServerPlayer player) {
        HuntBook book = HuntBook.of(player.server);
        Order order = book.orderBy(player.getUUID());
        if (order == null) {
            return false;
        }
        if (order.giveUp(player.getUUID())) {
            book.remove(order);
        }
        book.setDirty();
        player.sendSystemMessage(Component.translatable("message.wyverncraft.hunt_given_up"));
        Hunts.tell(player.server, order.hunters());
        Hunts.tell(player);
        return true;
    }

    @SubscribeEvent
    static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            HuntBook book = HuntBook.of(player.server);
            Hunt hunt = book.huntBy(player.getUUID());
            if (hunt != null && hunt.terms().isContract()) {
                hunt.faint();
                book.setDirty();
                int left = hunt.terms().faints() - hunt.faints();
                if (left >= 0) {
                    say(player.server, hunt.hunters().keySet(), Component.translatable("message.wyverncraft.faint", player.getGameProfile().getName(), left));
                }
            }
        }
    }

    // Rewards

    /** Gives everything the hunter is owed, as long as there is room for it. What does not fit waits in the book. */
    static Optional<Component> claim(ServerPlayer player) {
        HuntBook book = HuntBook.of(player.server);
        if (book.rewards(player.getUUID()).isEmpty() || !player.isAlive()) {
            return problem("no_reward");
        }
        while (!book.rewards(player.getUUID()).isEmpty()) {
            if (player.getInventory().items.stream().filter(stack -> stack.isEmpty()).count() < ROOM) {
                Hunts.tell(player);
                return problem("no_room", ROOM);
            }
            // Out of the book before it is given.
            String id = book.takeReward(player.getUUID());
            Contract contract = Contract.of(player.registryAccess(), id);
            if (contract != null) {
                player.sendSystemMessage(Rewards.giveQuietly(player, player, contract.reward(), Component.translatable("message.wyverncraft.contract_reward")));
            }
        }
        Hunts.tell(player);
        return Optional.empty();
    }

    /** To those who took part in a contract that was won. */
    static void won(MinecraftServer server, HuntBook book, Hunt hunt, List<UUID> rewarded) {
        for (UUID hunter : rewarded) {
            book.owe(hunter, hunt.terms().contract());
            ServerPlayer player = server.getPlayerList().getPlayer(hunter);
            if (player != null) {
                claimIfOwed(player);
            }
        }
    }

    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            claimIfOwed(player);
        }
    }

    @SubscribeEvent
    static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            claimIfOwed(player);
        }
    }

    /** The dead get theirs when they come back: they are about to lose their inventory. */
    private static void claimIfOwed(ServerPlayer player) {
        if (player.isAlive() && !HuntBook.of(player.server).rewards(player.getUUID()).isEmpty()) {
            claim(player).ifPresent(player::sendSystemMessage);
        }
    }

    private static void say(MinecraftServer server, Iterable<UUID> hunters, Component text) {
        for (UUID id : hunters) {
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            if (player != null) {
                player.sendSystemMessage(text);
            }
        }
    }
}
