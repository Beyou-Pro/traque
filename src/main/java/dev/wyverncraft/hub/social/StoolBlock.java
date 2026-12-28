package dev.wyverncraft.hub.social;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** One person sits on it, with an empty hand. */
public class StoolBlock extends Block {
    private static final double HEIGHT = 10 / 16.0;
    private static final VoxelShape SHAPE = box(2, 0, 2, 14, 10, 14);

    public StoolBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty() || player.isSecondaryUseActive() || player.isPassenger()) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer hunter) {
            sit(hunter, pos);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private static void sit(ServerPlayer hunter, BlockPos pos) {
        Level level = hunter.level();
        String refused = !level.getEntitiesOfClass(Seat.class, new AABB(pos), Seat::isVehicle).isEmpty() ? "taken"
                : !level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty() ? "no_room"
                : !isNear(hunter, pos) ? "too_far" : null;
        if (refused != null) {
            hunter.displayClientMessage(Component.translatable("message.wyverncraft.seat_" + refused), true);
            return;
        }
        Seat seat = Seat.on(level, pos, HEIGHT, hunter.position());
        level.addFreshEntity(seat);
        // Forced: the game would otherwise refuse for three seconds to whoever just got up.
        hunter.startRiding(seat, true);
    }

    private static boolean isNear(ServerPlayer hunter, BlockPos pos) {
        Vec3 stool = pos.getBottomCenter();
        return hunter.position().closerThan(stool, Footing.REACH) && Footing.leads(hunter, hunter.position(), stool, pos);
    }
}
