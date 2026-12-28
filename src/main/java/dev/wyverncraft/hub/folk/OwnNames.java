package dev.wyverncraft.hub.folk;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import dev.wyverncraft.Wyverncraft;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/** Roles and dishes as they are written in saves and files: without a namespace they are ours, as in the worlds of before other mods could add any. */
final class OwnNames {
    static final Codec<ResourceLocation> CODEC = Codec.STRING.comapFlatMap(name -> {
        ResourceLocation id = read(name);
        return id == null ? DataResult.error(() -> "Not a name: \"" + name + "\"") : DataResult.success(id);
    }, ResourceLocation::toString);

    private OwnNames() {}

    /** Null for what cannot be the name of anything. */
    @Nullable
    static ResourceLocation read(String name) {
        return ResourceLocation.tryParse(name.indexOf(':') < 0 ? Wyverncraft.ID + ":" + name : name);
    }
}
