package dev.wyverncraft.probe;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import dev.wyverncraft.Wyverncraft;
import net.minecraft.client.KeyMapping;
import dev.wyverncraft.hub.Hub;
import dev.wyverncraft.hub.rules.Grounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Queue;

/**
 * Takes pictures of what is built, without anybody at the keyboard: {@code tools/hub/photos.sh plan.json}, which says what the plan holds.
 * Makes a new world, puts the structures in it, runs the commands, goes from place to place, then closes the game.
 */
@EventBusSubscriber(modid = Wyverncraft.ID, value = Dist.CLIENT)
final class Photos {
    private static final String PLAN = System.getProperty("wyverncraft.photos", "");
    private static JsonObject plan;
    private static final int STEP = 20;
    /** What the player still does before the picture, one thing every {@link #STEP} ticks. */
    private static final Queue<Runnable> STEPS = new ArrayDeque<>();
    private static int wait = 40, shot = -1;
    private static boolean made, ready;

    private Photos() {}

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) throws IOException {
        var game = Minecraft.getInstance();
        if (PLAN.isEmpty() || plan != null && shot == plan.getAsJsonArray("shots").size() || game.getOverlay() != null || --wait > 0) {
            return;
        }
        if (!made) {
            if (game.screen instanceof TitleScreen || game.screen != null && game.level == null) {
                plan = JsonParser.parseString(Files.readString(Path.of(PLAN))).getAsJsonObject();
                made = true;
                makeWorld(game);
            }
            return;
        }
        if (game.level == null || game.player == null || game.getSingleplayerServer() == null) {
            return;
        }
        if (!ready) {
            ready = true;
            game.options.hideGui = !plan.has("gui") || !plan.get("gui").getAsBoolean();
            game.options.pauseOnLostFocus = false;
            game.options.bobView().set(false);
            var server = game.getSingleplayerServer();
            server.executeBlocking(() -> build(server.overworld(), server.getPlayerList().getPlayers().getFirst()));
            wait = plan.has("wait") ? plan.get("wait").getAsInt() : 60;
            return;
        }
        if (!STEPS.isEmpty()) {
            STEPS.remove().run();
            wait = STEPS.isEmpty() ? waitOf(plan.getAsJsonArray("shots").get(shot).getAsJsonObject()) : STEP;
            return;
        }
        JsonArray shots = plan.getAsJsonArray("shots");
        if (shot >= 0) {
            save(game, shots.get(shot).getAsJsonObject().get("name").getAsString());
        }
        if (++shot == shots.size()) {
            Wyverncraft.LOGGER.info("PHOTOS done");
            game.stop();
            return;
        }
        JsonObject next = shots.get(shot).getAsJsonObject();
        if (game.screen != null) {
            game.screen.onClose();
        }
        game.options.fov().set(next.has("fov") ? next.get("fov").getAsInt() : 70);
        var server = game.getSingleplayerServer();
        server.executeBlocking(() -> {
            if (next.has("commands")) {
                next.getAsJsonArray("commands").forEach(command -> run(server.overworld(), command.getAsString()));
            }
            if (!next.has("x")) {
                return;
            }
            BlockPos hub = next.has("hub") && next.get("hub").getAsBoolean() ? Hub.middle(server.overworld()) : null;
            BlockPos from = hub == null ? BlockPos.ZERO : hub.offset(-Grounds.SIZE / 2, -Grounds.GROUND, -Grounds.SIZE / 2);
            server.getPlayerList().getPlayers().getFirst().teleportTo(server.overworld(), from.getX() + next.get("x").getAsDouble(),
                    from.getY() + next.get("y").getAsDouble() - 1.62, from.getZ() + next.get("z").getAsDouble(), next.get("yaw").getAsFloat(), next.get("pitch").getAsFloat());
        });
        if (next.has("use") && next.get("use").getAsBoolean()) {
            STEPS.add(() -> KeyMapping.click(game.options.keyUse.getKey()));
        }
        game.options.keyUse.setDown(false);
        if (next.has("hold") && next.get("hold").getAsBoolean()) {
            STEPS.add(() -> game.options.keyUse.setDown(true));
        }
        if (next.has("click")) {
            JsonArray at = next.getAsJsonArray("click");
            STEPS.add(() -> {
                if (game.screen != null) {
                    game.screen.mouseClicked(game.screen.width / 2.0 + at.get(0).getAsInt(), game.screen.height / 2.0 + at.get(1).getAsInt(), 0);
                }
            });
        }
        if (next.has("hover")) {
            JsonArray at = next.getAsJsonArray("hover");
            var window = game.getWindow();
            STEPS.add(() -> ProbeClient.call(MouseHandler.class, game.mouseHandler, "onMove", new Class<?>[] {long.class, double.class, double.class}, window.getWindow(),
                    window.getScreenWidth() / 2.0 + at.get(0).getAsInt() * window.getGuiScale(), window.getScreenHeight() / 2.0 + at.get(1).getAsInt() * window.getGuiScale()));
        }
        wait = STEPS.isEmpty() ? waitOf(next) : STEP;
    }

    private static int waitOf(JsonObject shot) {
        return shot.has("wait") ? shot.get("wait").getAsInt() : 60;
    }

    private static void makeWorld(Minecraft game) {
        boolean flat = !plan.has("seed");
        var rules = new GameRules();
        rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
        rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
        rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
        var settings = new LevelSettings("photos", GameType.CREATIVE, false, Difficulty.NORMAL, true, rules, WorldDataConfiguration.DEFAULT);
        game.createWorldOpenFlows().createFreshLevel("photos-" + System.currentTimeMillis(), settings,
                new WorldOptions(flat ? 0 : plan.get("seed").getAsLong(), !flat, false),
                access -> access.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(flat ? WorldPresets.FLAT : WorldPresets.NORMAL).value()
                        .createWorldDimensions(), game.screen);
    }

    private static void build(ServerLevel level, ServerPlayer player) {
        if (!plan.has("spectator") || plan.get("spectator").getAsBoolean()) {
            player.setGameMode(GameType.SPECTATOR);
        }
        level.setDayTime(6000);
        if (plan.has("structures")) {
            plan.getAsJsonArray("structures").forEach(one -> {
                JsonObject structure = one.getAsJsonObject();
                JsonArray at = structure.getAsJsonArray("at");
                BlockPos corner = new BlockPos(at.get(0).getAsInt(), at.get(1).getAsInt(), at.get(2).getAsInt());
                try {
                    var template = new StructureTemplate();
                    template.load(level.registryAccess().lookupOrThrow(Registries.BLOCK),
                            NbtIo.readCompressed(Path.of(structure.get("file").getAsString()), NbtAccounter.unlimitedHeap()));
                    // Known shape: what was written is what gets placed, fences and stairs included.
                    template.placeInWorld(level, corner, corner, new StructurePlaceSettings().setKnownShape(true), level.random, Block.UPDATE_CLIENTS);
                } catch (IOException e) {
                    throw new IllegalStateException(e);
                }
            });
        }
        if (plan.has("commands")) {
            plan.getAsJsonArray("commands").forEach(command -> run(level, command.getAsString()));
        }
    }

    private static void run(ServerLevel level, String command) {
        var server = level.getServer();
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withEntity(server.getPlayerList().getPlayers().getFirst()), command);
    }

    private static void save(Minecraft game, String name) throws IOException {
        Path folder = Path.of(plan.get("out").getAsString());
        Files.createDirectories(folder);
        try (NativeImage image = Screenshot.takeScreenshot(game.getMainRenderTarget())) {
            image.writeToFile(folder.resolve(name + ".png"));
        }
        Wyverncraft.LOGGER.info("PHOTOS {}", name);
    }
}
