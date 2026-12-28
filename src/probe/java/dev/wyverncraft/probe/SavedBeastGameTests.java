package dev.wyverncraft.probe;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.beast.Corvalith;
import dev.wyverncraft.beast.carving.Carcass;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

/** Worlds of the past. The texts below are what version 0.24.0 writes: never change them to please the code. */
@GameTestHolder(Wyverncraft.ID)
@PrefixGameTestTemplate(false)
public final class SavedBeastGameTests {
    private static final UUID HUNTER = new UUID(0x0000000100000002L, 0x0000000300000004L), STRANGER = new UUID(5, 6);

    /** Wounded, with its crest and its tail broken, known by a hunter, reserved for a contract. */
    private static final String ALIVE = """
            {id: "wyverncraft:corvalith", Health: 123.5f, Height: 6.1f, PartDamage: {head: 110.0f, body: 200.0f, left_leg: 12.5f, tail: 130.0f}, Fled: 1b,
             Hunters: [[I; 1, 2, 3, 4]], CorpseTicks: 0, Carved: {}, Natural: 1b, Seen: 1234L, Home: [I; 100, 64, -20], Reserved: 1b,
             RestsUntil: 9000000000L, ForContract: 1b, SeveredTail: [I; 7, 8, 9, 10]}""";
    /** What one that nobody ever met writes. */
    private static final String CALM = """
            {id: "wyverncraft:corvalith", Health: 500.0f, Height: 5.0f, PartDamage: {}, Fled: 0b, Hunters: [], CorpseTicks: 0, Carved: {},
             Reserved: 0b, RestsUntil: 0L, ForContract: 0b}""";
    private static final String DEAD = """
            {id: "wyverncraft:corvalith", Health: 0.0f, Height: 5.8f, PartDamage: {right_leg: 80.0f}, Fled: 1b, Hunters: [[I; 1, 2, 3, 4]], CorpseTicks: 300,
             Carved: {"00000001-0000-0002-0000-000300000004": 2}, CarvedBy: [[I; 1, 2, 3, 4]], Home: [I; 1, 2, 3], Reserved: 0b, RestsUntil: 0L, ForContract: 0b}""";
    private static final String TAIL = """
            {id: "wyverncraft:corvalith_tail", Scale: 1.05f, TicksLeft: 777, Carved: {"00000001-0000-0002-0000-000300000004": 1}, CarvedBy: [[I; 1, 2, 3, 4]]}""";

    private static CompoundTag read(String text) {
        try {
            return TagParser.parseTag(text);
        } catch (CommandSyntaxException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Entity load(GameTestHelper helper, String text) {
        return EntityType.loadEntityRecursive(read(text), helper.getLevel(), entity -> entity);
    }

    /** Every key comes back as it was, and nothing of ours is new. */
    private static void savesTheSame(GameTestHelper helper, Entity loaded, String text) {
        CompoundTag before = read(text), after = loaded.saveWithoutId(new CompoundTag());
        for (String key : before.getAllKeys()) {
            if (!key.equals("id")) {
                helper.assertValueEqual(after.get(key), before.get(key), key);
            }
        }
        // The optional ones.
        for (String key : List.of("Natural", "Seen", "Home", "CarvedBy", "SeveredTail")) {
            helper.assertValueEqual(after.contains(key), before.contains(key), "whether there is " + key);
        }
    }

    private static Set<String> broken(Corvalith beast) {
        Set<String> broken = new TreeSet<>();
        beast.wheel().stream().filter(beast::isBroken).forEach(part -> broken.add(part.name()));
        return broken;
    }

    @GameTest(template = "room")
    public static void aWoundedCorvalithOfAnOldWorldIsTheSame(GameTestHelper helper) {
        var beast = (Corvalith) load(helper, ALIVE);
        helper.assertValueEqual(broken(beast), new HashSet<>(List.of("head", "tail")), "broken");
        helper.assertTrue(beast.isAlive() && beast.isLimping() && beast.isNatural() && !beast.isCarvable(), "alive, wounded, of the wild");
        helper.assertTrue(Math.abs(beast.getHeight() - 6.1f) < 1e-5, "height " + beast.getHeight());
        helper.assertValueEqual(beast.getHealth(), 123.5f, "health");
        helper.assertValueEqual(beast.home(), new BlockPos(100, 64, -20), "home");
        helper.assertTrue(beast.wasStruckBy(HUNTER) && !beast.wasStruckBy(STRANGER), "who hurt it");
        helper.assertFalse(beast.canBeReserved(), "it still rests");
        helper.assertValueEqual(beast.carvings().left(STRANGER), 3, "carvings of anybody");
        savesTheSame(helper, beast, ALIVE);
        helper.succeed();
    }

    @GameTest(template = "room")
    public static void aCalmCorvalithOfAnOldWorldIsTheSame(GameTestHelper helper) {
        var beast = (Corvalith) load(helper, CALM);
        helper.assertTrue(broken(beast).isEmpty() && !beast.isLimping() && !beast.isNatural() && beast.canBeReserved(), "untouched");
        savesTheSame(helper, beast, CALM);
        helper.succeed();
    }

    @GameTest(template = "room")
    public static void aBodyOfAnOldWorldIsStillCarved(GameTestHelper helper) {
        var beast = (Corvalith) load(helper, DEAD);
        helper.assertTrue(beast.isDeadOrDying() && beast.isCarvable(), "a body");
        helper.assertValueEqual(broken(beast), Set.of("right_leg"), "broken");
        helper.assertValueEqual(beast.corpseTicks(0), 300f, "since its death");
        helper.assertValueEqual(beast.carvings().left(HUNTER), 1, "left for its hunter");
        helper.assertValueEqual(beast.carvings().left(STRANGER), 0, "left for somebody else");
        helper.assertValueEqual(beast.carvingLoot().location(), Wyverncraft.id("beast/corvalith_body"), "loot");
        savesTheSame(helper, beast, DEAD);
        helper.succeed();
    }

    @GameTest(template = "room")
    public static void aSeveredTailOfAnOldWorldIsTheSame(GameTestHelper helper) {
        Entity tail = load(helper, TAIL);
        var carcass = (Carcass) tail;
        helper.assertTrue(carcass.isCarvable(), "carvable");
        helper.assertTrue(Math.abs(tail.getBbWidth() - 1.4f * 1.05f) < 1e-4, "its size");
        helper.assertValueEqual(carcass.carvings().left(HUNTER), 0, "left for its hunter");
        helper.assertValueEqual(carcass.carvingLoot().location(), Wyverncraft.id("beast/corvalith_tail"), "loot");
        savesTheSame(helper, tail, TAIL);
        helper.succeed();
    }
}
