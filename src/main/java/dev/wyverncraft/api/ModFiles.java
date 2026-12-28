package dev.wyverncraft.api;

import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.ModList;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;

/**
 * Files read straight from the jar of the mod that owns them, by the server as well. Resource packs do not change them: the shape of a beast is
 * also where it can be hit.
 */
public final class ModFiles {
    private ModFiles() {}

    /** The boxes written in {@code assets/<namespace>/geometry/<path>.json}, by whichever mod has this namespace. */
    public static JsonObject geometry(ResourceLocation name) {
        return asset(file(name));
    }

    private static ResourceLocation file(ResourceLocation geometry) {
        return geometry.withPath(path -> "geometry/" + path + ".json");
    }

    /** For an error about what it says. */
    public static String geometryFile(ResourceLocation name) {
        return inJar(file(name));
    }

    private static String inJar(ResourceLocation file) {
        return "assets/" + file.getNamespace() + "/" + file.getPath();
    }

    private static JsonObject asset(ResourceLocation file) {
        var mod = ModList.get().getModFileById(file.getNamespace());
        if (mod == null) {
            throw new IllegalArgumentException("No mod is called \"" + file.getNamespace() + "\", so nothing can be read from " + file);
        }
        var path = mod.getFile().findResource("assets", file.getNamespace(), file.getPath());
        try (var reader = new InputStreamReader(Files.newInputStream(path), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        } catch (NoSuchFileException e) {
            throw new IllegalArgumentException("Missing file: " + inJar(file), e);
        } catch (JsonParseException | IllegalStateException e) {
            throw new IllegalArgumentException("Not a JSON object: " + inJar(file) + ": " + e.getMessage(), e);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
