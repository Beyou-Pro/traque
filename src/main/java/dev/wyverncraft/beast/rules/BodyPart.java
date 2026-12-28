package dev.wyverncraft.beast.rules;

import dev.wyverncraft.api.AddonApi;

import java.util.Objects;
import java.util.regex.Pattern;

/**
 * What kind of place is hit. What it lets through depends on the creature, and is written under this name in its hit zones: several parts may share one,
 * like both legs. Any name does, these are only the ones that we use.
 */
@AddonApi
public record BodyPart(String name) {
    private static final Pattern NAME = Pattern.compile("[a-z0-9_]+");

    public static final BodyPart HEAD = new BodyPart("head"), BODY = new BodyPart("body"), ARM = new BodyPart("arm"), TAIL = new BodyPart("tail"),
            LEG = new BodyPart("leg");

    public BodyPart {
        if (!isName(Objects.requireNonNull(name))) {
            throw new IllegalArgumentException("Not a name for a part, only a-z, 0-9 and _: " + name);
        }
    }

    public static boolean isName(String name) {
        return NAME.matcher(name).matches();
    }

    @Override
    public String toString() {
        return name;
    }
}
