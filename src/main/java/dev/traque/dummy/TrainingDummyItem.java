package dev.traque.dummy;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.shapes.VoxelShape;

final class TrainingDummyItem extends Item {
    TrainingDummyItem(Properties properties) {
        super(properties);
    }

    /** Stands the dummy on the floor of the clicked space, facing the player. */
    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos space = new BlockPlaceContext(context).getClickedPos();
        BlockPos below = space.below();
        VoxelShape floor = level.getBlockState(below).getCollisionShape(level, below);
        if (floor.isEmpty()) {
            return InteractionResult.FAIL;
        }
        double x = space.getX() + 0.5, y = below.getY() + floor.max(Direction.Axis.Y), z = space.getZ() + 0.5;
        var box = TrainingDummies.ENTITY.get().getDimensions().makeBoundingBox(x, y, z);
        if (!level.noCollision(null, box) || !level.getEntities(null, box).isEmpty()) {
            return InteractionResult.FAIL;
        }
        ItemStack stack = context.getItemInHand();
        if (level instanceof ServerLevel server) {
            var dummy = TrainingDummies.ENTITY.get().create(server,
                    EntityType.createDefaultStackConfig(server, stack, context.getPlayer()),
                    space, MobSpawnType.SPAWN_EGG, false, false);
            if (dummy == null) {
                return InteractionResult.FAIL;
            }
            float facing = context.getRotation() + 180;
            dummy.moveTo(x, y, z, facing, 0);
            dummy.setYBodyRot(facing);
            dummy.setYHeadRot(facing);
            server.addFreshEntity(dummy);
            dummy.playSound(SoundEvents.WOOD_PLACE);
            dummy.gameEvent(GameEvent.ENTITY_PLACE, context.getPlayer());
        }
        stack.consume(1, context.getPlayer());
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
