package dev.wyverncraft.beast.carving;

import dev.wyverncraft.HunterData;
import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.combat.Combat;
import dev.wyverncraft.combat.Knockdowns;
import dev.wyverncraft.combat.rules.CombatRules;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/**
 * Carving: the weapon on the back, the use key held on a carcass. The client only says when the key goes down and up, the server counts the
 * time and decides what comes out.
 */
@EventBusSubscriber(modid = Wyverncraft.ID)
public final class Carving {
    /** One carving. */
    public static final int TICKS = 30;
    /** Blocks between the body of the hunter and the carcass. */
    private static final double REACH = 2;
    /** The server lets this much more, for the clocks and the places that differ a little. */
    private static final double LEEWAY = 1;
    /** Going further than this from where it began stops it. */
    private static final double STRAYS = 1;
    private static final double SEARCHED = 9, SEEN_FROM = 7;
    /** Cosine of the angle on each side of the look that still counts as in front: 65 degrees. */
    private static final double IN_FRONT = Math.cos(Math.toRadians(65));
    private static final int STROKE_TICKS = 8;

    /** What a player is carving, kept in {@link HunterData#CARVING}. */
    public record Work(int targetId, Vec3 from, int ticks) {
        public static final Work NONE = new Work(-1, Vec3.ZERO, 0);
    }

    private Carving() {}

    /** Whether the hands are free for it. Both sides. */
    public static boolean canCarve(Player player) {
        return player.isAlive() && !player.isSpectator() && !Knockdowns.isDown(player) && !player.isPassenger()
                && CombatRules.canUseItems(Combat.get(player));
    }

    /** The carcass within reach that the player looks at, or null. Both sides. */
    @Nullable
    public static Carcass aimedAt(Player player) {
        Vec3 eye = player.getEyePosition(), end = eye.add(player.getLookAngle().scale(SEEN_FROM));
        Carcass nearest = null;
        double least = Double.MAX_VALUE;
        for (Entity entity : player.level().getEntities(player, player.getBoundingBox().inflate(SEARCHED),
                other -> other instanceof Carcass carcass && carcass.isCarvable())) {
            Carcass carcass = (Carcass) entity;
            for (AABB box : carcass.carvingBoxes()) {
                AABB wide = box.inflate(0.25);
                double far = wide.contains(eye) ? 0 : wide.clip(eye, end).map(eye::distanceToSqr).orElse(Double.MAX_VALUE);
                if (far < least && isNear(player, carcass, REACH)) {
                    nearest = carcass;
                    least = far;
                }
            }
        }
        return nearest;
    }

    /**
     * The closest carcass within reach in front of the player, whether they look down at it or not, or null: seen from behind, a hunter who
     * stands before a body already looks at it. Both sides.
     *
     * @param kept the one being carved, which stays the one as long as it is in front
     */
    @Nullable
    public static Carcass inFrontOf(Player player, @Nullable Carcass kept) {
        Vec3 look = Vec3.directionFromRotation(0, player.getYRot());
        Carcass nearest = null;
        double least = Double.MAX_VALUE;
        for (Entity entity : player.level().getEntities(player, player.getBoundingBox().inflate(SEARCHED),
                other -> other instanceof Carcass carcass && carcass.isCarvable() && isNear(player, carcass, REACH))) {
            Carcass carcass = (Carcass) entity;
            for (AABB box : carcass.carvingBoxes()) {
                Vec3 way = new Vec3(Mth.clamp(player.getX(), box.minX, box.maxX) - player.getX(), 0,
                        Mth.clamp(player.getZ(), box.minZ, box.maxZ) - player.getZ());
                double far = way.length();
                if (far < 1e-3 || way.dot(look) >= far * IN_FRONT) {
                    if (carcass == kept) {
                        return kept;
                    }
                    if (far < least) {
                        nearest = carcass;
                        least = far;
                    }
                }
            }
        }
        return nearest;
    }

    private static boolean isNear(Player player, Carcass carcass, double reach) {
        AABB wide = player.getBoundingBox().inflate(reach);
        return carcass.carvingBoxes().stream().anyMatch(wide::intersects);
    }

    // Server side

    public static void answer(ServerPlayer player, CarveRequest request) {
        if (!request.held()) {
            stop(player);
            return;
        }
        Entity target = player.level().getEntity(request.targetId());
        if (target instanceof Carcass carcass && player.getData(HunterData.CARVING).targetId() != request.targetId() && isAble(player, carcass)) {
            player.setData(HunterData.CARVING, new Work(target.getId(), player.position(), 0));
            player.stopUsingItem();
            tell(player, target, carcass, true);
        } else if (target instanceof Carcass carcass && player.getData(HunterData.CARVING) == Work.NONE) {
            tell(player, target, carcass, false);
        }
    }

    private static boolean isAble(ServerPlayer player, Carcass carcass) {
        return canCarve(player) && carcass.isCarvable() && carcass.carvings().left(player.getUUID()) > 0 && isNear(player, carcass, REACH + LEEWAY);
    }

    /** Gives up what was not finished. */
    private static void stop(ServerPlayer player) {
        Work work = player.getData(HunterData.CARVING);
        if (work != Work.NONE) {
            player.setData(HunterData.CARVING, Work.NONE);
            if (player.level().getEntity(work.targetId()) instanceof Carcass carcass) {
                tell(player, (Entity) carcass, carcass, false);
            } else {
                PacketDistributor.sendToPlayer(player, new CarvingChanged(work.targetId(), 0, false));
            }
        }
    }

    private static void tell(ServerPlayer player, Entity target, Carcass carcass, boolean running) {
        PacketDistributor.sendToPlayer(player, new CarvingChanged(target.getId(), carcass.carvings().left(player.getUUID()), running));
    }

    /** For a player who comes back to a carcass they had begun. */
    public static void showTo(ServerPlayer player, Entity target, Carcass carcass) {
        tell(player, target, carcass, false);
    }

    /** Whoever sees it learns again what is left for them. */
    public static void showToAll(Entity target, Carcass carcass) {
        if (target.level() instanceof ServerLevel level) {
            level.getChunkSource().chunkMap.getPlayers(target.chunkPosition(), false).forEach(player -> showTo(player, target, carcass));
        }
    }

    @SubscribeEvent
    static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        Work work = player.getData(HunterData.CARVING);
        if (work == Work.NONE) {
            return;
        }
        if (!(player.level().getEntity(work.targetId()) instanceof Carcass carcass) || !isAble(player, carcass)
                || player.position().distanceToSqr(work.from()) > STRAYS * STRAYS) {
            stop(player);
            return;
        }
        int ticks = work.ticks() + 1;
        if (ticks < TICKS) {
            player.setData(HunterData.CARVING, new Work(work.targetId(), work.from(), ticks));
            if (ticks % STROKE_TICKS == 1) {
                player.swing(InteractionHand.MAIN_HAND, true);
                player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SHEEP_SHEAR, SoundSource.PLAYERS,
                        0.7f, 0.6f + 0.1f * player.getRandom().nextFloat());
            }
            return;
        }
        player.setData(HunterData.CARVING, Work.NONE);
        // Counted before anything is given.
        if (carcass.carvings().take(player.getUUID())) {
            Rewards.give(player, (Entity) carcass, carcass.carvingLoot(), Component.translatable("message.wyverncraft.carved"));
        }
        tell(player, (Entity) carcass, carcass, false);
    }

    @SubscribeEvent
    static void onHurt(LivingDamageEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            stop(player);
        }
    }
}
