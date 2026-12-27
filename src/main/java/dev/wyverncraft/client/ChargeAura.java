package dev.wyverncraft.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.combat.Combat;
import dev.wyverncraft.combat.rules.Attacks;
import dev.wyverncraft.combat.rules.CombatState;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterRenderBuffersEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.joml.Vector3f;

import java.util.Map;
import java.util.WeakHashMap;

/** A soft glow around a player who charges an attack: white, yellow, then red. Soft round sprites follow the limbs. */
@EventBusSubscriber(modid = Wyverncraft.ID, value = Dist.CLIENT)
public final class ChargeAura extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    /** Colour, then opacity of one sprite, for each charge level. */
    private static final float[][] LEVELS = {{1, 1, 1, 0}, {0.92f, 0.97f, 1, 0.45f}, {1, 0.8f, 0.1f, 0.42f}, {1, 0.12f, 0.06f, 0.5f}};
    private static final float CHANGE_PER_TICK = 0.35f;
    /** The sprites stand behind the limbs, so that the glow surrounds the body instead of covering it. */
    private static final float BEHIND = 0.3f;
    private static final double MAX_DISTANCE = 48;

    /** Only the players who glow. */
    private static final Map<AbstractClientPlayer, Glow> GLOWS = new WeakHashMap<>();

    private final Vector3f centre = new Vector3f();

    private ChargeAura(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    /** Call once from the client mod constructor. */
    public static void install(IEventBus modBus) {
        modBus.addListener((EntityRenderersEvent.AddLayers event) -> {
            for (var skin : event.getSkins()) {
                if (event.getSkin(skin) instanceof PlayerRenderer renderer) {
                    renderer.addLayer(new ChargeAura(renderer));
                }
            }
        });
        // Its own buffer is drawn after every entity, in one go.
        modBus.addListener((RegisterRenderBuffersEvent event) -> event.registerRenderBuffer(Look.TYPE));
    }

    private static final class Glow {
        private final float[] now = new float[4], before = new float[4];

        private Glow(int level) {
            System.arraycopy(LEVELS[level], 0, now, 0, 3);
        }

        private void tick(int level) {
            System.arraycopy(now, 0, before, 0, 4);
            // The colour stays while the glow fades out.
            for (int i = level == 0 ? 3 : 0; i < 4; i++) {
                now[i] += (LEVELS[level][i] - now[i]) * CHANGE_PER_TICK;
            }
        }

        private boolean isGone() {
            return now[3] < 0.01f && before[3] >= now[3];
        }

        private int colour(float partialTick, float opacity) {
            return FastColor.ARGB32.colorFromFloat(opacity * Mth.lerp(partialTick, before[3], now[3]),
                    Mth.lerp(partialTick, before[0], now[0]), Mth.lerp(partialTick, before[1], now[1]),
                    Mth.lerp(partialTick, before[2], now[2]));
        }
    }

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof AbstractClientPlayer player)) {
            return;
        }
        CombatState state = Combat.get(player);
        int level = Attacks.isCharging(state) ? Attacks.chargeLevel(state.ticks()) : 0;
        if (level == 0 && GLOWS.isEmpty()) {
            return;
        }
        Glow glow = GLOWS.get(player);
        if (glow == null) {
            if (level == 0) {
                return;
            }
            glow = new Glow(level);
            GLOWS.put(player, glow);
        }
        glow.tick(level);
        if (level == 0 && glow.isGone()) {
            GLOWS.remove(player);
        } else if (level > 0 && player.tickCount % 3 == 0 && player instanceof LocalPlayer
                && Minecraft.getInstance().options.getCameraType().isFirstPerson()) {
            mote(player, LEVELS[level]);
        }
    }

    /** A spark that rises at the edge of the first person view. */
    private static void mote(AbstractClientPlayer player, float[] colour) {
        RandomSource random = player.getRandom();
        double side = (random.nextBoolean() ? 1 : -1) * (0.45 + 0.35 * random.nextDouble());
        Vec3 at = new Vec3(side, -0.45 + 0.35 * random.nextDouble(), 1)
                .xRot(-player.getXRot() * Mth.DEG_TO_RAD).yRot(-player.getYRot() * Mth.DEG_TO_RAD).add(player.getEyePosition());
        var particle = Minecraft.getInstance().particleEngine.createParticle(ParticleTypes.END_ROD, at.x, at.y, at.z, 0, 0.02, 0);
        if (particle != null) {
            particle.setColor(colour[0], colour[1], colour[2]);
            particle.scale(0.16f);
            particle.setLifetime(10 + random.nextInt(6));
        }
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float limbSwing,
                       float limbSwingAmount, float partialTick, float age, float headYaw, float headPitch) {
        if (GLOWS.isEmpty()) {
            return;
        }
        Glow glow = GLOWS.get(player);
        Camera camera = Minecraft.getInstance().gameRenderer.getMainCamera();
        if (glow == null || player.isInvisible() || camera.getPosition().distanceToSqr(player.position()) > MAX_DISTANCE * MAX_DISTANCE) {
            return;
        }
        float pulse = Mth.sin(age * 0.3f);
        int colour = glow.colour(partialTick, 0.9f + 0.1f * pulse);
        VertexConsumer buffer = buffers.getBuffer(Look.TYPE);
        PlayerModel<AbstractClientPlayer> model = getParentModel();
        float size = 1 + 0.04f * pulse;
        limb(pose, buffer, camera, model.head, 0, -4, -4, 9.5f * size, colour, age);
        limb(pose, buffer, camera, model.body, 0, 2.5f, 9.5f, 9 * size, colour, age + 2);
        limb(pose, buffer, camera, model.rightArm, -1, 1, 8.5f, 6.5f * size, colour, age + 4);
        limb(pose, buffer, camera, model.leftArm, 1, 1, 8.5f, 6.5f * size, colour, age + 7);
        limb(pose, buffer, camera, model.rightLeg, 0, 3, 9.5f, 6.5f * size, colour, age + 11);
        limb(pose, buffer, camera, model.leftLeg, 0, 3, 9.5f, 6.5f * size, colour, age + 16);
    }

    /** One sprite at each end of a limb, or a single one when both ends are the same. Sizes are in model pixels. */
    private void limb(PoseStack pose, VertexConsumer buffer, Camera camera, ModelPart part, float x, float top, float bottom,
                      float radius, int colour, float age) {
        pose.pushPose();
        part.translateAndRotate(pose);
        sprite(pose, buffer, camera, x, top, radius * (1 + 0.06f * Mth.sin(age * 0.23f)), colour);
        if (bottom != top) {
            sprite(pose, buffer, camera, x, bottom, radius * (1 + 0.06f * Mth.cos(age * 0.19f)), colour);
        }
        pose.popPose();
    }

    private void sprite(PoseStack pose, VertexConsumer buffer, Camera camera, float x, float y, float radius, int colour) {
        // Positions are relative to the camera, along the axes of the world.
        pose.last().pose().transformPosition(x / 16, y / 16, 0, centre);
        centre.mul(1 + BEHIND / centre.length());
        corner(buffer, camera, -radius / 16, -radius / 16, 0, 1, colour);
        corner(buffer, camera, radius / 16, -radius / 16, 1, 1, colour);
        corner(buffer, camera, radius / 16, radius / 16, 1, 0, colour);
        corner(buffer, camera, -radius / 16, radius / 16, 0, 0, colour);
    }

    private void corner(VertexConsumer buffer, Camera camera, float left, float up, float u, float v, int colour) {
        Vector3f sideways = camera.getLeftVector(), upwards = camera.getUpVector();
        buffer.addVertex(centre.x + sideways.x * left + upwards.x * up, centre.y + sideways.y * left + upwards.y * up,
                        centre.z + sideways.z * left + upwards.z * up)
                .setColor(colour).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT)
                .setNormal(0, 1, 0);
    }

    /** Lit by itself, translucent, hidden by what stands in front, and hiding nothing. */
    private static final class Look extends RenderStateShard {
        private static final RenderType TYPE = RenderType.create("wyverncraft_charge_aura", DefaultVertexFormat.NEW_ENTITY,
                VertexFormat.Mode.QUADS, 1536, false, false, RenderType.CompositeState.builder()
                        .setShaderState(RENDERTYPE_EYES_SHADER)
                        .setTextureState(new TextureStateShard(Wyverncraft.id("textures/entity/charge_aura.png"), true, false))
                        .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                        .setCullState(NO_CULL)
                        .setWriteMaskState(COLOR_WRITE)
                        .createCompositeState(false));

        private Look() {
            super("wyverncraft_charge_aura", () -> {}, () -> {});
        }
    }
}
