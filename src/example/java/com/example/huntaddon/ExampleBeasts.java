package com.example.huntaddon;

import com.example.huntaddon.beast.Cairnhorn;
import dev.wyverncraft.beast.GreatBeast;
import dev.wyverncraft.beast.SeveredPart;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

/**
 * A great beast. The rest of it is data: its hit zones, its habitat and its points in data/wyverncraft/data_maps, its loot and its contract in
 * data/huntaddon.
 */
public final class ExampleBeasts {
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, HuntAddon.ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(HuntAddon.ID);

    public static final Supplier<EntityType<Cairnhorn>> CAIRNHORN = ENTITIES.register("cairnhorn",
            () -> EntityType.Builder.of(Cairnhorn::new, MobCategory.MONSTER).sized(1.7f, 2.2f).clientTrackingRange(8).build("huntaddon:cairnhorn"));
    public static final Supplier<EntityType<SeveredPart>> CAIRNHORN_TAIL = ENTITIES.register("cairnhorn_tail",
            () -> EntityType.Builder.<SeveredPart>of(SeveredPart::new, MobCategory.MISC).sized(1.2f, 0.7f)
                    .clientTrackingRange(8).build("huntaddon:cairnhorn_tail"));

    public static final DeferredItem<Item> EGG = ITEMS.registerItem("cairnhorn_spawn_egg",
            properties -> new DeferredSpawnEggItem(CAIRNHORN, 0x6B6F73, 0xD8C9A0, properties));
    public static final DeferredItem<Item> SHARD = ITEMS.registerSimpleItem("cairnhorn_shard");

    private ExampleBeasts() {}

    static void register(IEventBus modBus) {
        ENTITIES.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener((EntityAttributeCreationEvent event) -> event.put(CAIRNHORN.get(), GreatBeast.attributes(300, 0.25).build()));
        modBus.addListener((BuildCreativeModeTabContentsEvent event) -> {
            if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) {
                event.accept(EGG);
            } else if (event.getTabKey() == CreativeModeTabs.INGREDIENTS) {
                event.accept(SHARD);
            }
        });
    }
}
