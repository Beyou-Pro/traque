package dev.wyverncraft.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.wyverncraft.api.AddonApi;
import dev.wyverncraft.api.ModFiles;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/** Makes a model of the boxes of a beast or of a piece of armour, as the scripts of tools/ write them. For the other mods too. */
@AddonApi
public final class Geometry {
    private Geometry() {}

    /** @param name of the file, see {@link ModFiles#geometry} */
    public static LayerDefinition read(ResourceLocation name) {
        JsonObject file = ModFiles.geometry(name);
        try {
            return read(file);
        } catch (RuntimeException e) {
            // What is missing or of another kind: the library that reads it does not say where.
            throw new IllegalArgumentException("Wrong boxes in " + ModFiles.geometryFile(name) + ": " + e, e);
        }
    }

    private static LayerDefinition read(JsonObject file) {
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
            PartDefinition parent = bone.has("parent") ? Objects.requireNonNull(parts.get(bone.get("parent").getAsString()),
                    () -> "no bone before it is called " + bone.get("parent")) : mesh.getRoot();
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
