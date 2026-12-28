package dev.wyverncraft.hub;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.hub.rules.Grounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.gametest.GameTestHooks;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/** Where the hub of this world is. A new world gets one, unless it is made without structures. */
@EventBusSubscriber(modid = Wyverncraft.ID)
public final class Hub extends SavedData {
    private static final String NAME = "wyverncraft_hub", TAG = "hub";
    /** People arrive on a square, not on a roof. */
    private static final int ARRIVAL_RADIUS = 2;

    private record Saved(Optional<BlockPos> middle, boolean built) {
        static final Codec<Saved> CODEC = RecordCodecBuilder.create(fields -> fields.group(
                BlockPos.CODEC.optionalFieldOf("middle").forGetter(Saved::middle), Codec.BOOL.fieldOf("built").forGetter(Saved::built)).apply(fields, Saved::new));
    }

    /** At the level of its ground. Known before it is built: the world begins with that. */
    @Nullable
    private BlockPos middle;
    private boolean built;

    private static Hub of(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(new Factory<>(Hub::new, Hub::load), NAME);
    }

    private static Hub load(CompoundTag tag, HolderLookup.Provider registries) {
        var hub = new Hub();
        Saved.CODEC.parse(NbtOps.INSTANCE, tag.get(TAG)).resultOrPartial(problem -> Wyverncraft.LOGGER.error("Hub not read: {}", problem)).ifPresent(saved -> {
            hub.middle = saved.middle().orElse(null);
            hub.built = saved.built();
        });
        return hub;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.put(TAG, Saved.CODEC.encodeStart(NbtOps.INSTANCE, new Saved(Optional.ofNullable(middle), built)).getOrThrow());
        return tag;
    }

    /** Null where there is none. */
    @Nullable
    public static BlockPos middle(ServerLevel level) {
        if (level.dimension() != Level.OVERWORLD) {
            return null;
        }
        Hub hub = of(level);
        return hub.built ? hub.middle : null;
    }

    /** Whether this is close enough to a hub for its peace, whatever the height. */
    public static boolean isInside(ServerLevel level, double x, double z) {
        BlockPos middle = middle(level);
        return middle != null && Grounds.isInside(x - middle.getX(), z - middle.getZ());
    }

    public static boolean isInside(Entity entity) {
        return entity.level() instanceof ServerLevel level && isInside(level, entity.getX(), entity.getZ());
    }

    /** Builds one around this place, and makes the world begin there. The one before stays where it was, but its peace ends. */
    public static void build(ServerLevel level, BlockPos middle) {
        BlockPos arrival = HubBuilder.build(level, middle);
        if (arrival == null) {
            return;
        }
        Hub hub = of(level);
        hub.middle = middle.immutable();
        hub.built = true;
        hub.setDirty();
        level.setDefaultSpawnPos(arrival, 180);
        level.getGameRules().getRule(GameRules.RULE_SPAWN_RADIUS).set(ARRIVAL_RADIUS, level.getServer());
        Wyverncraft.LOGGER.info("The hub is at {}", middle);
    }

    // A new world: the place first, since the game loads the land around it, then the hub on that land.

    @SubscribeEvent(priority = EventPriority.LOW)
    static void onNewWorld(LevelEvent.CreateSpawnPosition event) {
        if (event.getLevel() instanceof ServerLevel level && level.dimension() == Level.OVERWORLD && !GameTestHooks.isGametestServer()
                && level.getServer().getWorldData().worldGenOptions().generateStructures()) {
            BlockPos middle = HubSite.find(level);
            if (middle == null) {
                Wyverncraft.LOGGER.warn("No land for a hub: the world begins without one");
                return;
            }
            Hub hub = of(level);
            hub.middle = middle;
            hub.setDirty();
            event.getSettings().setSpawn(middle.above(), 180);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void onStarted(ServerStartedEvent event) {
        ServerLevel level = event.getServer().overworld();
        Hub hub = of(level);
        if (hub.middle != null && !hub.built) {
            build(level, HubSite.settle(level, hub.middle));
        }
    }

    // The game always turns people south when they come to life. The hub is on the other side.

    @SubscribeEvent
    static void onFirstLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && player.getStats().getValue(Stats.CUSTOM.get(Stats.PLAY_TIME)) == 0) {
            faceTheHub(player);
        }
    }

    @SubscribeEvent
    static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && player.getRespawnPosition() == null) {
            faceTheHub(player);
        }
    }

    private static void faceTheHub(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        if (isInside(player) && player.blockPosition().closerThan(level.getSharedSpawnPos(), ARRIVAL_RADIUS * 3)) {
            player.connection.teleport(player.getX(), player.getY(), player.getZ(), level.getSharedSpawnAngle(), 0);
        }
    }
}
