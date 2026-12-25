package dev.traque.dummy;

import dev.traque.Traque;
import dev.traque.client.dummy.DamageNumbers;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

/** Everything the game has to know about the training dummy, except its look. */
public final class TrainingDummies {
    private static final String PROTOCOL = "1";
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, Traque.ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Traque.ID);

    public static final Supplier<EntityType<TrainingDummy>> ENTITY = ENTITIES.register("training_dummy",
            () -> EntityType.Builder.of(TrainingDummy::new, MobCategory.MISC)
                    .sized(0.8f, 1.9f).eyeHeight(1.6f).fireImmune().clientTrackingRange(4)
                    .build("traque:training_dummy"));
    public static final DeferredItem<Item> ITEM = ITEMS.register("training_dummy",
            () -> new TrainingDummyItem(new Item.Properties().stacksTo(16)));

    private TrainingDummies() {}

    public static void register(IEventBus modBus) {
        ENTITIES.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener((EntityAttributeCreationEvent event) ->
                event.put(ENTITY.get(), LivingEntity.createLivingAttributes().build()));
        modBus.addListener((BuildCreativeModeTabContentsEvent event) -> {
            if (event.getTabKey() == CreativeModeTabs.COMBAT) {
                event.accept(ITEM);
            }
        });
        modBus.addListener(TrainingDummies::registerPackets);
    }

    /** The lambda body only runs on clients, so a dedicated server never loads the client class. */
    private static void registerPackets(RegisterPayloadHandlersEvent event) {
        event.registrar(PROTOCOL).playToClient(DamageShown.TYPE, DamageShown.CODEC,
                (message, context) -> DamageNumbers.show(message));
    }
}
