package dev.wyverncraft.client.camera;

import com.mojang.blaze3d.platform.InputConstants;
import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.client.rules.CameraSettings;
import dev.wyverncraft.client.rules.CameraView;
import dev.wyverncraft.client.rules.Ease;
import dev.wyverncraft.client.rules.Slack;
import dev.wyverncraft.client.rules.ViewSwitch;
import dev.wyverncraft.combat.Combat;
import dev.wyverncraft.combat.rules.CombatRules;
import net.minecraft.Util;
import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

/**
 * The camera behind the hunter, in the back third person of the game: further, higher, over a shoulder. The first person and the front view
 * stay the game's own, and so does the third person of anybody who rests, watches somebody else, or asked for it.
 */
@EventBusSubscriber(modid = Wyverncraft.ID, value = Dist.CLIENT)
public final class HuntingCamera {
    public static final KeyMapping SHOULDER_KEY = new KeyMapping("key.wyverncraft.shoulder", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_B,
            "key.categories.wyverncraft");

    /** Half of the room the camera needs around it: the closest thing it draws, in the corners of a wide view. */
    private static final double HALF_ROOM = 0.17, OFF_THE_WALL = 0.02;
    /** Blocks between the camera and the body of the hunter, who is not drawn when closer. Two values, not to flicker. */
    private static final double HIDDEN_BELOW = 0.35, SHOWN_ABOVE = 0.45;
    private static final double FIELD_HALF_LIFE = 0.09;
    /** This close to the eyes, the first person can take over. */
    private static final double IN_THE_EYES = 0.25;
    /** A game that was stuck for longer does not jump. */
    private static final double LONGEST_FRAME = 0.1;

    private static final ViewSwitch<CameraType> SWITCH = new ViewSwitch<>(CameraType.THIRD_PERSON_BACK);
    /** The first person to go back to, once the camera has reached the eyes. */
    private static boolean leaving;
    /** The next view starts from the eyes. */
    private static boolean entering;
    /** While its settings are open, it shows itself. */
    private static boolean preview;
    private static CameraType beforePreview;

    /** Where it stands between two views, or null when the game does its own thing. */
    @Nullable
    private static CameraView shown;
    private static final Slack BESIDE = new Slack(), BEHIND = new Slack(), ABOVE = new Slack();
    private static double field = 1;
    private static long lastFrame;
    private static double seconds;
    private static boolean hidden, drawingWorld;

    private HuntingCamera() {}

    // Which view

    public static boolean isBehind() {
        return Minecraft.getInstance().options.getCameraType() == CameraType.THIRD_PERSON_BACK;
    }

    /** Whether the view is ours now, or on its way to be. */
    static boolean isHunting() {
        var player = Minecraft.getInstance().player;
        return player != null && isBehind() && !leaving && (preview || CameraConfig.get().active() == CameraSettings.Active.ALWAYS
                || CombatRules.isWeaponOut(Combat.get(player)));
    }

