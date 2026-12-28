package dev.wyverncraft.beast;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.beast.rules.Appearing;
import dev.wyverncraft.beast.rules.Appearing.Moment;
import dev.wyverncraft.hub.Hub;
import dev.wyverncraft.hunt.Contracts;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

/**
 * The beasts that appear by themselves, one for each region of the world at most. {@link Habitat} says where and how often, {@link Appearing}
 * holds the rest. The rank of the hunters changes nothing. Nothing is loaded nor made for it.
 */
@EventBusSubscriber(modid = Wyverncraft.ID)
public final class BeastSpawning {
    public static final GameRules.Key<GameRules.BooleanValue> RULE =
            GameRules.register("doBeastSpawning", GameRules.Category.SPAWNING, GameRules.BooleanValue.create(true));

    /** Where a species lives, and its chances out of 100 at each try. From {@code data/wyverncraft/data_maps/entity_type/habitat.json}. */
    public record Habitat(TagKey<Biome> biomes, float clearDay, float clearNight, float rain, float thunder) {
        private static final Codec<Float> CHANCE = Codec.floatRange(0, 100);
        private static final Codec<Habitat> CODEC = RecordCodecBuilder.create(fields -> fields.group(
                TagKey.hashedCodec(Registries.BIOME).fieldOf("biomes").forGetter(Habitat::biomes),
                CHANCE.optionalFieldOf("clear_day", 0f).forGetter(Habitat::clearDay),
                CHANCE.optionalFieldOf("clear_night", 0f).forGetter(Habitat::clearNight),
                CHANCE.optionalFieldOf("rain", 0f).forGetter(Habitat::rain),
                CHANCE.optionalFieldOf("thunder", 0f).forGetter(Habitat::thunder)).apply(fields, Habitat::new));

        public float at(Moment moment) {
            return switch (moment) {
                case CLEAR_DAY -> clearDay;
                case CLEAR_NIGHT -> clearNight;
                case RAIN -> rain;
                case THUNDER -> thunder;
            };
        }

        /** When it is seen the most. */
        public Moment best() {
            return Arrays.stream(Moment.values()).max(Comparator.comparingDouble(this::at)).orElseThrow();
        }
    }

    private static final DataMapType<EntityType<?>, Habitat> HABITATS =
            DataMapType.builder(Wyverncraft.id("habitat"), Registries.ENTITY_TYPE, Habitat.CODEC).synced(Habitat.CODEC, false).build();

    private BeastSpawning() {}

    static void register(RegisterDataMapTypesEvent event) {
        event.register(HABITATS);
    }

    /** Null for what never appears by itself. */
    @Nullable
    public static Habitat habitat(EntityType<?> species) {
        return BuiltInRegistries.ENTITY_TYPE.wrapAsHolder(species).getData(HABITATS);
    }

