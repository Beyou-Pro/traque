package com.example.huntaddon.beast;

import com.example.huntaddon.ExampleBeasts;
import com.example.huntaddon.HuntAddon;
import dev.wyverncraft.beast.BeastPart;
import dev.wyverncraft.beast.BeastPart.Box;
import dev.wyverncraft.beast.BeastSpecies;
import dev.wyverncraft.beast.GreatBeast;
import dev.wyverncraft.beast.rules.BeastThought.Pause;
import dev.wyverncraft.beast.rules.BodyPart;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** A low beast of stone with one horn. It charges from far away, and is lost for a moment once its horn breaks. */
public final class Cairnhorn extends GreatBeast<CairnhornMove, CairnhornThought> {
    public static final BeastPart
            /** "horn" is a name of our own: its hit zones, its loot table and its texts have it too. */
            HORN = BeastPart.breaking("horn", new BodyPart("horn"), 0, 60)
                    .boxes(new Box(1.2f, 1.7f, "head", 0, -4, -4)).loses("horn").bares("horn_stub"),
            BODY = BeastPart.solid("body", BodyPart.BODY, BeastPart.CENTRE)
                    .boxes(new Box(1.7f, 2.2f, "body", 0, 5, -4), new Box(1.7f, 2.2f, "body", 0, 5, 6)),
            TAIL = BeastPart.breaking("tail", BodyPart.TAIL, 180, 80).boxes(new Box(1.1f, 1.1f, "tail", 0, 0, 12).onceBroken("body", 0, -2, 11))
                    .loses("tail").bares("tail_stump").falls(ExampleBeasts.CAIRNHORN_TAIL, "tail", 0, 0, 9, "tail_cut");

    public static final BeastSpecies<CairnhornMove, CairnhornThought> SPECIES = BeastSpecies
            .of(HuntAddon.id("cairnhorn"), CairnhornMove.values(), CairnhornThought.values(), new CairnhornPoses())
            .height(2.6f, 3, 3.4f, 30)
            .parts(HORN, BODY, TAIL)
            .comes(2.6, 8).turns(3, 5).shoulder(1.6).flees(0.2f).body(2, 40 * 20)
            .build();

    public Cairnhorn(EntityType<? extends Cairnhorn> type, Level level) {
        super(type, level, SPECIES);
        xpReward = 20;
    }

    @Override
    protected boolean suits(CairnhornMove move, double distance, double angle, boolean turnsFirst) {
        return switch (move) {
            case BUTT -> distance <= 3 && Math.abs(angle) <= 35;
            case CHARGE -> distance >= 4.5 && distance <= 10 && Math.abs(angle) <= 15;
            case DAZED -> false;
        };
    }

    @Override
    protected Pause<CairnhornThought> pauseAfter(CairnhornMove move, int before) {
        return new Pause<>(CairnhornThought.WATCH, move == CairnhornMove.CHARGE ? 50 : 25);
    }

    @Override
    protected void act(CairnhornMove move, int tick, @Nullable LivingEntity target) {
        if (tick == 0) {
            playSound(move == CairnhornMove.DAZED ? SoundEvents.RAVAGER_STUNNED : SoundEvents.RAVAGER_ROAR, 1, 0.8f);
        } else if (move == CairnhornMove.CHARGE && move.move().isHitting(tick)) {
            Vec3 forward = Vec3.directionFromRotation(0, getYRot()).scale(0.55 * getScale());
            setDeltaMovement(forward.x, getDeltaMovement().y, forward.z);
            dust(getX(), getZ(), 4);
        }
    }

    @Override
    protected void onBroken(BeastPart part, Vec3 at) {
        playSound(SoundEvents.DEEPSLATE_BREAK, 2, 0.6f);
    }

    @Override
    protected CairnhornMove whenBroken(BeastPart part) {
        return CairnhornMove.DAZED;
    }

    @Override
    protected void call() {
        playSound(SoundEvents.RAVAGER_AMBIENT, 8, 0.6f);
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.RAVAGER_HURT;
    }
}
