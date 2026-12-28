package dev.wyverncraft.client.beast;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.wyverncraft.beast.GreatBeast;
import dev.wyverncraft.beast.baton.BeastReport;
import dev.wyverncraft.beast.baton.BeastWatch;
import dev.wyverncraft.beast.baton.RayShown;
import dev.wyverncraft.beast.baton.SliceShown;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import java.util.List;

/**
 * For the operators who asked for it with the baton: the state of each beast above it, and the ground that its attacks have just covered, square by
 * square. The server sends both, see {@link BeastWatch}.
 */
public final class BeastOverlay {
    /** A report is shown until the next one, which may be a little late. */
    private static final int REPORT_TICKS = 4 * BeastWatch.REPORT_EVERY;
    private static final float LINE = 10, TEXT_SCALE = 0.025f, GROWS_FROM = 8;
    private static final int TEXT_BACK = 0x90000000;

    private static final int GROUND_TICKS = 40, NEW_TICKS = 3;
    private static final int NEW = 0xFFE060, COVERED = 0xE02818;
    /** Squares in one block. */
    private static final int FINE = 4;
    private static final double SQUARE = 1.0 / FINE, OVER_GROUND = 0.03, PLAYER = 1.8;

    private record Report(List<Component> lines, long at) {}

    /** A square of ground, at this height. */
    private record Square(double y, long at) {}

    /** What an attack covers over one place: the heights of the ground where somebody who stands there is hurt. */
    private interface Reach {
        /** Null when nobody is hurt there. */
        Span over(double x, double z);
    }

    private record Span(double low, double high) {}

    private static final Int2ObjectMap<Report> REPORTS = new Int2ObjectOpenHashMap<>();
    private static final Long2ObjectMap<Square> SQUARES = new Long2ObjectOpenHashMap<>();
    private static ClientLevel shownIn;

    private BeastOverlay() {}

    // What the server says, on the client thread

    public static void show(BeastReport message) {
        if (enter()) {
            REPORTS.put(message.beast(), new Report(message.lines(), shownIn.getGameTime()));
        }
    }

    public static void show(SliceShown slice) {
        Vec3 at = slice.at();
        var span = new Span(at.y - slice.below() - PLAYER, at.y + slice.above());
        cover(at, at, slice.reach(), (x, z) -> {
            double east = x - at.x, south = z - at.z;
            double away = Mth.wrapDegrees(Math.toDegrees(Math.atan2(-east, south)) - slice.yaw());
            return Math.hypot(east, south) <= slice.reach() && Math.abs(away) <= slice.half() ? span : null;
        });
    }

    public static void show(RayShown ray) {
        Vec3 from = ray.from(), way = ray.to().subtract(from);
        double flat = way.x * way.x + way.z * way.z, radius = ray.radius();
        cover(from, ray.to(), radius, (x, z) -> {
            double part = flat < 1e-6 ? 0 : Mth.clamp(((x - from.x) * way.x + (z - from.z) * way.z) / flat, 0, 1);
            Vec3 near = from.add(way.scale(part));
            return Math.hypot(x - near.x, z - near.z) <= radius ? new Span(near.y - radius - PLAYER, near.y + radius) : null;
        });
    }

    /** Whether there is a world to draw in. What was seen in another one is forgotten. */
    private static boolean enter() {
        ClientLevel level = Minecraft.getInstance().level;
        if (level != shownIn) {
            REPORTS.clear();
            SQUARES.clear();
            shownIn = level;
        }
        return level != null;
    }

    private static void cover(Vec3 one, Vec3 other, double wide, Reach reach) {
        if (!enter()) {
            return;
        }
        long now = shownIn.getGameTime();
        for (int i = Mth.floor((Math.min(one.x, other.x) - wide) * FINE); i <= (Math.max(one.x, other.x) + wide) * FINE; i++) {
            for (int j = Mth.floor((Math.min(one.z, other.z) - wide) * FINE); j <= (Math.max(one.z, other.z) + wide) * FINE; j++) {
                double x = (i + 0.5) * SQUARE, z = (j + 0.5) * SQUARE;
                Span span = reach.over(x, z);
                double ground = span == null ? Double.NaN : ground(x, z, span);
                if (!Double.isNaN(ground)) {
                    SQUARES.put((long) i << 32 | j & 0xFFFFFFFFL, new Square(ground, now));
                }
            }
        }
    }

