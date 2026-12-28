package dev.wyverncraft.api;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.TreeSet;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/** The example is only worth something if every addon could be written the same way. */
class ExampleAddonTest {
    private static final Pattern IMPORT = Pattern.compile("^import (?:static )?(dev\\.wyverncraft\\.[\\w.]+?)(?:\\.\\*)?;", Pattern.MULTILINE);

    @Test
    void theExampleOnlyUsesTheApi() throws IOException {
        var outside = new TreeSet<String>();
        // Gradle runs the tests in another folder.
        Path sources = Path.of(System.getProperty("wyverncraft.example"));
        try (var files = Files.walk(sources)) {
            for (Path file : files.filter(path -> path.toString().endsWith(".java")).toList()) {
                String text = Files.readString(file);
                var found = IMPORT.matcher(text);
                while (found.find()) {
                    if (!isApi(found.group(1))) {
                        outside.add(sources.relativize(file) + ": " + found.group(1));
                    }
                }
                assertFalse(text.replaceAll("(?m)^import .*$", "").contains("dev.wyverncraft."), "A full name in " + file + " hides from this test");
            }
        }
        assertEquals(new TreeSet<>(), outside, "Neither in dev.wyverncraft.api nor marked with @AddonApi");
    }

    /** The class, or for a nested class or a static import, one of those around it. */
    private static boolean isApi(String name) {
        for (String each = name; each.contains("."); each = each.substring(0, each.lastIndexOf('.'))) {
            if (each.startsWith("dev.wyverncraft.api.")) {
                return true;
            }
            try {
                if (Class.forName(each, false, ExampleAddonTest.class.getClassLoader()).isAnnotationPresent(AddonApi.class)) {
                    return true;
                }
            } catch (ClassNotFoundException e) {
                // A package, or a member: look around it.
            }
        }
        return false;
    }
}
