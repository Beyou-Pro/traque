package dev.wyverncraft.beast;

import dev.wyverncraft.Wyverncraft;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.ServerLevelData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/** The storm that a beast calls for a short time. The weather is that of the whole server: it comes back as it was, also after a restart. */
@EventBusSubscriber(modid = Wyverncraft.ID)
public final class BeastStorm extends SavedData {
    private static final String NAME = "wyverncraft_storm";
    private static final String LEFT = "Left", CLEAR = "ClearTime", RAIN = "RainTime", THUNDER = "ThunderTime", RAINING = "Raining", THUNDERING = "Thundering";
    /** The game never ends it by itself before we do. */
    private static final int MARGIN = 20 * 60;

    private int left;
    // The weather before it
    private int clearTime, rainTime, thunderTime;
    private boolean raining, thundering;

    private static BeastStorm of(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(new Factory<>(BeastStorm::new, BeastStorm::load), NAME);
    }

    private static ServerLevelData weather(ServerLevel level) {
        return (ServerLevelData) level.getServer().overworld().getLevelData();
    }

    /** Ticks before the storm of a beast ends, 0 without one. */
    public static int left(ServerLevel level) {
        return of(level).left;
    }

    /** A thunderstorm that no beast called. */
    public static boolean isNatural(ServerLevel level) {
        return level.isThundering() && left(level) == 0;
    }

    /** From now on and for at least this long. Nothing changes under a storm that was already there, nor in a world without a sky. */
    public static void raise(ServerLevel level, int ticks) {
        if (!level.dimensionType().hasSkyLight() || level.dimensionType().hasCeiling()) {
            return;
        }
        BeastStorm storm = of(level);
        ServerLevelData weather = weather(level);
        if (storm.left == 0) {
            if (weather.isRaining() && weather.isThundering()) {
                return;
            }
            storm.clearTime = weather.getClearWeatherTime();
            storm.rainTime = weather.getRainTime();
            storm.thunderTime = weather.getThunderTime();
            storm.raining = weather.isRaining();
            storm.thundering = weather.isThundering();
        }
        storm.left = Math.max(storm.left, ticks);
        storm.setDirty();
        level.getServer().overworld().setWeatherParameters(0, storm.left + MARGIN, true, true);
    }

    @SubscribeEvent
    static void onTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level && level.dimension() == Level.OVERWORLD) {
            tick(level);
        }
    }

    public static void tick(ServerLevel level) {
        BeastStorm storm = of(level);
        if (storm.left == 0) {
            return;
        }
        storm.setDirty();
        ServerLevelData weather = weather(level);
        if (!weather.isRaining() || !weather.isThundering()) {
            // Somebody slept or changed the weather: theirs stays.
            storm.left = 0;
        } else if (--storm.left == 0) {
            weather.setClearWeatherTime(storm.clearTime);
            weather.setRainTime(storm.rainTime);
            weather.setThunderTime(storm.thunderTime);
            weather.setRaining(storm.raining);
            weather.setThundering(storm.thundering);
        }
    }

    private static BeastStorm load(CompoundTag tag, HolderLookup.Provider registries) {
        var storm = new BeastStorm();
        storm.left = tag.getInt(LEFT);
        storm.clearTime = tag.getInt(CLEAR);
        storm.rainTime = tag.getInt(RAIN);
        storm.thunderTime = tag.getInt(THUNDER);
        storm.raining = tag.getBoolean(RAINING);
        storm.thundering = tag.getBoolean(THUNDERING);
        return storm;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt(LEFT, left);
        tag.putInt(CLEAR, clearTime);
        tag.putInt(RAIN, rainTime);
        tag.putInt(THUNDER, thunderTime);
        tag.putBoolean(RAINING, raining);
        tag.putBoolean(THUNDERING, thundering);
        return tag;
    }
}
