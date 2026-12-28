package dev.wyverncraft.beast;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Blue glass that the lightning of a {@link Galevolt} leaves on the sand. It stores its charge: the hunter who shatters it, by hand or by running through it,
 * takes some away. It crumbles by itself after a minute.
 */
public final class Fulgurite extends Block {
    /** How tall the shards are. Only a look. */
    public static final IntegerProperty SIZE = IntegerProperty.create("size", 1, 3);
    public static final int LASTS = 60 * 20;
    /** What a Galevolt loses for each one, and how near it must be, in blocks. */
    public static final int CHARGE = 8;
    public static final double REACH = 32;
    private static final VoxelShape SHAPE = box(3, 0, 3, 13, 9, 13);

    public Fulgurite(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(SIZE, 2));
    }

    static BlockBehaviour.Properties glass() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_BLUE).noCollission().noOcclusion().instabreak().sound(SoundType.GLASS)
                .lightLevel(state -> 5).pushReaction(PushReaction.DESTROY);
    }

    /** Leaves one on this block, if it is sand with nothing on it and the beasts may change the world. */
    public static void leave(ServerLevel level, BlockPos ground, RandomSource random) {
        var above = ground.above();
        if (level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING) && level.getBlockState(ground).is(BlockTags.SAND) && level.isEmptyBlock(above)) {
            level.setBlockAndUpdate(above, Beasts.FULGURITE.get().defaultBlockState().setValue(SIZE, 1 + random.nextInt(3)));
        }
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(SIZE);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction from, BlockState neighbour, LevelAccessor level, BlockPos pos, BlockPos neighbourPos) {
        return canSurvive(state, level, pos) ? state : Blocks.AIR.defaultBlockState();
    }

    /** The chunk saves this date, so it does not stay for ever after a restart. */
    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState before, boolean moved) {
        level.scheduleTick(pos, this, LASTS + level.random.nextInt(LASTS / 6));
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        level.destroyBlock(pos, false);
    }

    /** Nobody can mine with a drawn weapon, so running through it is enough. */
    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (entity instanceof Player && !entity.isSpectator() && level instanceof ServerLevel server && server.destroyBlock(pos, true, entity)) {
            weaken(server, pos);
        }
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (level instanceof ServerLevel server) {
            weaken(server, pos);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    private static void weaken(ServerLevel level, BlockPos pos) {
        var centre = pos.getCenter();
        for (var galevolt : level.getEntitiesOfClass(Galevolt.class, new AABB(pos).inflate(REACH), beast -> beast.isAlive() && beast.position().closerThan(centre, REACH))) {
            galevolt.loseCharge(CHARGE);
        }
    }
}
