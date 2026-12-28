package dev.wyverncraft.hub.social;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A stool as wide as its block, which goes on into the next bench of the same row. */
public final class BenchBlock extends StoolBlock {
    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;
    /** Whether a bench follows to the west or the north, and to the east or the south. There are no legs there. */
    public static final BooleanProperty JOINED_LOW = BooleanProperty.create("joined_low"), JOINED_HIGH = BooleanProperty.create("joined_high");
    private static final VoxelShape ALONG_X = box(0, 0, 3, 16, 10, 13), ALONG_Z = box(3, 0, 0, 13, 10, 16);

    public BenchBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(AXIS, Direction.Axis.X).setValue(JOINED_LOW, false).setValue(JOINED_HIGH, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AXIS, JOINED_LOW, JOINED_HIGH);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(AXIS) == Direction.Axis.X ? ALONG_X : ALONG_Z;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return joined(defaultBlockState().setValue(AXIS, context.getHorizontalDirection().getClockWise().getAxis()), context.getLevel(), context.getClickedPos());
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState neighbour, LevelAccessor level, BlockPos pos, BlockPos neighbourPos) {
        return joined(state, level, pos);
    }

    private static BlockState joined(BlockState state, LevelAccessor level, BlockPos pos) {
        Direction.Axis axis = state.getValue(AXIS);
        return state.setValue(JOINED_LOW, follows(level, pos.relative(axis, -1), axis)).setValue(JOINED_HIGH, follows(level, pos.relative(axis, 1), axis));
    }

    private static boolean follows(LevelAccessor level, BlockPos pos, Direction.Axis axis) {
        BlockState state = level.getBlockState(pos);
        return state.getBlock() instanceof BenchBlock && state.getValue(AXIS) == axis;
    }

    /** For the structures that are turned: a quarter turn may also swap the two ends. */
    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        Direction low = rotation.rotate(Direction.get(Direction.AxisDirection.NEGATIVE, state.getValue(AXIS)));
        boolean swapped = low.getAxisDirection() == Direction.AxisDirection.POSITIVE;
        return state.setValue(AXIS, low.getAxis()).setValue(JOINED_LOW, state.getValue(swapped ? JOINED_HIGH : JOINED_LOW))
                .setValue(JOINED_HIGH, state.getValue(swapped ? JOINED_LOW : JOINED_HIGH));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        Direction low = Direction.get(Direction.AxisDirection.NEGATIVE, state.getValue(AXIS));
        return mirror.mirror(low) == low ? state
                : state.setValue(JOINED_LOW, state.getValue(JOINED_HIGH)).setValue(JOINED_HIGH, state.getValue(JOINED_LOW));
    }
}
