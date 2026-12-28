package dev.wyverncraft.probe;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.forge.Forge;
import dev.wyverncraft.hub.VillageGuild;
import dev.wyverncraft.hub.folk.Roles;
import dev.wyverncraft.hub.folk.Townsfolk;
import dev.wyverncraft.hub.rules.GuildOdds;
import dev.wyverncraft.hunt.Board;
import com.mojang.math.OctahedralGroup;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.levelgen.structure.BuiltinStructureSets;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Locale;
import java.util.stream.IntStream;

/** The guild among the houses of a village. */
@GameTestHolder(Wyverncraft.ID)
@PrefixGameTestTemplate(false)
public final class VillageGuildGameTests {
    /** Villages of each kind. More of them give a better count: {@code -Dwyverncraft.villages=100}, and the log also says where they are. */
    private static final int VILLAGES = Integer.getInteger("wyverncraft.villages", 14);
    private static final int CELLS = VILLAGES * 60, ROW = 90, ABOVE = 60;
    private static final long SEED = 42;

    /** Only what the villages would be made of: nothing is built. */
    @GameTest(template = "room", timeoutTicks = 200)
    public static void villagesHaveAtMostOneGuild(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var registries = level.registryAccess();
        // The world of the tests is flat.
        var generator = (NoiseBasedChunkGenerator) registries.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.NORMAL)
                .createWorldDimensions().overworld();
        var random = RandomState.create(generator.generatorSettings().value(), registries.lookupOrThrow(Registries.NOISE), SEED);
        var placement = (RandomSpreadStructurePlacement) registries.registryOrThrow(Registries.STRUCTURE_SET).getOrThrow(BuiltinStructureSets.VILLAGES).placement();
        // The game fills these tables at their first use, which several threads must not do together.
        for (var turn : OctahedralGroup.values()) {
            turn.rotate(Direction.NORTH);
        }
        for (GuildOdds kind : GuildOdds.values()) {
            String name = "village_" + kind.name().toLowerCase(Locale.ROOT);
            Structure village = registries.registryOrThrow(Registries.STRUCTURE).get(ResourceLocation.withDefaultNamespace(name));
            // For each village, its guilds.
            List<List<StructurePiece>> found = IntStream.range(0, CELLS)
                    .mapToObj(cell -> placement.getPotentialStructureChunk(SEED, cell % ROW * placement.spacing(), cell / ROW * placement.spacing()))
                    .filter(chunk -> village.biomes().contains(generator.getBiomeSource().getNoiseBiome(QuartPos.fromBlock(chunk.getMiddleBlockX()),
                            QuartPos.fromBlock(generator.getSeaLevel() + 8), QuartPos.fromBlock(chunk.getMiddleBlockZ()), random.sampler())))
                    .limit(VILLAGES).toList().parallelStream()
                    .map(chunk -> village.generate(registries, generator, generator.getBiomeSource(), random, level.getStructureManager(), SEED, chunk, 0, level,
                            village.biomes()::contains))
                    // An abandoned one has other houses.
                    .filter(start -> start.isValid() && start.getPieces().stream().noneMatch(piece -> element(piece).toString().contains("zombie")))
                    .map(start -> start.getPieces().stream().filter(piece -> VillageGuild.isGuild(element(piece))).toList()).toList();
            long with = found.stream().filter(guilds -> !guilds.isEmpty()).count();
            Wyverncraft.LOGGER.info("GUILDS {}: {} of {}, {}", name, with, found.size(), VILLAGES < 20 ? "" : found.stream().flatMap(List::stream)
                    .map(guild -> guild.getBoundingBox().getCenter().toShortString() + " " + guild.getRotation()).toList());
            helper.assertTrue(found.stream().allMatch(guilds -> guilds.size() <= 1), name + ": a village has several guilds");
            helper.assertTrue(with > 0 && with < found.size(), name + ": " + with + " guilds in " + found.size() + " villages");
        }
        helper.succeed();
    }

    private static StructurePoolElement element(StructurePiece piece) {
        return ((PoolElementStructurePiece) piece).getElement();
    }

    /** Like in a village, whose streets go every way. */
    @GameTest(template = "room", timeoutTicks = 200)
    public static void theGuildWorksWhateverItsDirection(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var pools = level.registryAccess().registryOrThrow(Registries.TEMPLATE_POOL);
        BlockPos at = helper.absolutePos(BlockPos.ZERO).above(ABOVE);
        for (GuildOdds kind : GuildOdds.values()) {
            StructurePoolElement guild = pools.get(VillageGuild.houses(kind)).getShuffledTemplates(level.random).stream().filter(VillageGuild::isGuild).findFirst().orElseThrow();
            for (Rotation rotation : Rotation.values()) {
                String which = kind + " " + rotation + ": ";
                var box = guild.getBoundingBox(level.getStructureManager(), at, rotation);
                guild.place(level.getStructureManager(), level, level.structureManager(), level.getChunkSource().getGenerator(), at, at, rotation, box, level.random,
                        LiquidSettings.IGNORE_WATERLOGGING, false);
                var folk = level.getEntitiesOfClass(Townsfolk.class, AABB.of(box));
                try {
                    helper.assertValueEqual(folk.size(), 2, which + "townsfolk");
                    for (Townsfolk one : folk) {
                        boolean smith = one.role().equals(Roles.SMITH.getId());
                        helper.assertTrue(smith || one.role().equals(Roles.MERCHANT.getId()), which + one.role());
                        // They look at the room: where the hunter stands, past the counter for the merchant.
                        Vec3 way = Vec3.directionFromRotation(0, one.getYRot());
                        BlockPos hunter = BlockPos.containing(one.position().add(way.scale(smith ? 1 : 2)));
                        helper.assertTrue(level.isEmptyBlock(hunter) && level.isEmptyBlock(hunter.above()) && !level.isEmptyBlock(hunter.below()), which + "nobody can face " + one.role());
                        helper.assertTrue(!smith || BlockPos.betweenClosedStream(one.getBoundingBox().inflate(1)).anyMatch(pos -> level.getBlockState(pos).is(Forge.BLOCK.get())),
                                which + "the smith has no Forge");
                    }
                    helper.assertTrue(level.getBlockStates(AABB.of(box)).anyMatch(state -> state.is(Board.BLOCK.get())), which + "no board");
                    helper.assertFalse(level.getBlockStates(AABB.of(box)).anyMatch(state -> state.is(Blocks.JIGSAW)), which + "a jigsaw is left");
                } finally {
                    folk.forEach(Townsfolk::discard);
                    BlockPos.betweenClosedStream(box).forEach(pos -> level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2 | 16 | 32));
                }
            }
        }
        helper.succeed();
    }
}