    @SubscribeEvent
    static void onTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level && level.getGameTime() % Appearing.TICKS == 0 && isAllowed(level)) {
            // One chance for each region, however many players are around.
            Map<Long, BlockPos> places = new HashMap<>();
            for (ServerPlayer player : level.players()) {
                if (!player.isSpectator()) {
                    lookAround(level, player.blockPosition(), places);
                }
            }
            places.values().forEach(at -> tryAt(level, at, level.random.nextDouble()));
        }
    }

    public static boolean isAllowed(ServerLevel level) {
        return level.getGameRules().getBoolean(RULE) && level.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING)
                && level.getDifficulty() != Difficulty.PEACEFUL;
    }

    /** Keeps the first good place found in each region. */
    private static void lookAround(ServerLevel level, BlockPos player, Map<Long, BlockPos> places) {
        RandomSource random = level.random;
        for (int i = 0; i < Appearing.PLACES; i++) {
            double angle = random.nextDouble() * Mth.TWO_PI, far = Mth.lerp(random.nextDouble(), Appearing.FROM_PLAYERS, Appearing.TO_PLAYERS);
            int x = Mth.floor(player.getX() + Math.cos(angle) * far), z = Mth.floor(player.getZ() + Math.sin(angle) * far);
            long region = Appearing.region(x, z);
            if (!places.containsKey(region) && level.isPositionEntityTicking(new BlockPos(x, player.getY(), z))) {
                BlockPos at = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, new BlockPos(x, 0, z));
                if (!species(level, at).isEmpty() && isGoodPlace(level, at)) {
                    places.put(region, at);
                }
            }
        }
    }

    /** Those that live there, whatever the moment. */
    private static List<EntityType<?>> species(ServerLevel level, BlockPos at) {
        var biome = level.getBiome(at);
        List<EntityType<?>> species = new ArrayList<>();
        BuiltInRegistries.ENTITY_TYPE.getDataMap(HABITATS).forEach((key, habitat) -> {
            if (biome.is(habitat.biomes())) {
                species.add(BuiltInRegistries.ENTITY_TYPE.get(key));
            }
        });
        return species;
    }

    public static Moment moment(ServerLevel level, BlockPos at) {
        return Moment.of(level.getDayTime(), level.isRaining() && level.getBiome(at).value().hasPrecipitation(), BeastStorm.isNatural(level));
    }

    /**
     * One chance for something to appear at this good place.
     *
     * @param random from 0 included to 1 excluded
     * @return what appeared, or null
     */
    @Nullable
    public static Mob tryAt(ServerLevel level, BlockPos at, double random) {
        List<EntityType<?>> species = species(level, at);
        Moment moment = moment(level, at);
        int chosen = Appearing.pick(species.stream().map(one -> habitat(one).at(moment)).toList(), random);
        // Another one may have come next to it at this very tick.
        return chosen < 0 || !Dwellers.of(level).hasPlace(level, at) ? null : appear(level, species.get(chosen), at, MobSpawnType.NATURAL);
    }

    /** Puts one there. Null for what is no creature. */
    @Nullable
    public static Mob appear(ServerLevel level, EntityType<?> species, BlockPos at, MobSpawnType reason) {
        if (!(species.create(level) instanceof Mob beast)) {
            return null;
        }
        beast.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, level.random.nextFloat() * 360, 0);
        EventHooks.finalizeMobSpawn(beast, level, level.getCurrentDifficultyAt(at), reason, null);
        level.addFreshEntity(beast);
        Dwellers.of(level).see(beast);
        return beast;
    }

    /** Whether one could live there now, whatever the biome and the moment. */
    public static boolean isGoodPlace(ServerLevel level, BlockPos at) {
        return isFarFromHomes(level, at) && !level.hasNearbyAlivePlayer(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, Appearing.FROM_PLAYERS)
                && hasRoom(level, at) && Dwellers.of(level).hasPlace(level, at) && !Contracts.isKept(level, at);
    }

    /** Whether no other great beast is close, whatever the regions. */
    public static boolean isAlone(ServerLevel level, BlockPos at) {
        return Dwellers.of(level).isAlone(level, at);
    }

    /** From the beginning of the world, from the hub, and from the beds of those who are connected. */
    public static boolean isFarFromHomes(ServerLevel level, BlockPos at) {
        BlockPos hub = Hub.middle(level);
        return !Dwellers.isWithin(level.getSharedSpawnPos(), at, Appearing.FROM_SPAWN) && (hub == null || !Dwellers.isWithin(hub, at, Appearing.FROM_SPAWN))
                && level.getServer().getPlayerList().getPlayers().stream()
                .noneMatch(player -> player.getRespawnPosition() != null && player.getRespawnDimension() == level.dimension()
                        && Dwellers.isWithin(player.getRespawnPosition(), at, Appearing.FROM_BED));
    }

    /** On dry and nearly flat ground, with nothing above: no tree, no roof. */
    public static boolean hasRoom(ServerLevel level, BlockPos at) {
        int room = Appearing.ROOM;
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING, at.getX(), at.getZ()) == at.getY()
                && Appearing.isFlat(at.getY(), IntStream.rangeClosed(-room, room).flatMap(x -> IntStream.rangeClosed(-room, room)
                .map(z -> level.getHeight(Heightmap.Types.MOTION_BLOCKING, at.getX() + x, at.getZ() + z))))
                && BlockPos.betweenClosedStream(at.offset(-room, -1 - Appearing.SLOPE, -room), at.offset(room, Appearing.SLOPE, room))
                .allMatch(block -> level.getFluidState(block).isEmpty());
    }
}
