package dev.wyverncraft.ailment;

import dev.wyverncraft.ailment.rules.Gauge;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;

/** What a server can change about stunning and exhausting creatures, in {@code wyverncraft-ailments.toml}. */
public final class AilmentConfig {
    private static final ModConfigSpec SPEC;
    private static final Kind STUN, EXHAUSTION;
    private static final ModConfigSpec.DoubleValue EXHAUSTED_SPEED;

    static {
        var builder = new ModConfigSpec.Builder();
        STUN = new Kind(builder, "stun", "Blows of a hammer on the head stun", 40, 120, 5);
        EXHAUSTION = new Kind(builder, "exhaustion", "Any blow of a hammer exhausts", 60, 180, 15);
        EXHAUSTED_SPEED = builder.comment("Speed of an exhausted creature, 1 being the ordinary").defineInRange("exhausted_speed", 0.6, 0.1, 1);
        SPEC = builder.build();
    }

    private AilmentConfig() {}

    private record Kind(ModConfigSpec.DoubleValue threshold, ModConfigSpec.DoubleValue bossThreshold, ModConfigSpec.DoubleValue growth,
                        ModConfigSpec.DoubleValue decay, ModConfigSpec.DoubleValue seconds) {
        private Kind(ModConfigSpec.Builder builder, String name, String what, double threshold, double boss, double seconds) {
            this(builder.comment(what).push(name).comment("What the blows must add up to").defineInRange("threshold", threshold, 1, 10000),
                    builder.comment("The same for great beasts and bosses").defineInRange("boss_threshold", boss, 1, 10000),
                    builder.comment("Factor of what it takes after each time").defineInRange("growth", 1.5, 1, 10),
                    builder.comment("What each second takes back").defineInRange("lost_per_second", 1, 0, 100.0),
                    builder.comment("How long it lasts").defineInRange("seconds", seconds, 0.5, 60));
            builder.pop();
        }

        private Gauge.Limits limits(boolean boss) {
            return new Gauge.Limits(get(boss ? bossThreshold : threshold), get(growth), get(decay) / 20, Math.round(get(seconds) * 20));
        }
    }

    static void install(ModContainer mod) {
        mod.registerConfig(ModConfig.Type.SERVER, SPEC, "wyverncraft-ailments.toml");
    }

    /** Outside a world nothing is read yet. */
    private static float get(ModConfigSpec.DoubleValue value) {
        return (float) (double) (SPEC.isLoaded() ? value.get() : value.getDefault());
    }

    static Gauge.Limits stun(boolean boss) {
        return STUN.limits(boss);
    }

    static Gauge.Limits exhaustion(boolean boss) {
        return EXHAUSTION.limits(boss);
    }

    static float exhaustedSpeed() {
        return get(EXHAUSTED_SPEED);
    }
}
