package dev.wyverncraft.beast;

import dev.wyverncraft.beast.rules.GalevoltCharge;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;

/** What a server can change about the Galevolt, in {@code wyverncraft-server.toml}. Clients get the same values: the length of its exhaustion is drawn. */
public final class GalevoltConfig {
    private static final ModConfigSpec SPEC;
    private static final ModConfigSpec.DoubleValue DAMAGE, SPEED, DETECTION, PAUSES, RECOVERY, CHARGE_GAIN;
    private static final ModConfigSpec.IntValue CHARGING, CHARGED, ON_THE_GROUND;
    private static final ModConfigSpec.BooleanValue DEPOSITS, FLIES;

    static {
        var ordinary = GalevoltCharge.Thresholds.ORDINARY;
        var builder = new ModConfigSpec.Builder().push("galevolt");
        DAMAGE = builder.comment("How much its attacks hurt, 1 being the ordinary").defineInRange("damage", 1, 0, 10.0);
        SPEED = builder.comment("How fast it walks, runs and flies").defineInRange("speed", 1, 0.25, 2);
        DETECTION = builder.comment("Blocks from which it sees a player").defineInRange("detection_range", 40, 8, 64.0);
        PAUSES = builder.comment("How long it waits between two attacks").defineInRange("pauses", 1, 0.25, 4);
        RECOVERY = builder.comment("How long it stays exhausted after its great discharge").defineInRange("recovery", 1, 0.25, 4);
        ON_THE_GROUND = builder.comment("Seconds that it spends on the ground before it can fly again").defineInRange("ground_seconds", 20, 0, 600);
        FLIES = builder.comment("Whether it flies").define("flies", true);
        CHARGE_GAIN = builder.comment("How fast it charges").defineInRange("charge_gain", 1, 0, 10.0);
        CHARGING = builder.comment("Charge from which small arcs run on it and it can throw its beam, out of " + GalevoltCharge.MOST)
                .defineInRange("charging_from", ordinary.charging(), 0, GalevoltCharge.MOST);
        CHARGED = builder.comment("Charge from which it hurts more").defineInRange("charged_from", ordinary.charged(), 0, GalevoltCharge.MOST);
        DEPOSITS = builder.comment("Whether it leaves fulgurite on the sand").define("fulgurite_deposits", true);
        SPEC = builder.pop().build();
    }

    private GalevoltConfig() {}

    public static void install(ModContainer mod) {
        mod.registerConfig(ModConfig.Type.SERVER, SPEC);
    }

    /** Outside a world nothing is read yet. */
    private static <T> T get(ModConfigSpec.ConfigValue<T> value) {
        return SPEC.isLoaded() ? value.get() : value.getDefault();
    }

    static double damage() {
        return get(DAMAGE);
    }

    static double speed() {
        return get(SPEED);
    }

    static double detection() {
        return get(DETECTION);
    }

    static double pauses() {
        return get(PAUSES);
    }

    static double recovery() {
        return get(RECOVERY);
    }

    static int groundTicks() {
        return get(ON_THE_GROUND) * 20;
    }

    static boolean flies() {
        return get(FLIES);
    }

    static double chargeGain() {
        return get(CHARGE_GAIN);
    }

    static GalevoltCharge.Thresholds thresholds() {
        return new GalevoltCharge.Thresholds(get(CHARGING), get(CHARGED));
    }

    static boolean leavesDeposits() {
        return get(DEPOSITS);
    }
}
