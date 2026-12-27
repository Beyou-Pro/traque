package dev.wyverncraft.client.rules;

import dev.wyverncraft.client.rules.CameraSettings.Active;
import dev.wyverncraft.client.rules.CameraSettings.Follow;
import dev.wyverncraft.client.rules.CameraSettings.Preset;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CameraRulesTest {
    // Movements

    @Test
    void theSameWayAtAnyFrameRate() {
        for (int frames : new int[] {30, 60, 145, 500}) {
            var view = CameraView.EYES;
            for (int i = 0; i < frames / 5; i++) view = view.towards(new CameraView(5, 1.4, 1.1), 1.0 / frames);
            assertEquals(5 * (1 - Math.pow(0.5, 0.2 / 0.09)), view.distance(), 0.02, frames + " frames a second");
        }
    }

    @Test
    void itArrivesAndStays() {
        CameraView wanted = CameraSettings.DEFAULT.with(Preset.WIDE).view(), view = CameraView.GAME;
        for (int i = 0; i < 120; i++) view = view.towards(wanted, 1 / 60.0);
        assertEquals(wanted, view);
    }

    @Test
    void theRoomShrinksAtOnceAndComesBackSoftly() {
        var room = new Slack();
        assertEquals(5, room.take(5, 0.016), "no delay the first time");
        assertEquals(1, room.take(1, 0.016), "never through a wall, not even for one frame");
        double before = 1;
        for (int i = 0; i < 60; i++) {
            double now = room.take(5, 0.016);
            assertTrue(now >= before && now - before < 0.5, "from " + before + " to " + now);
            before = now;
        }
        assertEquals(5, before, 0.05);
        assertEquals(2, room.take(2, 0));
    }

    /** Whatever the walls do from one frame to the next, the camera is never further than they allow. */
    @Test
    void neverFurtherThanTheWalls() {
        var room = new Slack();
        for (int i = 0; i < 2000; i++) {
            double free = 5 + 5 * Math.sin(i * 0.7) * Math.cos(i * 0.13);
            assertTrue(room.take(free, 0.016) <= free + 1e-9);
        }
    }

    // Views

    @Test
    void aWallCloseBehindSendsItOverTheHead() {
        for (Preset preset : Preset.values()) {
            CameraView view = CameraSettings.DEFAULT.with(preset).view();
            assertEquals(0, view.rise(view.distance()));
            assertEquals(0, view.rise(2.2), 1e-9);
            assertTrue(view.rise(0.2) >= 0);
            // Never by a jump.
            for (double room = 0; room < view.distance(); room += 0.05) {
                assertEquals(view.rise(room), view.rise(room + 0.05), 0.1);
            }
        }
        CameraView low = CameraSettings.DEFAULT.with(Preset.SHOULDER).view();
        assertEquals(1.4, low.pivot() + low.rise(0), 1e-9);
        // On its way out of the eyes there is no wall.
        assertEquals(0, new CameraView(1, 0.3, 0.2).rise(1));
    }

    @Test
    void theHighestPointIsAsHighAsAsked() {
        for (double distance = 2; distance <= 10; distance++) {
            for (double height = 0; height <= 3; height += 0.5) {
                var view = new CameraView(distance, height, 0);
                assertEquals(height, view.pivot() + distance * Math.sin(Math.toRadians(view.tilt(0))), 1e-9);
                assertTrue(view.pivot() >= 0 && view.pivot() <= height, "turns around a point above the hunter: " + view.pivot());
                for (double pitch = -90; pitch <= 90; pitch += 10) {
                    assertTrue(pitch + view.tilt(pitch) <= 90 + 1e-9, "never past the feet");
                }
            }
        }
        assertEquals(0, CameraView.GAME.tilt(0));
        assertEquals(0, CameraView.GAME.pivot());
    }

    @ParameterizedTest
    @EnumSource(Preset.class)
    void presetsAreWithinTheLimits(Preset preset) {
        var chosen = CameraSettings.DEFAULT.with(preset);
        assertTrue(chosen.is(preset));
        assertEquals(preset == Preset.WIDE, chosen.view().side() == 0);
        assertEquals(CameraSettings.DEFAULT, chosen.with(Preset.HUNT));
        for (Preset other : Preset.values()) assertEquals(other == preset, chosen.is(other));
    }

    @Test
    void thePresetsAsPromised() {
        assertEquals(new CameraView(3, 0.5, 1.1), CameraSettings.DEFAULT.with(Preset.SHOULDER).view());
        assertEquals(new CameraView(5, 1.4, 1.1), CameraSettings.DEFAULT.view());
        assertEquals(new CameraView(7.5, 3, 0), CameraSettings.DEFAULT.with(Preset.WIDE).view());
    }

    @Test
    void shoulders() {
        var left = CameraSettings.DEFAULT.otherShoulder();
        assertEquals(-1.1, left.side());
        assertEquals(-1.1, left.view().side());
        assertEquals(CameraSettings.DEFAULT, left.otherShoulder());
        assertEquals(-1.1, left.with(Preset.SHOULDER).side(), "a preset keeps the shoulder");
        assertTrue(left.is(Preset.HUNT));
        assertEquals(1.1, left.with(Preset.WIDE).otherShoulder().side(), "from the middle to the right");
    }

    @Test
    void theSideIsChosenFreely() {
        var far = CameraSettings.DEFAULT.withSide(23 * 0.1);
        assertEquals(2.3, far.side(), "steps of a slider are rounded");
        assertEquals(-2.3, far.otherShoulder().side());
        assertFalse(far.is(Preset.HUNT));
        assertTrue(CameraSettings.DEFAULT.withSide(11 * 0.1).withHeight(14 * 0.1).is(Preset.HUNT));
    }

    @Test
    void whatAFileSaysIsKeptWithinTheLimits() {
        var wild = new CameraSettings(99, -4, -8, 170, Active.ALWAYS, false, Follow.SOFT);
        assertEquals(CameraSettings.FARTHEST, wild.distance());
        assertEquals(0, wild.height());
        assertEquals(-CameraSettings.WIDEST_SIDE, wild.side());
        assertEquals(CameraSettings.WIDEST, wild.fieldOfView());
        assertEquals(CameraSettings.NARROWEST, wild.withFieldOfView(12).fieldOfView());
        assertEquals(CameraSettings.SAME_AS_GAME, wild.withFieldOfView(0).fieldOfView());
    }

    // Changes of view

    private enum View {
        FIRST, BACK, FRONT
    }

    @Test
    void drawingChangesTheViewAndSheathingGoesBack() {
        for (View own : View.values()) {
            var change = new ViewSwitch<>(View.BACK);
            assertEquals(own, change.tick(own, false, true));
            assertEquals(View.BACK, change.tick(own, true, true));
            for (int i = 0; i < 5; i++) assertEquals(View.BACK, change.tick(View.BACK, true, true));
            assertEquals(own, change.tick(View.BACK, false, true));
            assertEquals(own, change.tick(own, false, true));
        }
    }

    @Test
    void theOwnChoiceOfThePlayerWinsUntilTheNextDraw() {
        var change = new ViewSwitch<>(View.BACK);
        assertEquals(View.BACK, change.tick(View.FIRST, true, true));
        assertEquals(View.FRONT, change.tick(View.FRONT, true, true), "the key of the game");
        assertEquals(View.FIRST, change.tick(View.FIRST, true, true));
        assertEquals(View.FIRST, change.tick(View.FIRST, false, true), "sheathed");
        assertEquals(View.BACK, change.tick(View.FIRST, true, true), "drawn again");
        assertEquals(View.FRONT, change.tick(View.FRONT, true, true));
        assertEquals(View.BACK, change.tick(View.BACK, true, true), "all around with the key");
        assertEquals(View.BACK, change.tick(View.BACK, false, true), "chosen: stays");
    }

    @Test
    void neverByItself() {
        var change = new ViewSwitch<>(View.BACK);
        assertEquals(View.FIRST, change.tick(View.FIRST, true, false));
        assertEquals(View.FIRST, change.tick(View.FIRST, false, false));
        assertNull(change.leave());
        change.tick(View.FIRST, true, true);
        assertEquals(View.FIRST, change.leave(), "left in the middle of a fight");
    }

    // Following

    private static double[] after(Following following, Follow follow, double yaw, double pitch, double seconds) {
        double[] left = {yaw, pitch};
        for (int i = 0; i < seconds * 100; i++) {
            double[] turn = following.turn(follow, left[0], left[1], 0.01);
            left[0] -= turn[0];
            left[1] -= turn[1];
        }
        return left;
    }

    @Test
    void softWaitsForTheHandAndNeverHurries() {
        var following = new Following();
        following.touched();
        assertEquals(90, after(following, Follow.SOFT, 90, 0, 0.35)[0], 1e-9, "the mouse has just moved");
        double[] left = after(following, Follow.SOFT, 90, -10, 1);
        assertTrue(left[0] < 85 && left[0] > 30, "on its way: " + left[0]);
        assertTrue(Math.hypot(after(following, Follow.SOFT, left[0], left[1], 6)[0], 0) < 6, "close to the part");
        for (int i = 0; i < 200; i++) {
            following.touched();
            assertEquals(0, following.turn(Follow.SOFT, 40, 5, 0.01)[0], "never against the hand");
        }
    }

    @Test
    void lockedStaysOnThePartAndTheMouseOnlyShiftsIt() {
        var following = new Following();
        assertEquals(0, after(following, Follow.LOCKED, 60, 20, 1)[0], 0.5);
        following.shift(500, -500);
        assertEquals(-20, after(following, Follow.LOCKED, 0, 0, 0.35)[0], 2, "shifted by the mouse, not more");
        assertEquals(0, after(following, Follow.LOCKED, -20, 12, 5)[0], 0.5, "comes back");
        assertEquals(0, new Following().turn(Follow.NO, 90, 40, 1)[0]);
    }

    // Prey

    @Test
    void whatIsSeenFirstThenTheClosest() {
        var close = new Prey(1, 4, false, false);
        var seen = new Prey(2, 15, true, false);
        var seenFurther = new Prey(3, 20, true, false);
        assertEquals(seen, Prey.choose(List.of(close, seenFurther, seen)));
        assertEquals(close, Prey.choose(List.of(close)), "behind the hunter, but alone");
        assertNull(Prey.choose(List.of(new Prey(1, 24.1, true, false))));
        assertNull(Prey.choose(List.of()));
    }

    @Test
    void ratherTheSameOne() {
        var aimed = new Prey(1, 9, true, true);
        assertEquals(aimed, Prey.choose(List.of(new Prey(2, 5, true, false), aimed)));
        var against = new Prey(2, 1, true, false);
        assertEquals(against, Prey.choose(List.of(against, aimed)), "unless another one is much closer");
        assertEquals(against, Prey.choose(List.of(against, new Prey(1, 9, false, true))), "or it is out of sight");
        var far = new Prey(1, 30, true, true);
        assertEquals(far, Prey.choose(List.of(far)), "still aimed at");
        assertFalse(Prey.WITHIN > 30);
    }
}
