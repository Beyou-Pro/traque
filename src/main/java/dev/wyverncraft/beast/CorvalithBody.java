package dev.wyverncraft.beast;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.beast.BeastPart.Box;
import dev.wyverncraft.beast.rules.BodyPart;
import dev.wyverncraft.beast.rules.CorvalithMove;
import dev.wyverncraft.beast.rules.CorvalithThought;

/** What a Corvalith is made of. The bones are those of tools/make_corvalith.py. */
public final class CorvalithBody {
    /** Out of its 500 health. Its left leg is on the left of the wheel, as from behind it. */
    public static final BeastPart
            HEAD = BeastPart.breaking("head", BodyPart.HEAD, 0, 110)
                    .boxes(new Box(1.6f, 1.5f, "head", 0, -1, -6)).loses("crest").bares("crest_broken"),
            BODY = BeastPart.solid("body", BodyPart.BODY, BeastPart.CENTRE)
                    .boxes(new Box(1.7f, 1.9f, "body", 0, 0, -9), new Box(1, 1.1f, "body", 0, -1, 1)),
            LEFT_LEG = leg("left", 1, 270), RIGHT_LEG = leg("right", -1, 90),
            TAIL = BeastPart.breaking("tail", BodyPart.TAIL, 180, 130)
                    .boxes(new Box(1.3f, 1.3f, "tail_1", 0, 0, 6), new Box(1.3f, 1.4f, "tail_0", 0, 0, 7),
                            new Box(1.6f, 1.5f, "tail_2", 0, 0, 12).onceBroken("tail_1", 0, 0, 6))
                    .loses("tail_2").bares("tail_stump").falls(Beasts.CORVALITH_TAIL, "tail_2", 0, 0, 11, "tail_cut");

    public static final BeastSpecies<CorvalithMove, CorvalithThought> SPECIES = BeastSpecies
            .of(Wyverncraft.id("corvalith"), CorvalithMove.values(), CorvalithThought.values(), CorvalithPoses.POSES)
            .height(5, 5.8f, 6.6f, 53.6f)
            .parts(HEAD, BODY, LEFT_LEG, RIGHT_LEG, TAIL)
            // Half a turn takes more than two seconds. Only fear makes it faster.
            .turns(3.5f, 8)
            .comes(3.4, 9)
            .shoulder(2.6)
            .flees(0.3f)
            .body(3, 60 * 20)
            .build();

    private CorvalithBody() {}

    /** From the hip to the toes. */
    private static BeastPart leg(String side, float out, float angle) {
        return BeastPart.breaking(side + "_leg", BodyPart.LEG, angle, 80)
                .boxes(new Box(1.2f, 2.8f, side + "_leg", out, -6, 0).to(side + "_toes", out, 2, -1))
                .loses(side + "_thigh").bares(side + "_bare", side + "_scar");
    }
}
