package dev.wyverncraft.beast;

import net.minecraft.SharedConstants;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;

/** What a server can change about the wounds of the great beasts and the focus attack, in {@code wyverncraft-wounds.toml}. */
public final class WoundConfig {
    private static final ModConfigSpec SPEC;
    private static final ModConfigSpec.DoubleValue THRESHOLD, GROWTH, SECONDS, HOLDS, DAMAGE, FOCUS_DAMAGE, FOCUS_CUT, FOCUS_STUN;

    static {
        var builder = new ModConfigSpec.Builder();
        THRESHOLD = builder.comment("Damage on one part that opens a wound there, in percent of the health of the beast").defineInRange("threshold", 12, 0.1, 100);
        GROWTH = builder.comment("Factor of that damage after each wound of the same part").defineInRange("growth", 1.5, 1, 10);
        SECONDS = builder.comment("How long a wound stays open").defineInRange("seconds", 45, 1, 3600.0);
        HOLDS = builder.comment("Damage of ordinary blows on an open wound after which it closes, in percent of the health of the beast")
                .defineInRange("holds", 12, 0.1, 100);
        DAMAGE = builder.comment("Factor of the damage of an ordinary blow on an open wound").defineInRange("damage", 1.5, 1, 100.0);
        FOCUS_DAMAGE = builder.comment("Factor of the damage of a focus attack, once it holds a wound").defineInRange("focus_damage", 2, 1, 100.0);
        FOCUS_CUT = builder.comment("Damage of each time the blade touches during the attack, before that last blow, as a part of it").defineInRange("focus_cut", 0.2, 0, 1);
        FOCUS_STUN = builder.comment("Seconds during which the beast stays stunned once the attack is over. It is stunned from the last blow on").defineInRange("focus_stun_seconds", 3, 0, 60.0);
        SPEC = builder.build();
    }

    private WoundConfig() {}

    public static void install(ModContainer mod) {
        mod.registerConfig(ModConfig.Type.SERVER, SPEC, "wyverncraft-wounds.toml");
    }

    /** Outside a world nothing is read yet. */
    private static float get(ModConfigSpec.DoubleValue value) {
        return (float) (double) (SPEC.isLoaded() ? value.get() : value.getDefault());
    }

    private static int ticks(ModConfigSpec.DoubleValue seconds) {
        return Math.round(get(seconds) * SharedConstants.TICKS_PER_SECOND);
    }

    public static BeastWounds.Limits limits(float maxHealth) {
        return new BeastWounds.Limits(maxHealth * get(THRESHOLD) / 100, get(GROWTH), ticks(SECONDS), maxHealth * get(HOLDS) / 100);
    }

    public static float damage() {
        return get(DAMAGE);
    }

    public static float focusDamage() {
        return get(FOCUS_DAMAGE);
    }

    public static float focusCut() {
        return get(FOCUS_CUT);
    }

    public static int focusStunTicks() {
        return ticks(FOCUS_STUN);
    }
}
