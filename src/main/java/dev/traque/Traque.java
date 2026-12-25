package dev.traque;

import com.mojang.logging.LogUtils;
import dev.traque.net.TraqueNetwork;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.slf4j.Logger;

import java.util.function.Supplier;

@Mod(Traque.ID)
public final class Traque {
    public static final String ID = "traque";
    public static final Logger LOGGER = LogUtils.getLogger();

    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, ID);

    /** Server game time at which the player may swing again. Not saved: it only matters while playing. */
    public static final Supplier<AttachmentType<Long>> NEXT_SWING =
            ATTACHMENTS.register("next_swing", () -> AttachmentType.builder(() -> 0L).build());

    public Traque(IEventBus modBus) {
        ATTACHMENTS.register(modBus);
        modBus.addListener(TraqueNetwork::register);
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(ID, path);
    }
}
