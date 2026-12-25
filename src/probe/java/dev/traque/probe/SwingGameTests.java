package dev.traque.probe;

import dev.traque.Traque;
import dev.traque.combat.Swings;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Traque.ID)
@PrefixGameTestTemplate(false)
public final class SwingGameTests {
    @GameTest(template = "room")
    public static void aSwingMustEndBeforeTheNext(GameTestHelper helper) {
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        helper.assertTrue(Swings.tryStart(player), "the first swing must start");
        helper.assertFalse(Swings.tryStart(player), "a second swing must wait");
        helper.runAfterDelay(Swings.SWING_TICKS - 1, () ->
                helper.assertFalse(Swings.tryStart(player), "still one tick too early"));
        helper.runAfterDelay(Swings.SWING_TICKS, () -> {
            helper.assertTrue(Swings.tryStart(player), "the swing is over, the next one must start");
            helper.succeed();
        });
    }

    @GameTest(template = "room")
    public static void spectatorsCannotSwing(GameTestHelper helper) {
        helper.assertFalse(Swings.tryStart(helper.makeMockPlayer(GameType.SPECTATOR)), "spectators do not fight");
        helper.succeed();
    }
}
