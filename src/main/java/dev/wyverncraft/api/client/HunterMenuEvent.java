package dev.wyverncraft.api.client;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ItemLike;
import net.neoforged.bus.api.Event;
import net.neoforged.fml.event.IModBusEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** Fills the menu of the hunter, once, while the client starts. On the bus of the mod. Ours come first. */
public final class HunterMenuEvent extends Event implements IModBusEvent {
    public enum Category { HUNT, EQUIPMENT, SETTINGS }

    /**
     * A line of the menu. Its words are {@code menu.<namespace>.<name>}, then the same with {@code .help} for what it is for, and with
     * {@code .not_now} for why it cannot be used, if that can happen.
     *
     * @param key     that does the same without the menu, or null
     * @param allowed whether it can be used now, asked on each tick
     * @param opens   what it does, from the menu: a screen that goes back to it closes on it
     */
    public record Entry(Category category, ResourceLocation id, Supplier<? extends ItemLike> icon, @Nullable KeyMapping key, BooleanSupplier allowed,
                        Consumer<Screen> opens) {}

    private final List<Entry> entries = new ArrayList<>();

    public void add(Entry entry) {
        entries.add(entry);
    }

    public List<Entry> entries() {
        return Collections.unmodifiableList(entries);
    }
}
