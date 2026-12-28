package dev.wyverncraft.client.hub.social;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.hub.rules.Bout;
import dev.wyverncraft.hub.social.ArmWrestling;
import dev.wyverncraft.hub.social.BoutShown;
import dev.wyverncraft.hub.social.PullRequest;
import dev.wyverncraft.hub.social.Social;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The matches around: what the two hunters look like, and the keys of our own one. */
@EventBusSubscriber(modid = Wyverncraft.ID, value = Dist.CLIENT)
public final class ClientWrestling {
    /** Without news for this long, the match is out of sight or over. */
    private static final int FORGOTTEN_TICKS = 20;
    /** How far the head may turn from the opponent, in degrees. */
    private static final float LOOKS_ASIDE = 60;

    private static final Map<BlockPos, BoutShown> BOUTS = new HashMap<>();
    private static final Map<BlockPos, Integer> AGES = new HashMap<>();

    private ClientWrestling() {}

    @SubscribeEvent
    static void onSetup(FMLClientSetupEvent event) {
        event.enqueueWork(WrestlingPoses::registerLayer);
    }

    @SubscribeEvent
    static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(Social.SEAT.get(), NoopRenderer::new);
    }

    @SubscribeEvent
    static void onRegisterLayers(RegisterGuiLayersEvent event) {
        event.registerAboveAll(Wyverncraft.id("arm_wrestling"), BalanceBar::render);
    }

    // What the server tells

    public static void onShown(BoutShown message) {
        BOUTS.put(message.barrel(), message);
        AGES.put(message.barrel(), 0);
        if (message.held()) {
            hold(message, message.firstId(), message.facing(), 1);
            hold(message, message.secondId(), message.facing().getOpposite(), -1);
        } else {
            forget(message.barrel());
        }
    }

    private static void hold(BoutShown bout, int id, Direction facing, int side) {
        if (Minecraft.getInstance().level.getEntity(id) instanceof AbstractClientPlayer player) {
            Social.hold(player, new Social.Held(bout.barrel(), facing));
            WrestlingPoses.show(player, (float) side * bout.balance() / Bout.FULL_TILT);
        }
    }

    private static void forget(BlockPos barrel) {
        BoutShown bout = BOUTS.remove(barrel);
        AGES.remove(barrel);
        var level = Minecraft.getInstance().level;
        for (int id : new int[] {bout.firstId(), bout.secondId()}) {
            if (level != null && level.getEntity(id) instanceof AbstractClientPlayer player) {
                Social.hold(player, null);
                WrestlingPoses.stop(player);
            }
        }
    }

    @Nullable
    static BoutShown boutOf(LivingEntity body) {
        for (BoutShown bout : BOUTS.values()) {
            if (bout.firstId() == body.getId() || bout.secondId() == body.getId()) {
                return bout;
            }
        }
        return null;
    }

    /** From -1, this hand is pinned, to 1. */
    static float lead(BoutShown bout, LivingEntity body) {
        return (float) (bout.firstId() == body.getId() ? bout.balance() : -bout.balance()) / Bout.FULL_TILT;
    }

    /**
     * For an opponent who is not a player, at the end of the {@code setupAnim} of its model: puts the right arm over the barrel, as the players
     * do. Changes nothing outside a match.
     */
    public static void pose(LivingEntity body, HumanoidModel<?> model) {
        BoutShown bout = boutOf(body);
        if (bout == null) {
            return;
        }
        float lead = lead(bout, body);
        // From the shoulder to the fist, in the pixels of the model: x to the left, y down, z behind.
        float x = 5 + 6 * lead, y = -1 + 3 * lead * lead, z = -12;
        model.rightArm.z -= 3;
        model.rightArm.xRot = -(float) Math.acos(y / Mth.sqrt(x * x + y * y + z * z));
        model.rightArm.yRot = (float) Math.atan2(-x, -z);
        model.rightArm.zRot = 0;
    }

    // Our own hunter

    private static boolean isHeld(@Nullable LocalPlayer player) {
        return player != null && ArmWrestling.isHeld(player);
    }

    /** Not from the state of the key, which misses short presses, nor from its clicks, which a held key repeats. */
    private static void pressed(boolean matches, int action) {
        var mc = Minecraft.getInstance();
        if (matches && action == GLFW.GLFW_PRESS && mc.screen == null && isHeld(mc.player)) {
            BoutShown bout = boutOf(mc.player);
            if (bout != null && bout.phase() == Bout.Phase.PULLING) {
                PacketDistributor.sendToServer(new PullRequest());
            }
        }
    }

    private static List<KeyMapping> keys() {
        var options = Minecraft.getInstance().options;
        return List.of(options.keyAttack, options.keyJump);
    }

    @SubscribeEvent
    static void onKey(InputEvent.Key event) {
        pressed(keys().stream().anyMatch(key -> key.matches(event.getKey(), event.getScanCode())), event.getAction());
    }

    @SubscribeEvent
    static void onButton(InputEvent.MouseButton.Pre event) {
        pressed(keys().stream().anyMatch(key -> key.matchesMouse(event.getButton())), event.getAction());
    }

    /** Before the weapon and the game read the same keys. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void onBeforeTick(ClientTickEvent.Pre event) {
        var mc = Minecraft.getInstance();
        if (!isHeld(mc.player)) {
            return;
        }
        for (var key : List.of(mc.options.keyAttack, mc.options.keyUse, mc.options.keyJump, mc.options.keyDrop, mc.options.keySwapOffhand)) {
            while (key.consumeClick()) {}
        }
        if (mc.gameMode.isDestroying()) {
            mc.gameMode.stopDestroyBlock();
        }
    }

    /** The game goes on hitting with a button that stays down. */
    @SubscribeEvent
    static void onClick(InputEvent.InteractionKeyMappingTriggered event) {
        if (isHeld(Minecraft.getInstance().player)) {
            event.setCanceled(true);
            event.setSwingHand(false);
        }
    }

    /** Sneaking stays: it is how one gives up. */
    @SubscribeEvent
    static void onMovementInput(MovementInputUpdateEvent event) {
        if (ArmWrestling.isHeld(event.getEntity())) {
            var input = event.getInput();
            input.leftImpulse = 0;
            input.forwardImpulse = 0;
            input.jumping = false;
        }
    }

    /** Nobody can push a hunter away from the barrel. */
    @SubscribeEvent
    static void onBeforePlayerTick(PlayerTickEvent.Pre event) {
        if (event.getEntity() instanceof LocalPlayer player && isHeld(player)) {
            player.setDeltaMovement(0, player.getDeltaMovement().y, 0);
        }
    }

    /** The body faces the opponent, only the head follows the look. */
    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof AbstractClientPlayer player && ArmWrestling.isHeld(player)) {
            float facing = Social.held(player).facing().toYRot();
            player.yBodyRot = facing;
            player.yBodyRotO = facing;
            if (player instanceof LocalPlayer) {
                float aside = Mth.wrapDegrees(player.getYRot() - facing);
                player.setYRot(player.getYRot() - aside + Mth.clamp(aside, -LOOKS_ASIDE, LOOKS_ASIDE));
            }
        }
    }

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        if (Minecraft.getInstance().isPaused()) {
            return;
        }
        AGES.replaceAll((barrel, age) -> age + 1);
        List.copyOf(AGES.keySet()).stream().filter(barrel -> AGES.get(barrel) > FORGOTTEN_TICKS).forEach(ClientWrestling::forget);
    }

    @SubscribeEvent
    static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        BOUTS.clear();
        AGES.clear();
    }
}
