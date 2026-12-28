package dev.wyverncraft.client.beast;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.beast.Galevolt;
import dev.wyverncraft.beast.GalevoltPoses;
import dev.wyverncraft.beast.rules.GalevoltMove;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Its skin, the light of its charge, the arcs that run over it and its beam. */
final class GalevoltRenderer extends BeastRenderer<Galevolt, GalevoltModel> {
    static final ResourceLocation SKIN = Wyverncraft.id("textures/entity/galevolt.png");
    private static final RenderType LIGHT = RenderType.eyes(Wyverncraft.id("textures/entity/galevolt_glow.png"));
    /** Of an ordinary one: the scale of each comes on top of it. */
    private static final float SHADOW = 3;

    GalevoltRenderer(EntityRendererProvider.Context context) {
        super(context, new GalevoltModel(context.bakeLayer(GalevoltModel.LAYER)), SKIN, SHADOW);
        addLayer(new Charge(this));
    }

    /** Its beam goes much further than its body. */
    @Override
    public boolean shouldRender(Galevolt beast, Frustum frustum, double x, double y, double z) {
        return beast.beamEnd() != null || super.shouldRender(beast, frustum, x, y, z);
    }

    @Override
    public void render(Galevolt beast, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        super.render(beast, yaw, partialTick, pose, buffers, light);
        Vec3 end = beast.beamEnd(), here = beast.getPosition(partialTick);
        float width = (beast.move() == GalevoltMove.ULTIMATE ? 2.4f : 1) * beast.getScale(), gathered = beast.gathers(partialTick);
        if (end == null && gathered > 0) {
            gathering(beast, beast.beamStart().subtract(here).toVector3f(), gathered, width, pose.last().pose(), buffers.getBuffer(RenderType.lightning()),
                    beast.tickCount + partialTick);
        }
        if (end != null) {
            beam(pose.last().pose(), buffers.getBuffer(RenderType.lightning()), beast.beamStart().subtract(here).toVector3f(), end.subtract(here).toVector3f(), width,
                    beast.tickCount + partialTick, beast.getId());
        }
    }

    /** A ball of light between its horns, and lightning that jumps to it from the ground around. Both grow until the beam leaves. */
    private static void gathering(Galevolt beast, Vector3f focus, float gathered, float width, Matrix4f at, VertexConsumer buffer, float age) {
        float half = 0.45f * width * gathered * (1 + 0.15f * Mth.sin(age * 2.3f));
        for (int i = 0; i < 3; i++) {
            float size = half * (1 - 0.3f * i);
            bar(at, buffer, new Vector3f(focus).sub(0, size, 0), new Vector3f(focus).add(0, size, 0), size, i == 0 ? 0x553C8CFF : i == 1 ? 0xAA78DCFF : 0xFFFFFFFF);
        }
        var random = RandomSource.create(beast.getId() * 31L + (int) (age / 2));
        for (int i = 0; i < 2 + gathered * 8; i++) {
            arc(at, buffer, random, focus, aside(random, 2.4f * width * gathered).add(focus), 4, 0.4f * width * gathered, 0.04f * width, 0xDDA0E6FF);
        }
        for (int i = random.nextInt(2); i < gathered * 5; i++) {
            float angle = random.nextFloat() * Mth.TWO_PI, far = (3 + 4 * random.nextFloat()) * beast.getScale();
            arc(at, buffer, random, new Vector3f(far * Mth.cos(angle), 0, far * Mth.sin(angle)), focus, 9, 0.5f, 0.045f * beast.getScale(), 0xCC8CDCFF);
        }
    }

    /** Four lights one in the other, and arcs that turn around them. */
    private static void beam(Matrix4f at, VertexConsumer buffer, Vector3f from, Vector3f to, float width, float age, int seed) {
        float beat = 1 + 0.12f * Mth.sin(age * 2.3f);
        bar(at, buffer, from, to, 0.75f * width * beat, 0x2A1450FF);
        bar(at, buffer, from, to, 0.48f * width * beat, 0x553C8CFF);
        bar(at, buffer, from, to, 0.28f * width, 0xAA78DCFF);
        bar(at, buffer, from, to, 0.13f * width, 0xFFFFFFFF);
        var random = RandomSource.create(seed * 31L + (int) (age / 2));
        int pieces = Mth.clamp((int) (from.distance(to) / (1.2f * width)), 3, 24);
        for (int i = 0; i < 4; i++) {
            arc(at, buffer, random, from, to, pieces, 1.1f * width, 0.05f * width, 0xCC8CDCFF);
        }
        // Where it leaves the horns and where it strikes.
        for (int i = 0; i < 7; i++) {
            arc(at, buffer, random, to, aside(random, 2.6f * width).add(to), 4, 0.5f * width, 0.05f * width, 0xDDA0E6FF);
            arc(at, buffer, random, from, aside(random, 1.1f * width).add(from), 3, 0.25f * width, 0.03f * width, 0xDDA0E6FF);
        }
    }

    private static Vector3f aside(RandomSource random, float far) {
        return new Vector3f((float) random.nextGaussian(), (float) random.nextGaussian(), (float) random.nextGaussian()).mul(far * 0.6f);
    }

    /** A jagged line whose ends stay in place. */
    private static void arc(Matrix4f at, VertexConsumer buffer, RandomSource random, Vector3f from, Vector3f to, int pieces, float wide, float thick, int color) {
        Vector3f last = from;
        for (int i = 1; i <= pieces; i++) {
            Vector3f next = new Vector3f(from).lerp(to, i / (float) pieces);
            if (i < pieces) {
                next.add(aside(random, wide * 0.8f));
            }
            bar(at, buffer, last, next, thick, color);
            last = next;
        }
    }