    private static void show(CameraType type) {
        var mc = Minecraft.getInstance();
        CameraType before = mc.options.getCameraType();
        if (type != before) {
            mc.options.setCameraType(type);
            if (type.isFirstPerson() != before.isFirstPerson()) {
                mc.gameRenderer.checkEntityPostEffect(type.isFirstPerson() ? mc.getCameraEntity() : null);
            }
            mc.levelRenderer.needsUpdate();
        }
    }

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        while (SHOULDER_KEY.consumeClick()) {
            if (mc.player != null && mc.screen == null) {
                CameraConfig.set(CameraConfig.get().otherShoulder());
                CameraConfig.save();
                if (!isHunting()) {
                    mc.gui.setOverlayMessage(Component.translatable("hud.wyverncraft.shoulder",
                            CameraScreen.side(CameraConfig.get().side())), false);
                }
            }
        }
        if (mc.player == null || preview) {
            return;
        }
        CameraType now = mc.options.getCameraType();
        boolean out = CombatRules.isWeaponOut(Combat.get(mc.player));
        // On its way back to the eyes the view already counts as the first person, unless the player changed it meanwhile.
        leaving &= now == CameraType.THIRD_PERSON_BACK;
        CameraType next = SWITCH.tick(leaving ? CameraType.FIRST_PERSON : now, out, CameraConfig.get().switches());
        leaving = false;
        if (next.isFirstPerson() && now == CameraType.THIRD_PERSON_BACK) {
            leaving = true;
        } else {
            entering |= now.isFirstPerson() && next != now;
            show(next);
        }
    }

    /** The settings show what they change, even with the weapon on the back. */
    static void preview(boolean wanted) {
        var mc = Minecraft.getInstance();
        if (wanted == preview || mc.player == null) {
            preview &= wanted;
            return;
        }
        preview = wanted;
        if (wanted) {
            beforePreview = leaving ? CameraType.FIRST_PERSON : mc.options.getCameraType();
            leaving = false;
            entering = beforePreview.isFirstPerson();
            show(CameraType.THIRD_PERSON_BACK);
        } else {
            leaving = beforePreview.isFirstPerson() && !CombatRules.isWeaponOut(Combat.get(mc.player));
            if (!leaving) {
                show(beforePreview);
            }
        }
    }

    @SubscribeEvent
    static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        CameraType back = preview ? beforePreview : leaving ? CameraType.FIRST_PERSON : null;
        CameraType drawn = SWITCH.leave();
        if (drawn != null || back != null) {
            Minecraft.getInstance().options.setCameraType(drawn != null ? drawn : back);
        }
        preview = leaving = entering = hidden = false;
        shown = null;
    }

    // Where the camera stands

    private static boolean isOurs(Camera camera) {
        var mc = Minecraft.getInstance();
        return mc.player != null && camera.getEntity() == mc.player && isBehind() && !mc.player.isSpectator() && !mc.player.isSleeping();
    }

    /** Once per frame, before the camera is placed. The dips and the tilts of a fight are added to this. */
    @SubscribeEvent
    static void onAngles(ViewportEvent.ComputeCameraAngles event) {
        long now = Util.getNanos();
        seconds = Math.clamp((now - lastFrame) / 1e9, 0, LONGEST_FRAME);
        lastFrame = now;
        var mc = Minecraft.getInstance();
        boolean hunting = isOurs(event.getCamera()) && isHunting();
        int chosen = CameraConfig.get().fieldOfView();
        field = Ease.towards(field, hunting && chosen != CameraSettings.SAME_AS_GAME ? (double) chosen / mc.options.fov().get() : 1,
                FIELD_HALF_LIFE, seconds, 0.002);
        if (!isOurs(event.getCamera())) {
            forget();
            return;
        }
        CameraView wanted = leaving ? CameraView.EYES : hunting ? CameraConfig.get().view() : CameraView.GAME;
        if (entering) {
            shown = CameraView.EYES;
            entering = false;
        }
        shown = (shown == null ? wanted : shown).towards(wanted, seconds);
        if (leaving && shown.distance() < IN_THE_EYES) {
            leaving = false;
            // From the next frame on: this one is already on its way.
            mc.tell(() -> show(CameraType.FIRST_PERSON));
        }
        event.setPitch(event.getPitch() + (float) shown.tilt(event.getPitch()));
    }

    /** Degrees that the camera looks down more than the hunter, now. */
    static float tilt(float pitch) {
        return shown == null ? 0 : (float) shown.tilt(pitch);
    }

    private static void forget() {
        shown = null;
        BESIDE.forget();
        BEHIND.forget();
        ABOVE.forget();
        hidden = false;
    }

    /**
     * Called by {@link dev.wyverncraft.mixin.CameraMixin} when the game would step back from the eyes.
     *
     * @return where to stand, or null to let the game do it
     */
    @Nullable
    public static Vec3 place(Camera camera, float scale) {
        if (shown == null || !isOurs(camera)) {
            return null;
        }
        if (shown.equals(CameraView.GAME)) {
            BESIDE.forget();
            BEHIND.forget();
            ABOVE.forget();
            hidden = false;
            return null;
        }
        Vec3 eyes = camera.getPosition();
        // First above the shoulder, then straight back from there: no wall can be between the hunter and the camera.
        Vec3 beside = Vec3.directionFromRotation(0, camera.getYRot() + 90).scale(shown.side() * scale).add(0, shown.pivot() * scale, 0);
        // Squared: next to a wall it keeps some room from it, or the slightest turn would leave none behind.
        double aside = free(camera, eyes, beside);
        Vec3 pivot = eyes.add(beside.scale(BESIDE.take(aside * aside, seconds)));
        Vec3 behind = Vec3.directionFromRotation(camera.getXRot(), camera.getYRot()).scale(-1);
        double distance = shown.distance() * scale, room = BEHIND.take(distance * free(camera, pivot, behind.scale(distance)), seconds);
        Vec3 back = pivot.add(behind.scale(room)), up = new Vec3(0, shown.rise(room / scale) * scale, 0);
        Vec3 place = back.add(up.scale(ABOVE.take(free(camera, back, up), seconds)));
        double away = Math.sqrt(camera.getEntity().getBoundingBox().distanceToSqr(place));
        hidden = away < (hidden ? SHOWN_ABOVE : HIDDEN_BELOW);
        return place;
    }

    /** The part of this way that the camera can go, from 0 to 1, with the room it needs. */
    private static double free(Camera camera, Vec3 from, Vec3 way) {
        double length = way.length(), free = 1;
        if (length < 1e-4) {
            return free;
        }
        var level = Minecraft.getInstance().level;
        for (int i = 0; i < 9; i++) {
            // The middle, then the corners.
            Vec3 corner = i == 8 ? from : from.add(HALF_ROOM * ((i & 1) * 2 - 1), HALF_ROOM * ((i >> 1 & 1) * 2 - 1), HALF_ROOM * ((i >> 2 & 1) * 2 - 1));
            var wall = level.clip(new ClipContext(corner, corner.add(way), ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, camera.getEntity()));
            if (wall.getType() != HitResult.Type.MISS) {
                free = Math.min(free, Math.max(0, wall.getLocation().distanceTo(corner) - OFF_THE_WALL) / length);
            }
        }
        return free;
    }

    @SubscribeEvent
    static void onField(ViewportEvent.ComputeFov event) {
        if (event.usedConfiguredFov() && isBehind()) {
            event.setFOV(event.getFOV() * field);
        }
    }

    // The hunter

    /** Our own picture in a screen is not hidden, only the one in the world. */
    @SubscribeEvent
    static void onStage(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_SKY) {
            drawingWorld = true;
        } else if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_LEVEL) {
            drawingWorld = false;
        }
    }

    @SubscribeEvent
    static void onHunter(RenderPlayerEvent.Pre event) {
        if (hidden && drawingWorld && event.getEntity() == Minecraft.getInstance().player) {
            event.setCanceled(true);
        }
    }
}
