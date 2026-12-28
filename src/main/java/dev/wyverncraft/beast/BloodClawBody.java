package dev.wyverncraft.beast;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.beast.BeastPart.Box;
import dev.wyverncraft.beast.rules.BeastThought;
import dev.wyverncraft.beast.rules.BloodClawMove;
import dev.wyverncraft.beast.rules.BodyPart;

import java.util.stream.IntStream;

/** What a BloodClaw is made of. The bones are those of tools/make_bloodclaw.py. */
public final class BloodClawBody {
    private static final int CLAWS_OF_A_PAW = 6;

    /** Out of its 550 health. Its left paws are on the left of the wheel, as from behind it. */
    public static final BeastPart
            HEAD = BeastPart.breaking("head", BodyPart.HEAD, 0, 110)
                    .boxes(new Box(0.8f, 0.8f, "head", 0, 0, -4), new Box(0.65f, 0.6f, "head", 0, 0.5f, -14))
                    .loses("teeth", "teeth_low").bares("teeth_broken", "teeth_low_broken"),
            BODY = BeastPart.solid("body", BodyPart.BODY, BeastPart.CENTRE)
                    .boxes(new Box(1, 1.1f, "spine_0", 0, 3, -6), new Box(0.75f, 0.8f, "neck_0", 0, 1, -6), new Box(0.9f, 0.95f, "spine_2", 0, 1.5f, 1),
                            new Box(0.95f, 0.85f, "pelvis", 0, 0, 3)),
            LEFT_FORELEG = foreleg("left", 300), RIGHT_FORELEG = foreleg("right", 60),
            LEFT_HINDLEG = hindleg("left", 240), RIGHT_HINDLEG = hindleg("right", 120),
            TAIL = BeastPart.breaking("tail", BodyPart.TAIL, 180, 110)
                    .boxes(new Box(0.7f, 0.65f, "tail_5", 0, 0, 3).onceBroken("tail_4", 0, 0, 5), new Box(0.75f, 0.7f, "tail_1", 0, 0, 4),
                            new Box(0.75f, 0.65f, "tail_3", 0, 0, 2), new Box(0.85f, 0.85f, "tail_6", 0, 0, 7).onceBroken("tail_3", 0, 0, 7))
                    .loses("tail_5").bares("tail_stump").falls(Beasts.BLOODCLAW_TAIL, "tail_5", 0, 0, 10, "tail_cut");

    public static final BeastSpecies<BloodClawMove, BeastThought> SPECIES = BeastSpecies
            .of(Wyverncraft.id("bloodclaw"), BloodClawMove.values(), new BeastThought[0], BloodClawPoses.POSES)
            .height(2.35f, 2.6f, 3.1f, 41.6f)
            .parts(HEAD, BODY, LEFT_FORELEG, RIGHT_FORELEG, LEFT_HINDLEG, RIGHT_HINDLEG, TAIL)
            .turns(8, 8)
            .shoulder(1.8)
            .body(3, 60 * 20)
            .build();

    private BloodClawBody() {}

    /** Its claws break. */
    private static BeastPart foreleg(String side, float angle) {
        return BeastPart.breaking(side + "_foreleg", BodyPart.LEG, angle, 80)
                .boxes(new Box(0.6f, 0.85f, side + "_fore_wrist", 0, 1, 0), new Box(0.6f, 0.8f, side + "_fore_elbow", 0, 0, 0))
                .loses(claws(side, "whole")).bares(claws(side, "broken"));
    }

    private static String[] claws(String side, String state) {
        return IntStream.range(0, CLAWS_OF_A_PAW).mapToObj(i -> side + "_fore_claw_" + i + "_" + state).toArray(String[]::new);
    }

    private static BeastPart hindleg(String side, float angle) {
        return BeastPart.solid(side + "_hindleg", BodyPart.LEG, angle)
                .boxes(new Box(0.6f, 0.9f, side + "_hind_ankle", 0, 5, 0), new Box(0.75f, 0.8f, side + "_hind_knee", 0, -1, 1));
    }
}
