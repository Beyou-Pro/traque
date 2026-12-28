package dev.wyverncraft.beast;

import dev.wyverncraft.beast.rules.Appearing;
import dev.wyverncraft.beast.rules.Territory;
import dev.wyverncraft.hub.Hub;
import dev.wyverncraft.hunt.Hunts;
import dev.wyverncraft.hunt.rules.Engagement;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** The place of one great beast in the world, and who it fights: its home, its hunters, when it leaves. Server side. */
final class BeastTerritory {
    /** How often it tells where it is. */
    private static final int DWELLS_TICKS = 40;
    private static final String HUNTERS_TAG = "Hunters", NATURAL_TAG = "Natural", SEEN_TAG = "Seen", HOME_TAG = "Home", RESERVED_TAG = "Reserved",
            RESTS_TAG = "RestsUntil", CONTRACT_TAG = "ForContract";

    private final GreatBeast<?, ?> beast;
    /** Every player who hurt it. */
    private final Set<UUID> hunters = new HashSet<>();
    private final Engagement engagement = new Engagement();
    /** It appeared by itself. Then the last time when somebody was close to it. */
    private boolean natural;
    private long seen;
    /** It only exists for a contract. */
    private boolean forContract;
    /** The middle of its territory: where it was on its first tick. */
    @Nullable
    private BlockPos home;
    /** Whether it knows that somebody hunts it, and until when nobody can after that. */
    private boolean reserved;
    private long restsUntil;
    /** On its way home for this many ticks, or 0. */
    private int returnTicks;

    BeastTerritory(GreatBeast<?, ?> beast) {
        this.beast = beast;
    }

    void appear(boolean natural) {
        this.natural = natural;
        seen = beast.level().getGameTime();
    }

    void save(CompoundTag tag) {
        var players = new ListTag();
        hunters.forEach(player -> players.add(NbtUtils.createUUID(player)));
        tag.put(HUNTERS_TAG, players);
        if (natural) {
            tag.putBoolean(NATURAL_TAG, true);
            tag.putLong(SEEN_TAG, seen);
        }
        if (home != null) {
            tag.put(HOME_TAG, NbtUtils.writeBlockPos(home));
        }
        tag.putBoolean(RESERVED_TAG, reserved);
        tag.putLong(RESTS_TAG, restsUntil);
        tag.putBoolean(CONTRACT_TAG, forContract);
    }

    void load(CompoundTag tag) {
        hunters.clear();
        tag.getList(HUNTERS_TAG, Tag.TAG_INT_ARRAY).forEach(player -> hunters.add(NbtUtils.loadUUID(player)));
        natural = tag.getBoolean(NATURAL_TAG);
        seen = tag.getLong(SEEN_TAG);
        settle(NbtUtils.readBlockPos(tag, HOME_TAG).orElse(null));
        reserved = tag.getBoolean(RESERVED_TAG);
        restsUntil = tag.getLong(RESTS_TAG);
        forContract = tag.getBoolean(CONTRACT_TAG);
    }

    // What it knows

    BlockPos home() {
        return home == null ? beast.blockPosition() : home;
    }

    boolean isNatural() {
        return natural;
    }

    Engagement engagement() {
        return engagement;
    }

    /** It has given up a chase and goes home. */
    boolean isReturning() {
        return returnTicks > 0;
    }

    boolean canBeReserved() {
        return beast.level().getGameTime() >= restsUntil;
    }

    void setForContract() {
        forContract = true;
        reserved = true;
    }

    boolean wasStruckBy(UUID player) {
        return hunters.contains(player);
    }

    void struckBy(UUID player) {
        hunters.add(player);
    }

    /** Somebody on its territory hurts it: it does not turn its back. */
    void stay() {
        returnTicks = 0;
    }

    private boolean isWounded() {
        return beast.getHealth() < beast.getMaxHealth() || !hunters.isEmpty();
    }

    // Each tick

    private void settle(@Nullable BlockPos at) {
        home = at;
        if (at != null) {
            beast.restrictTo(at, Territory.PATROL);
        }
    }

    void live() {
        var level = (ServerLevel) beast.level();
        if (home == null) {
            settle(beast.blockPosition());
        }
        if (beast.tickCount % DWELLS_TICKS == 1) {
            Dwellers.of(level).see(beast);
        }
        boolean hunted = Hunts.of(beast) != null;
        if (reserved && !hunted) {
            if (forContract) {
                level.sendParticles(ParticleTypes.POOF, beast.getX(), beast.getY() + beast.getHeight() / 2, beast.getZ(), 60, 1.5, 1.5, 1.5, 0.05);
                beast.discard();
                return;
            }
            recover();
        }
        reserved = hunted;
        LivingEntity target = beast.getTarget();
        double x = beast.getX() - home.getX() - 0.5, z = beast.getZ() - home.getZ() - 0.5;
        if (isReturning()) {
            returnTicks++;
            beast.setTarget(null);
            if (Territory.isWithin(x, z, Territory.HOME)) {
                returnTicks = 0;
            } else if (returnTicks > Territory.STUCK_TICKS && !level.hasNearbyAlivePlayer(beast.getX(), beast.getY(), beast.getZ(), Territory.UNSEEN_FROM)
                    && !level.hasNearbyAlivePlayer(home.getX(), home.getY(), home.getZ(), Territory.UNSEEN_FROM)) {
                beast.moveTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5);
                returnTicks = 0;
            }
        } else if (!Territory.isWithin(x, z, Territory.LIMIT) || Hub.isInside(beast) && !Hub.isInside(level, home.getX(), home.getZ())
                || target instanceof Player player && !Hunts.isOnTerritory(beast, player)) {
            goHome();
        } else if (target != null && !Hunts.mayFight(beast, target)) {
            beast.setTarget(null);
        } else if (target == null) {
            engagement.forget(level.getGameTime());
        }
    }

    private void goHome() {
        returnTicks = 1;
        beast.setTarget(null);
        beast.think(null, 0);
        beast.getNavigation().stop();
    }

    /** Its hunters gave up. What is broken stays broken: they already have what it gave. */
    private void recover() {
        beast.recover();
        hunters.clear();
        engagement.clear();
        restsUntil = beast.level().getGameTime() + Territory.REST_TICKS;
        goHome();
    }

    /** One that nobody hunts calls from time to time, and first when it appears, so that it can be found. */
    boolean isCalling() {
        return natural && Appearing.calls(beast.tickCount) && beast.getTarget() == null && !isWounded()
                && !beast.level().hasNearbyAlivePlayer(beast.getX(), beast.getY(), beast.getZ(), Appearing.CALLS_FROM);
    }

    /** One that appeared by itself, that nobody wounded and that nobody came close to for a long time. */
    boolean isForgotten() {
        if (!natural) {
            return false;
        }
        long now = beast.level().getGameTime();
        if (reserved || isWounded() || beast.isPersistenceRequired()
                || beast.level().hasNearbyAlivePlayer(beast.getX(), beast.getY(), beast.getZ(), Appearing.NEAR)) {
            seen = now;
            return false;
        }
        return Appearing.isForgotten(now, seen);
    }
}
