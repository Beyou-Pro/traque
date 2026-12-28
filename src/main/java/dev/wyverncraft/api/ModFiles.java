package dev.wyverncraft.api;

import com.google.gson.JsonObject;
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
        return asset(name.withPath(path -> "geometry/" + path + ".json"));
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
            throw new IllegalArgumentException("Missing file: assets/" + file.getNamespace() + "/" + file.getPath(), e);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
