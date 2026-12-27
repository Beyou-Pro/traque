package dev.wyverncraft.beast;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.beast.rules.Appearing;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Where the great beasts of one dimension are, also those that are not loaded, so that no second one comes beside them. */
public final class Dwellers extends SavedData {
    private static final String NAME = "wyverncraft_beasts", TAG = "beasts";

    private record Dweller(UUID id, BlockPos at) {
        static final Codec<Dweller> CODEC = RecordCodecBuilder.create(fields -> fields.group(
                UUIDUtil.CODEC.fieldOf("id").forGetter(Dweller::id), BlockPos.CODEC.fieldOf("at").forGetter(Dweller::at)).apply(fields, Dweller::new));
    }

    /** A region whose beast is gone. */
    private record Empty(long region, long until) {
        static final Codec<Empty> CODEC = RecordCodecBuilder.create(fields -> fields.group(
                Codec.LONG.fieldOf("region").forGetter(Empty::region), Codec.LONG.fieldOf("until").forGetter(Empty::until)).apply(fields, Empty::new));
    }

    private static final Codec<Dwellers> CODEC = RecordCodecBuilder.create(fields -> fields.group(
            Dweller.CODEC.listOf().fieldOf("dwellers").forGetter(all -> all.dwellers.entrySet().stream()
                    .map(dweller -> new Dweller(dweller.getKey(), dweller.getValue())).toList()),
            Empty.CODEC.listOf().fieldOf("empty").forGetter(all -> all.emptyUntil.entrySet().stream()
                    .map(empty -> new Empty(empty.getKey(), empty.getValue())).toList())).apply(fields, Dwellers::new));

    private final Map<UUID, BlockPos> dwellers = new HashMap<>();
    private final Map<Long, Long> emptyUntil = new HashMap<>();

    private Dwellers(List<Dweller> dwellers, List<Empty> empty) {
        dwellers.forEach(dweller -> this.dwellers.put(dweller.id(), dweller.at()));
        empty.forEach(region -> emptyUntil.put(region.region(), region.until()));
    }

    public static Dwellers of(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new Factory<>(() -> new Dwellers(List.of(), List.of()), Dwellers::load), NAME);
    }

    public static Dwellers load(CompoundTag tag, HolderLookup.Provider registries) {
        return CODEC.parse(NbtOps.INSTANCE, tag.get(TAG)).resultOrPartial(problem -> Wyverncraft.LOGGER.error("Beasts not read entirely: {}", problem))
                .orElseGet(() -> new Dwellers(List.of(), List.of()));
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.put(TAG, CODEC.encodeStart(NbtOps.INSTANCE, this).getOrThrow());
        return tag;
    }

    /** To call from time to time while the beast lives. */
    void see(Entity beast) {
        if (!beast.blockPosition().equals(dwellers.put(beast.getUUID(), beast.blockPosition()))) {
            setDirty();
        }
    }

    /** The beast died or left: its region stays empty for a while. */
    void gone(Entity beast) {
        if (dwellers.remove(beast.getUUID()) != null) {
            emptyUntil.put(Appearing.region(beast.getBlockX(), beast.getBlockZ()), beast.level().getGameTime() + Appearing.EMPTY_TICKS);
            setDirty();
        }
    }

    /** Whether another one can live there: the region is free, and nobody is close in the next ones. */
    boolean hasPlace(ServerLevel level, BlockPos at) {
        long region = Appearing.region(at.getX(), at.getZ()), now = level.getGameTime();
        if (emptyUntil.values().removeIf(until -> until <= now)) {
            setDirty();
        }
        return isAlone(level, at) && !emptyUntil.containsKey(region)
                && dwellers.values().stream().noneMatch(other -> Appearing.region(other.getX(), other.getZ()) == region);
    }

    boolean isAlone(ServerLevel level, BlockPos at) {
        // One that should be loaded and is not does not exist any more.
        if (dwellers.entrySet().removeIf(dweller -> level.areEntitiesLoaded(ChunkPos.asLong(dweller.getValue())) && level.getEntity(dweller.getKey()) == null)) {
            setDirty();
        }
        return dwellers.values().stream().noneMatch(other -> isWithin(other, at, Appearing.APART));
    }

    static boolean isWithin(BlockPos a, BlockPos b, int distance) {
        double x = a.getX() - b.getX(), z = a.getZ() - b.getZ();
        return x * x + z * z < (double) distance * distance;
    }
}
