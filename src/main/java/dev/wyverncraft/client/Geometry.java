package dev.wyverncraft.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.wyverncraft.Wyverncraft;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/** Reads the boxes of a beast or of the armour from {@code assets/wyverncraft/geometry}, where the script that paints them has written them. */
public final class Geometry {
    private Geometry() {}

    public static LayerDefinition read(String name) {
        String path = "/assets/" + Wyverncraft.ID + "/geometry/" + name + ".json";
        JsonObject file;
        try (var stream = Objects.requireNonNull(Geometry.class.getResourceAsStream(path), path)) {
            file = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        var mesh = new MeshDefinition();
        Map<String, PartDefinition> parts = new HashMap<>();
        // A bone always comes after the one it hangs on.
        for (var element : file.getAsJsonArray("bones")) {
            JsonObject bone = element.getAsJsonObject();
            var boxes = CubeListBuilder.create();
            for (var each : bone.getAsJsonArray("boxes")) {
                JsonObject box = each.getAsJsonObject();
                JsonArray from = box.getAsJsonArray("from"), size = box.getAsJsonArray("size"), uv = box.getAsJsonArray("uv");
                boxes.texOffs(uv.get(0).getAsInt(), uv.get(1).getAsInt()).addBox(at(from, 0), at(from, 1), at(from, 2),
                        at(size, 0), at(size, 1), at(size, 2),
                        new CubeDeformation(box.has("grow") ? box.get("grow").getAsFloat() : 0));
            }
            JsonArray at = bone.getAsJsonArray("at"), turn = bone.getAsJsonArray("turn");
            PartDefinition parent = bone.has("parent") ? Objects.requireNonNull(parts.get(bone.get("parent").getAsString())) : mesh.getRoot();
            String boneName = bone.get("name").getAsString();
            parts.put(boneName, parent.addOrReplaceChild(boneName, boxes, PartPose.offsetAndRotation(at(at, 0), at(at, 1), at(at, 2),
                    at(turn, 0) * Mth.DEG_TO_RAD, at(turn, 1) * Mth.DEG_TO_RAD, at(turn, 2) * Mth.DEG_TO_RAD)));
        }
        int texture = file.get("texture").getAsInt();
        return LayerDefinition.create(mesh, texture, texture);
    }

    private static float at(JsonArray values, int index) {
        return values.get(index).getAsFloat();
    }
}