    /** The highest ground there between these two heights with nothing on it, or not a number. */
    private static double ground(double x, double z, Span span) {
        var at = new BlockPos.MutableBlockPos(Mth.floor(x), 0, Mth.floor(z));
        boolean covered = true;
        for (int y = Mth.floor(span.high) + 1; y >= Mth.floor(span.low) - 1; y--) {
            at.setY(y);
            VoxelShape shape = shownIn.getBlockState(at).getCollisionShape(shownIn, at);
            if (!shape.isEmpty() && !covered) {
                double top = y + shape.max(Direction.Axis.Y);
                return top >= span.low && top <= span.high ? top : Double.NaN;
            }
            covered = !shape.isEmpty();
        }
        return Double.NaN;
    }

    // Drawing

    static void onTick(ClientTickEvent.Post event) {
        if (enter()) {
            long now = shownIn.getGameTime();
            REPORTS.values().removeIf(report -> now - report.at > REPORT_TICKS);
            SQUARES.values().removeIf(square -> now - square.at >= GROUND_TICKS);
        }
    }

    static void onRender(RenderLevelStageEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.level != shownIn || mc.options.hideGui) {
            return;
        }
        var pose = event.getPoseStack();
        var buffers = mc.renderBuffers().bufferSource();
        Vec3 eye = event.getCamera().getPosition();
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_TRIPWIRE_BLOCKS && !SQUARES.isEmpty()) {
            squares(pose.last(), buffers.getBuffer(RenderType.debugQuads()), eye, partialTick);
            buffers.endBatch(RenderType.debugQuads());
        } else if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_PARTICLES && !REPORTS.isEmpty()) {
            for (var report : REPORTS.int2ObjectEntrySet()) {
                if (mc.level.getEntity(report.getIntKey()) instanceof GreatBeast<?, ?> beast && beast.isAlive()) {
                    Vec3 at = beast.getPosition(partialTick).add(0, beast.getHeight() + 0.8, 0).subtract(eye);
                    pose.pushPose();
                    pose.translate(at.x, at.y, at.z);
                    pose.mulPose(event.getCamera().rotation());
                    // Further away it stays as easy to read.
                    float scale = TEXT_SCALE * Math.max(1, (float) at.length() / GROWS_FROM);
                    pose.scale(scale, -scale, scale);
                    // The back of a text is drawn over its letters, so they are written again on top of it.
                    write(report.getValue().lines, mc.font, pose, buffers, TEXT_BACK);
                    buffers.endBatch();
                    write(report.getValue().lines, mc.font, pose, buffers, 0);
                    buffers.endBatch();
                    pose.popPose();
                }
            }
        }
    }

    /** What is hurt now is bright, then it darkens and fades. */
    private static void squares(PoseStack.Pose pose, VertexConsumer buffer, Vec3 eye, float partialTick) {
        long now = shownIn.getGameTime();
        for (var entry : SQUARES.long2ObjectEntrySet()) {
            Square square = entry.getValue();
            float age = now - square.at + partialTick, left = Mth.clamp((GROUND_TICKS - age) / GROUND_TICKS, 0, 1);
            int color = age < NEW_TICKS ? 0xB0000000 | NEW : (int) (0xA0 * left) << 24 | COVERED;
            float x = (float) ((int) (entry.getLongKey() >> 32) * SQUARE - eye.x), z = (float) ((int) entry.getLongKey() * SQUARE - eye.z);
            float y = (float) (square.y + OVER_GROUND - eye.y), wide = (float) SQUARE;
            buffer.addVertex(pose, x, y, z).setColor(color);
            buffer.addVertex(pose, x, y, z + wide).setColor(color);
            buffer.addVertex(pose, x + wide, y, z + wide).setColor(color);
            buffer.addVertex(pose, x + wide, y, z).setColor(color);
        }
    }

    /** The last line is the lowest. It is seen through walls and through the beast. */
    private static void write(List<Component> lines, Font font, PoseStack pose, MultiBufferSource buffers, int back) {
        for (int i = 0; i < lines.size(); i++) {
            font.drawInBatch(lines.get(i), -font.width(lines.get(i)) / 2f, (i - lines.size()) * LINE, 0xFFFFFFFF, false, pose.last().pose(), buffers,
                    Font.DisplayMode.SEE_THROUGH, back, LightTexture.FULL_BRIGHT);
        }
    }
}
