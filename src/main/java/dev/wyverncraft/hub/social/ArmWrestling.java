package dev.wyverncraft.hub.social;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.api.HunterBusyEvent;
import dev.wyverncraft.hub.rules.Rival;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.random.RandomGenerator;

/** Arm wrestling over a barrel. The server decides everything: a client only says that a key went down. */
@EventBusSubscriber(modid = Wyverncraft.ID)
public final class ArmWrestling {
    private ArmWrestling() {}

    /** In a match, countdown included: neither moves, fights nor uses anything. Both sides. */
    public static boolean isHeld(Player player) {
        return Social.held(player) != null;
    }

    private static Map<BlockPos, Match> matches(ServerLevel level) {
        return level.getData(Social.MATCHES);
    }

    static void tell(LivingEntity body, String message) {
        if (body instanceof ServerPlayer player) {
            player.displayClientMessage(Component.translatable("message.wyverncraft.wrestling_" + message), true);
        }
    }

    // Coming to the barrel

    /** A hunter clicks a barrel: waits there, stops waiting, or takes on whoever waits. */
    static void come(ServerPlayer hunter, BlockPos barrel) {
        if (!isFree(hunter)) {
            return;
        }
        var matches = matches(hunter.serverLevel());
        Match there = matches.get(barrel);
        if (there == null) {
            Direction facing = closestSide(hunter, barrel);
            if (facing == null) {
                tell(hunter, "no_room");
            } else if (!reaches(hunter, barrel, facing)) {
                tell(hunter, "too_far");
            } else {
                stopWaiting(hunter);
                matches.put(barrel, new Match(barrel, facing, hunter));
                tell(hunter, "waiting");
            }
        } else if (!there.isWaiting()) {
            tell(hunter, "busy");
        } else if (there.has(hunter)) {
            matches.remove(barrel);
            tell(hunter, "left");
        } else if (!hasRoom(hunter.serverLevel(), barrel, there.facing)) {
            tell(hunter, "no_room");
        } else if (!reaches(hunter, barrel, there.facing.getOpposite())) {
            tell(hunter, "too_far");
        } else {
            stopWaiting(hunter);
            matches.put(barrel, Match.begin(barrel, there.facing, (ServerPlayer) there.first.body(), hunter, null));
        }
    }

    /**
     * Starts a match against the computer, which presses for the opponent. To call on the server when a hunter talks to somebody who stands
     * next to a barrel. The hunter goes to the other side; the opponent is only turned. If it cannot be, the hunter is told why.
     *
     * @return whether it starts
     */
    public static boolean challenge(ServerPlayer hunter, LivingEntity opponent, BlockPos barrel) {
        ServerLevel level = hunter.serverLevel();
        if (!isFree(hunter) || !opponent.isAlive() || opponent.level() != level || !(level.getBlockState(barrel).getBlock() instanceof BarrelBlock)
                || !opponent.position().closerThan(barrel.getBottomCenter(), Footing.REACH)) {
            return false;
        }
        Match there = matches(level).get(barrel);
        if (there != null && !(there.isWaiting() && there.has(hunter))) {
            tell(hunter, "busy");
            return false;
        }
        Vec3 from = barrel.getBottomCenter(), to = opponent.position();
        Direction facing = Direction.getNearest(to.x - from.x, 0, to.z - from.z);
        String refused = Footing.on(level, barrel.relative(facing.getOpposite())) == null ? "no_room" : !reaches(hunter, barrel, facing) ? "too_far" : null;
        if (refused != null) {
            tell(hunter, refused);
            return false;
        }
        stopWaiting(hunter);
        var rival = new Rival(nextLevel(hunter), RandomGenerator.getDefault());
        matches(level).put(barrel.immutable(), Match.begin(barrel.immutable(), facing, hunter, opponent, rival));
        return true;
    }

    /** The same with the closest barrel beside the opponent. */
    public static boolean challenge(ServerPlayer hunter, LivingEntity opponent) {
        return BlockPos.findClosestMatch(opponent.blockPosition(), 2, 1, at -> opponent.level().getBlockState(at).getBlock() instanceof BarrelBlock)
                .map(barrel -> challenge(hunter, opponent, barrel)).orElse(false);
    }

