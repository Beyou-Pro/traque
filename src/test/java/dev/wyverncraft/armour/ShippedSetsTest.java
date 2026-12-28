package dev.wyverncraft.armour;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import dev.wyverncraft.armour.rules.ArmourGroup;
import dev.wyverncraft.armour.rules.ArmourPiece;
import dev.wyverncraft.armour.rules.ArmourSet;
import dev.wyverncraft.armour.rules.Carrier;
import dev.wyverncraft.armour.rules.Condition;
import dev.wyverncraft.armour.rules.Skill;
import dev.wyverncraft.armour.rules.SkillParameter;
import dev.wyverncraft.armour.rules.Worn;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The bonus of each set of our own files that has one, with any number of their pieces. */
class ShippedSetsTest {
    private static final Worn.Catalogue SHIPPED = new Worn.Catalogue() {
        private <A> A read(String kind, String id, Codec<A> codec) {
            try (var stream = ShippedSetsTest.class.getResourceAsStream("/data/wyverncraft/wyverncraft/" + kind + "/" + id.substring(id.indexOf(':') + 1) + ".json")) {
                JsonElement json = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8));
                return codec.parse(JsonOps.INSTANCE, json).getOrThrow();
            } catch (IOException error) {
                throw new UncheckedIOException(error);
            }
        }

        @Override
        public Skill skill(String id) {
            return read("skill", id, ArmourData.SKILL);
        }

        @Override
        public ArmourSet set(String id) {
            return read("armour_set", id, ArmourData.SET);
        }

        @Override
        public ArmourGroup group(String id) {
            return null;
        }
    };

    private static Worn worn(String set, int pieces) {
        return Worn.of(Collections.nCopies(pieces, new Worn.Source(Carrier.ARMOUR,
                new ArmourPiece(0, Map.of(), Map.of(), Optional.of("wyverncraft:" + set)), List.of())), SHIPPED);
    }

    /** The tiers replace each other: at four pieces the stamina does not come back twice. */
    @ParameterizedTest
    @CsvSource({"0, 0, 0", "1, 0, 0", "2, 10, 0", "3, 10, 0", "4, 10, 15", "5, 10, 15"})
    void eachNumberOfPieces(int pieces, float stamina, float affinity) {
        var worn = worn("corvalith", pieces);
        assertEquals(stamina, worn.value(SkillParameter.STAMINA_BACK, Set.of(Condition.DODGE)));
        assertEquals(affinity, worn.value(SkillParameter.AFFINITY, Set.of(Condition.DODGE)));
        assertEquals(0, worn.value(SkillParameter.AFFINITY), "only after a dodge");
        assertEquals(stamina > 0 ? 100 : 0, worn.recharge(Condition.DODGE));
    }

    @ParameterizedTest
    @CsvSource({"1, 0, 0", "2, 10, 0", "3, 10, 0", "4, 20, 8", "5, 20, 8"})
    void theBloodClawOneOnlyWorksWounded(int pieces, float affinity, float raw) {
        var worn = worn("bloodclaw", pieces);
        assertEquals(affinity, worn.value(SkillParameter.AFFINITY, Set.of(Condition.RED_HEALTH)));
        assertEquals(raw, worn.value(SkillParameter.RAW, Set.of(Condition.RED_HEALTH)));
        assertEquals(0, worn.value(SkillParameter.AFFINITY), "not without a wound");
    }

    @ParameterizedTest
    @CsvSource({"1, 0, 0, 0", "2, 20, 40, 10", "3, 20, 40, 10", "4, 40, 80, 15", "5, 40, 80, 15"})
    void theGalevoltOneBuildsUp(int pieces, float first, float then, float affinity) {
        var worn = worn("galevolt", pieces);
        assertEquals(first, worn.value(SkillParameter.ELEMENT, Set.of(Condition.CHAIN)));
        assertEquals(then, worn.value(SkillParameter.ELEMENT, Set.of(Condition.LONG_CHAIN)));
        assertEquals(affinity, worn.value(SkillParameter.AFFINITY, Set.of(Condition.LONG_CHAIN)));
        assertEquals(0, worn.value(SkillParameter.ELEMENT), "not before a blow");
    }
}
