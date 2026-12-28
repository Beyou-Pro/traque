package dev.wyverncraft.api.client;

import dev.wyverncraft.api.WeaponFamily;
import net.neoforged.bus.api.Event;
import net.neoforged.fml.event.IModBusEvent;

import java.util.Map;
import java.util.function.Supplier;

/** On the mod bus of the client, once: tells how each family of weapons looks. */
public final class RegisterWeaponLooksEvent extends Event implements IModBusEvent {
    private final Map<WeaponFamily, WeaponLook> looks;

    public RegisterWeaponLooksEvent(Map<WeaponFamily, WeaponLook> looks) {
        this.looks = looks;
    }

    public void register(Supplier<WeaponFamily> family, WeaponLook look) {
        looks.put(family.get(), look);
    }
}
