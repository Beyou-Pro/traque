package dev.wyverncraft.combat.rules;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.wyverncraft.api.AddonApi;
import dev.wyverncraft.combat.rules.Moveset.Charge;
import dev.wyverncraft.combat.rules.Moveset.Option;
import dev.wyverncraft.combat.rules.Moveset.Power;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Function;

/**
 * A {@link Moveset} written in a file, {@code data/<mod>/moveset/<weapon>.json} in the jar of the mod. Read once, when the game starts, on both
 * sides: the two must have the same file. After an attack only what the file says can follow. docs/guide/2-combat.md describes the file.
 */
@AddonApi
public final class MovesetFile {
    private static final Set<String> FILE = Set.of("base_damage", "power", "charges", "attacks", "start"),
            CHARGE = Set.of("button", "ticks_per_level", "levels", "longest", "speed", "stamina", "slide", "landing", "releases", "after"),
            ATTACK = Set.of("ticks", "hits", "follow", "path", "damage", "stun", "exhaust", "lift", "shock", "push", "advance", "every", "steer", "leap",
                    "then", "focus", "after"),
            OPTION = Set.of("move", "level", "footing", "landed", "fresh", "power", "from", "to");

    private MovesetFile() {}

    /**
     * @param mod  any class of the mod that owns the file
     * @param path from the root of its jar
     */
    public static Moveset read(Class<?> mod, String path) {
        try (var stream = mod.getResourceAsStream("/" + path)) {
            if (stream == null) {
                throw new IllegalStateException("Missing file: " + path);
            }
            return parse(JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (RuntimeException e) {
            throw new IllegalStateException("Cannot read " + path + ": " + e.getMessage(), e);
        }
    }

    static Moveset parse(JsonObject file) {
        known(file, FILE, "the file");
        Moveset.Builder moves = Moveset.builder();
        double base = number(file, "base_damage", 0);
        each(file, "charges", (name, charge) -> {
            known(charge, CHARGE, name);
            moves.charge(name, charge(charge));
            follow(moves, name, charge);
        });
        each(file, "attacks", (name, attack) -> {
            known(attack, ATTACK, name);
            moves.attack(name, attack(attack, base)).closed(name);
            follow(moves, name, attack);
        });
        for (String button : object(file, "start").keySet()) {
            moves.start(button(button), options(file.getAsJsonObject("start").get(button)));
        }
        if (file.has("power")) {
            JsonObject power = file.getAsJsonObject("power");
            known(power, Set.of("button", "damage", "stun"), "power");
            moves.power(new Power(button(power.get("button").getAsString()), (float) number(power, "damage", 1), (float) number(power, "stun", 1)));
        }
        return moves.build();
    }

    private static Charge charge(JsonObject from) {
        List<Option> releases = options(from.get("releases"));
        Option last = releases.getLast();
        if (!last.when().equals(When.ALWAYS)) {
            throw new IllegalArgumentException("the last of the releases must not ask for anything, and \"" + last.move() + "\" does");
        }
        int perLevel = integer(from, "ticks_per_level", 12), levels = integer(from, "levels", 3), longest = integer(from, "longest", 600);
        return new Charge(button(from.get("button").getAsString()), new Hold(perLevel, levels, longest, longest), last.move(),
                releases.subList(0, releases.size() - 1), (float) number(from, "speed", 0), (float) number(from, "stamina", 0), number(from, "slide", 0),
                text(from, "landing"));
    }

    private static Attack attack(JsonObject from, double base) {
        JsonArray hits = from.getAsJsonArray("hits");
        int ticks = integer(from, "ticks", 0);
        Move move = new Move(ticks, hits.get(0).getAsInt(), hits.get(1).getAsInt(), integer(from, "follow", ticks));
        int[] motion = list(from.get("damage"), JsonElement::getAsDouble).stream().mapToInt(times -> (int) Math.round(times * base)).toArray();
        Attack attack = Attack.blade(move, path(from.get("path")), motion).push(number(from, "push", 0))
                .heft(new Attack.Heft((float) number(from, "stun", 0), (float) number(from, "exhaust", 0), number(from, "lift", 0), number(from, "shock", 0)))
                .flow(new Attack.Flow(integer(from, "every", 0), number(from, "steer", 0), number(from, "leap", 0), text(from, "then")));
        if (from.has("focus")) {
            attack = attack.focus(Attack.Focus.valueOf(upper(from.get("focus").getAsString())));
        }
        if (from.has("advance")) {
            JsonArray advance = from.getAsJsonArray("advance");
            attack = attack.advance(advance.get(0).getAsInt(), advance.get(1).getAsInt(), advance.get(2).getAsDouble());
        }
        return attack;
    }

    /** A name, or a name and a number: {@code "falling"}, {@code ["level", 90]}. */
    private static BladePath path(JsonElement from) {
        JsonArray parts = from.isJsonArray() ? from.getAsJsonArray() : new JsonArray();
        String name = from.isJsonArray() ? parts.get(0).getAsString() : from.getAsString();
        return switch (name) {
            case "falling" -> BladePath.falling();
            case "rising" -> BladePath.rising();
            case "level" -> BladePath.level(parts.get(1).getAsDouble());
            case "backhand" -> BladePath.backhand(parts.get(1).getAsDouble());
            case "turning" -> BladePath.turning(parts.get(1).getAsInt());
            case "rolling" -> BladePath.rolling(parts.get(1).getAsInt());
            default -> throw new IllegalArgumentException("no path is called \"" + name + "\"");
        };
    }

    private static void follow(Moveset.Builder moves, String name, JsonObject move) {
        for (String button : object(move, "after").keySet()) {
            moves.after(name, button(button), options(move.getAsJsonObject("after").get(button)));
        }
    }

    /** A name, or a list of names and of names with conditions. */
    private static List<Option> options(JsonElement from) {
        return list(from, MovesetFile::option);
    }

    private static Option option(JsonElement from) {
        if (from.isJsonPrimitive()) {
            return new Option(from.getAsString(), When.ALWAYS);
        }
        JsonObject option = from.getAsJsonObject();
        known(option, OPTION, "an option");
        Footing footing = option.has("footing") ? Footing.valueOf(upper(option.get("footing").getAsString())) : null;
        return new Option(option.get("move").getAsString(), new When(integer(option, "level", 0), footing, flag(option, "landed"), flag(option, "fresh"),
                flag(option, "power"), integer(option, "from", 0), integer(option, "to", Integer.MAX_VALUE)));
    }

    private static <T> List<T> list(JsonElement from, Function<JsonElement, T> each) {
        List<T> list = new ArrayList<>();
        if (from.isJsonArray()) {
            from.getAsJsonArray().forEach(element -> list.add(each.apply(element)));
        } else {
            list.add(each.apply(from));
        }
        return list;
    }

    private interface Entry {
        void read(String name, JsonObject value);
    }

    /** Any mistake is told with the name of the move. */
    private static void each(JsonObject file, String key, Entry entry) {
        JsonObject all = object(file, key);
        for (String name : all.keySet()) {
            try {
                entry.read(name, all.getAsJsonObject(name));
            } catch (RuntimeException e) {
                throw new IllegalArgumentException(name + ": " + e.getMessage(), e);
            }
        }
    }

    private static void known(JsonObject object, Set<String> keys, String where) {
        for (String key : object.keySet()) {
            if (!keys.contains(key)) {
                throw new IllegalArgumentException("\"" + key + "\" means nothing in " + where);
            }
        }
    }

    private static CombatAction button(String name) {
        return CombatAction.valueOf(upper(name));
    }

    private static String upper(String name) {
        return name.toUpperCase(Locale.ROOT);
    }

    private static JsonObject object(JsonObject from, String key) {
        return from.has(key) ? from.getAsJsonObject(key) : new JsonObject();
    }

    private static double number(JsonObject from, String key, double otherwise) {
        return from.has(key) ? from.get(key).getAsDouble() : otherwise;
    }

    private static int integer(JsonObject from, String key, int otherwise) {
        return from.has(key) ? from.get(key).getAsInt() : otherwise;
    }

    private static String text(JsonObject from, String key) {
        return from.has(key) ? from.get(key).getAsString() : "";
    }

    @Nullable
    private static Boolean flag(JsonObject from, String key) {
        return from.has(key) ? from.get(key).getAsBoolean() : null;
    }
}
