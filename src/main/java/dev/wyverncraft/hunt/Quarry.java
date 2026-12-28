package dev.wyverncraft.hunt;

import dev.wyverncraft.hunt.rules.Engagement;
import net.minecraft.core.BlockPos;

import java.util.List;
import java.util.UUID;

/** A living entity that one party can reserve. {@link Hunts} knows who hunts it: the beast only knows its own state. */
public interface Quarry {
    /** The middle of its territory. */
    BlockPos home();

    /** From the ground to its top at rest, in blocks. */
    float getHeight();

    /** What each party took off it while it is free. */
    Engagement engagement();

    /** Whether it was already hurt by this player since it is free. */
    boolean wasStruckBy(UUID player);

    /** False while it gets its strength back from the last hunt. */
    boolean canBeReserved();

    /** It only exists for a contract: it goes with it. */
    void setForContract();

    /** Its hunt has just been won by these hunters. Called as it dies. */
    void wonBy(List<UUID> hunters);
}
