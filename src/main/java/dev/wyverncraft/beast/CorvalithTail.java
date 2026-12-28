package dev.wyverncraft.beast;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/** The end of a Corvalith's tail, with its crystals. */
public final class CorvalithTail extends SeveredPart {
    public CorvalithTail(EntityType<? extends CorvalithTail> type, Level level) {
        super(type, level);
    }

    @Override
    protected void land() {
        playSound(SoundEvents.AMETHYST_BLOCK_FALL, 1.5f, 0.6f);
    }
}
