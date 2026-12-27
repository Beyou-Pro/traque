package dev.wyverncraft.client.camera;

import dev.wyverncraft.client.rules.CameraSettings;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.ModConfigSpec;

/** The settings of the camera, in {@code config/wyverncraft-client.toml}. */
public final class CameraConfig {
    private static final ModConfigSpec SPEC;
    private static final ModConfigSpec.DoubleValue DISTANCE, HEIGHT, SIDE;
    private static final ModConfigSpec.IntValue FIELD_OF_VIEW;
    private static final ModConfigSpec.EnumValue<CameraSettings.Active> ACTIVE;
    private static final ModConfigSpec.BooleanValue SWITCHES;
    private static final ModConfigSpec.EnumValue<CameraSettings.Follow> FOLLOW;

    static {
        var start = CameraSettings.DEFAULT;
        var builder = new ModConfigSpec.Builder().push("camera");
        DISTANCE = builder.comment("Blocks behind the hunter").defineInRange("distance", start.distance(), CameraSettings.CLOSEST, CameraSettings.FARTHEST);
        HEIGHT = builder.comment("Blocks above the eyes").defineInRange("height", start.height(), 0, CameraSettings.HIGHEST);
        SIDE = builder.comment("Blocks to the right of the hunter, negative to the left")
                .defineInRange("sideways", start.side(), -CameraSettings.WIDEST_SIDE, CameraSettings.WIDEST_SIDE);
        FIELD_OF_VIEW = builder.comment("Degrees, " + CameraSettings.NARROWEST + " to " + CameraSettings.WIDEST + ", or "
                + CameraSettings.SAME_AS_GAME + " to use the one of the game").defineInRange("field_of_view", start.fieldOfView(), 0, CameraSettings.WIDEST);
        ACTIVE = builder.comment("When the hunting view replaces the third person of the game").defineEnum("active", start.active());
        SWITCHES = builder.comment("Whether drawing the weapon changes to the hunting view, and sheathing it goes back").define("switches", start.switches());
        FOLLOW = builder.comment("Whether the view turns towards the part aimed at").defineEnum("follow", start.follow());
        SPEC = builder.pop().build();
    }

    private static CameraSettings settings = CameraSettings.DEFAULT;
    /** Changed since it was last written. */
    private static boolean unsaved;

    private CameraConfig() {}

    public static void install(IEventBus modBus, ModContainer mod) {
        mod.registerConfig(ModConfig.Type.CLIENT, SPEC);
        modBus.addListener((ModConfigEvent.Loading event) -> read(event));
        modBus.addListener((ModConfigEvent.Reloading event) -> read(event));
    }

    private static void read(ModConfigEvent event) {
        // The game reads the file again shortly after it was written, maybe while the player is already changing something else.
        if (event.getConfig().getSpec() == SPEC && !unsaved) {
            settings = new CameraSettings(DISTANCE.get(), HEIGHT.get(), SIDE.get(), FIELD_OF_VIEW.get(), ACTIVE.get(), SWITCHES.get(), FOLLOW.get());
        }
    }

    public static CameraSettings get() {
        return settings;
    }

    /** Takes effect at once. {@link #save} writes it. */
    public static void set(CameraSettings chosen) {
        settings = chosen;
        unsaved = true;
    }

    public static void save() {
        DISTANCE.set(settings.distance());
        HEIGHT.set(settings.height());
        SIDE.set(settings.side());
        FIELD_OF_VIEW.set(settings.fieldOfView());
        ACTIVE.set(settings.active());
        SWITCHES.set(settings.switches());
        FOLLOW.set(settings.follow());
        SPEC.save();
        unsaved = false;
    }
}