    /** A square bar between two places, seen from both sides. */
    private static void bar(Matrix4f at, VertexConsumer buffer, Vector3f from, Vector3f to, float half, int color) {
        Vector3f along = new Vector3f(to).sub(from);
        if (along.lengthSquared() < 1e-6f) {
            return;
        }
        Vector3f one = along.cross(Math.abs(along.y) > 0.9f * along.length() ? new Vector3f(1, 0, 0) : new Vector3f(0, 1, 0), new Vector3f()).normalize(half);
        Vector3f other = along.cross(one, new Vector3f()).normalize(half);
        for (int i = 0; i < 4; i++) {
            Vector3f a = corner(one, other, i), b = corner(one, other, i + 1);
            Vector3f[] face = {new Vector3f(from).add(a), new Vector3f(from).add(b), new Vector3f(to).add(b), new Vector3f(to).add(a)};
            for (int k = 0; k < 8; k++) {
                Vector3f point = face[k < 4 ? k : 7 - k];
                buffer.addVertex(at, point.x, point.y, point.z).setColor(color);
            }
        }
    }

    private static Vector3f corner(Vector3f one, Vector3f other, int index) {
        return new Vector3f(one).mul((index + 1) / 2 % 2 == 0 ? 1 : -1).add(new Vector3f(other).mul(index / 2 % 2 == 0 ? 1 : -1));
    }

    /** Its horns, the faults of its armour, its organs and its crystals light up, more and more, and arcs run over it. Nothing without a charge. */
    private static final class Charge extends RenderLayer<Galevolt, GalevoltModel> {
        /** Below the first one nothing shows. Arcs begin at the second. */
        private static final float SHOWS = 0.12f, ARCS = 0.3f;
        /** Real ticks that an arc stays. */
        private static final int LASTS = 3;
        private static final int BLUE = 0xCC64BEFF;

        Charge(RenderLayerParent<Galevolt, GalevoltModel> parent) {
            super(parent);
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, Galevolt beast, float limbSwing, float limbSwingAmount, float partialTick,
                           float age, float headYaw, float headPitch) {
            if (beast.isInvisible() || !beast.isAlive()) {
                return;
            }
            GalevoltModel model = getParentModel();
            float charge = beast.charge(partialTick), organs = model.shown(GalevoltPoses.ORGANS), horns = model.shown(GalevoltPoses.HORNS);
            // What it does shows as well: its organs never come out dark.
            float power = Math.max(Mth.clamp((charge - SHOWS) / (1 - SHOWS), 0, 1), Math.max(0.9f * organs, beast.gathers(partialTick)));
            if (power <= 0) {
                return;
            }
            float strength = Mth.clamp((0.25f + 0.75f * power) * (0.85f + 0.15f * Mth.sin(age * (0.15f + 0.45f * power))), 0, 1);
            model.renderToBuffer(pose, buffers.getBuffer(LIGHT), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                    FastColor.ARGB32.colorFromFloat(1, strength, strength, strength));
            if (power > ARCS) {
                arcs(model, pose.last().pose(), buffers.getBuffer(RenderType.lightning()), RandomSource.create(beast.getId() * 31L + (int) (age / LASTS)), power, horns);
            }
        }

        private static void arcs(GalevoltModel model, Matrix4f at, VertexConsumer buffer, RandomSource random, float power, float horns) {
            int count = random.nextInt(1 + (int) (power * 5));
            for (int i = 0; i < count; i++) {
                int side = random.nextBoolean() ? 1 : -1;
                String name = side > 0 ? "left" : "right";
                switch (random.nextInt(5)) {
                    case 0 -> run(model, at, buffer, random, name + "_wrist", side * 4, name + "_wrist", side * 40);
                    case 1 -> run(model, at, buffer, random, name + "_elbow", 0, name + "_wrist", side * 20);
                    case 2 -> run(model, at, buffer, random, "horn_" + name, 0, "horn_" + name, side * 28);
                    case 3 -> run(model, at, buffer, random, "tail_0", 0, "tail_3", 0);
                    default -> run(model, at, buffer, random, name + "_shoulder", side * 6, "neck_1", side * 5);
                }
            }
            if (horns > 0.7f) {
                // Between the horns, then in front of the muzzle.
                Vector3f focus = model.find("horn_focus", 0, 0, 0);
                for (int side = -1; side <= 1; side += 2) {
                    Vector3f horn = model.find(side > 0 ? "horn_left" : "horn_right", side * 18, 0, 0);
                    arc(at, buffer, random, horn, focus, 4, 0.12f, 0.018f, 0xEEA0E6FF);
                    arc(at, buffer, random, focus, aside(random, 0.5f).add(focus), 3, 0.1f, 0.015f, BLUE);
                }
                arc(at, buffer, random, model.find("horn_left", 24, 0, 0), model.find("horn_right", -24, 0, 0), 5, 0.15f, 0.018f, BLUE);
            }
        }

        /** Over the skin, from one bone to another. */
        private static void run(GalevoltModel model, Matrix4f at, VertexConsumer buffer, RandomSource random, String from, float x, String to, float end) {
            arc(at, buffer, random, model.find(from, x, -6, 0), model.find(to, end, -4, 0), 6, 0.22f, 0.018f, BLUE);
        }
    }
}
