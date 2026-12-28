package dev.wyverncraft.client;

import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;

/** What a player can turn off, in {@code config/wyverncraft-effects.toml}. */
final class EffectsConfig {
    private static final ModConfigSpec SPEC;
    private static final ModConfigSpec.BooleanValue HIT_STOP, CAMERA_SHAKE;

    static {
        var builder = new ModConfigSpec.Builder().push("effects");
        HIT_STOP = builder.comment("Whether your own weapon stops for an instant when a heavy blow lands").define("hit_stop", true);
        CAMERA_SHAKE = builder.comment("Whether the view shakes when your blows land").define("camera_shake", true);
        SPEC = builder.pop().build();
    }

    private EffectsConfig() {}

    static void install(ModContainer mod) {
        mod.registerConfig(ModConfig.Type.CLIENT, SPEC, "wyverncraft-effects.toml");
    }

    static boolean stopsOnHit() {
        return SPEC.isLoaded() && HIT_STOP.get();
    }

    static boolean shakes() {
        return !SPEC.isLoaded() || CAMERA_SHAKE.get();
    }
}
