package dev.wyverncraft.client.hub;

import dev.wyverncraft.api.AddonApi;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.Event;
import net.neoforged.fml.event.IModBusEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

/**
 * On the mod bus, on the client: what a role wears besides its skin, to be known from afar. A role that asks for nothing is a player with the skin
 * {@code assets/<namespace>/textures/entity/townsfolk/<role>.png}.
 */
@AddonApi
public final class RegisterTownsfolkLooksEvent extends Event implements IModBusEvent {
    record Look(Consumer<PartDefinition> parts, Consumer<HumanoidModel<?>> pose) {}

    final Map<ResourceLocation, Look> looks = new HashMap<>();

    RegisterTownsfolkLooksEvent() {}

    /** @param parts adds boxes to the root of the body of a player: to {@code root.getChild("head")}, for one. The skin has free room under y = 32. */
    public void register(ResourceLocation role, Consumer<PartDefinition> parts) {
        register(role, parts, body -> {});
    }

    /** @param pose changes how they stand, after the game did */
    public void register(ResourceLocation role, Consumer<PartDefinition> parts, Consumer<HumanoidModel<?>> pose) {
        looks.put(role, new Look(parts, pose));
    }
}