    /** How strong the computer will be against this hunter: harder after each win in a row, easy again after a defeat or a new connection. */
    public static Rival.Level nextLevel(ServerPlayer hunter) {
        return Rival.Level.after(hunter.getData(Social.STREAK));
    }

    private static boolean isFree(ServerPlayer hunter) {
        return hunter.isAlive() && !hunter.isSpectator() && !hunter.isSleeping() && !isHeld(hunter);
    }

    /** Where the hunter would look from the closest side with somebody able to stand in front, or null. */
    @Nullable
    private static Direction closestSide(ServerPlayer hunter, BlockPos barrel) {
        return Direction.Plane.HORIZONTAL.stream().filter(facing -> hasRoom(hunter.serverLevel(), barrel, facing))
                .min(Comparator.comparingDouble(facing -> hunter.distanceToSqr(barrel.relative(facing.getOpposite()).getBottomCenter()))).orElse(null);
    }

    private static boolean hasRoom(ServerLevel level, BlockPos barrel, Direction facing) {
        return Footing.on(level, barrel.relative(facing)) != null && Footing.on(level, barrel.relative(facing.getOpposite())) != null;
    }

    /** Whether the hunter could walk to the place from which one looks this way, straight or around the barrel. */
    private static boolean reaches(ServerPlayer hunter, BlockPos barrel, Direction facing) {
        Vec3 here = hunter.position(), near = Footing.on(hunter.level(), barrel.relative(facing.getOpposite())), over = Footing.on(hunter.level(), barrel.relative(facing));
        return here.closerThan(barrel.getBottomCenter(), Footing.REACH) && (near != null && Footing.leads(hunter, here, near, null)
                || over != null && Footing.leads(hunter, here, over, null) && Footing.goesAround(hunter.level(), barrel, facing));
    }

    private static void stopWaiting(ServerPlayer hunter) {
        matches(hunter.serverLevel()).values().removeIf(match -> match.isWaiting() && match.has(hunter));
    }

    // During a match

    /** One press, from the network: it may be sent at any time and as often as somebody likes. */
    public static void pull(ServerPlayer hunter) {
        Social.Held held = Social.held(hunter);
        if (held != null) {
            Match match = matches(hunter.serverLevel()).get(held.barrel());
            if (match != null && match.has(hunter)) {
                match.press(hunter);
            }
        }
    }

    @SubscribeEvent
    static void onLevelTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level && level.hasData(Social.MATCHES)) {
            var matches = matches(level);
            for (Match match : List.copyOf(matches.values())) {
                if (!match.tick()) {
                    matches.remove(match.barrel, match);
                }
            }
        }
    }

    /** Stops waiting, or loses. */
    private static void leave(ServerPlayer hunter) {
        var matches = matches(hunter.serverLevel());
        for (Match match : List.copyOf(matches.values())) {
            if (match.has(hunter)) {
                matches.remove(match.barrel);
                if (match.isWaiting()) {
                    tell(hunter, "left");
                } else {
                    match.giveUp(hunter);
                }
            }
        }
    }

    @SubscribeEvent
    static void onHurt(LivingDamageEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer hunter
                && event.getNewDamage() + event.getReduction(DamageContainer.Reduction.ABSORPTION) > 0) {
            leave(hunter);
        }
    }

    @SubscribeEvent
    static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer hunter) {
            leave(hunter);
        }
    }

    // What the hands cannot do meanwhile.

    /** This puts the weapon away. */
    @SubscribeEvent
    static void onAsked(HunterBusyEvent event) {
        if (isHeld(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent
    static void onUseItem(PlayerInteractEvent.RightClickItem event) {
        if (isHeld(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent
    static void onUseBlock(PlayerInteractEvent.RightClickBlock event) {
        if (isHeld(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent
    static void onUseEntity(PlayerInteractEvent.EntityInteract event) {
        if (isHeld(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent
    static void onUseEntityPart(PlayerInteractEvent.EntityInteractSpecific event) {
        if (isHeld(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent
    static void onHitBlock(PlayerInteractEvent.LeftClickBlock event) {
        if (isHeld(event.getEntity()) && event.getAction() != PlayerInteractEvent.LeftClickBlock.Action.ABORT) event.setCanceled(true);
    }

    @SubscribeEvent
    static void onHitEntity(AttackEntityEvent event) {
        if (isHeld(event.getEntity())) event.setCanceled(true);
    }
}
