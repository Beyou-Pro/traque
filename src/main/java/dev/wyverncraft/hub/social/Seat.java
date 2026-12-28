package dev.wyverncraft.hub.social;

import dev.wyverncraft.Wyverncraft;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

import java.util.Comparator;

/** What somebody on a stool rides: nothing that can be seen, there only as long as they sit. */
@EventBusSubscriber(modid = Wyverncraft.ID)
public final class Seat extends Entity {
    /** The game tells the player that they got up only if the seat is still there a moment later. */
    private static final int KEPT_EMPTY = 5;

    /** Where the hunter stood before. */
    private Vec3 from = Vec3.ZERO;
    private int empty;

    Seat(EntityType<Seat> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    static Seat on(Level level, BlockPos stool, double height, Vec3 from) {
        Seat seat = new Seat(Social.SEAT.get(), level);
        seat.setPos(stool.getX() + 0.5, stool.getY() + height, stool.getZ() + 0.5);
        seat.from = from;
        return seat;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            return;
        }
        if (!(level().getBlockState(blockPosition()).getBlock() instanceof StoolBlock)) {
            ejectPassengers();
        }
        empty = isVehicle() ? 0 : empty + 1;
        if (empty > KEPT_EMPTY) {
            discard();
        }
    }

    /** Beside the stool, on the side the hunter came from. If nothing is free there, back where they stood. */
    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity sitter) {
        BlockPos stool = blockPosition();
        return BlockPos.betweenClosedStream(stool.offset(-1, -1, -1), stool.offset(1, 0, 1))
                .filter(at -> (at.getX() != stool.getX() || at.getZ() != stool.getZ()) && !(level().getBlockState(at).getBlock() instanceof StoolBlock))
                .map(at -> Footing.on(level(), at)).filter(spot -> spot != null && Footing.leads(sitter, from, spot, null))
                .min(Comparator.comparingDouble(from::distanceToSqr)).orElse(from);
    }

    /** Before the game saves the player, who would otherwise come back inside the stool. */
    @SubscribeEvent
    static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity().getVehicle() instanceof Seat) {
            event.getEntity().stopRiding();
        }
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {}

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}
}
