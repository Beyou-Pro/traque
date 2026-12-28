package dev.wyverncraft.hub.folk;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.hub.folk.rules.Order;
import dev.wyverncraft.vitals.SupplyItem;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.List;
import java.util.function.Supplier;

/** Everything the game has to know about the people of the hub, except their look. Their menus need no message of our own. */
public final class Folk {
    /** How long the fish soup lasts. */
    private static final int SOUP_MINUTES = 30;

    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, Wyverncraft.ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Wyverncraft.ID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, Wyverncraft.ID);
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, Wyverncraft.ID);

    public static final DeferredHolder<EntityType<?>, EntityType<Townsfolk>> TOWNSFOLK = ENTITIES.register("townsfolk",
            () -> EntityType.Builder.of(Townsfolk::new, MobCategory.MISC)
                    .sized(0.6f, 1.9f).eyeHeight(1.62f).fireImmune().clientTrackingRange(6)
                    .build("wyverncraft:townsfolk"));

    public static final DeferredItem<Item> FISH_SOUP =
            ITEMS.registerItem("fish_soup", properties -> SupplyItem.meal(properties.stacksTo(4), SOUP_MINUTES));
    public static final Supplier<MenuType<CookMenu>> COOK_MENU = MENUS.register("cook", () -> new MenuType<>(CookMenu::new, FeatureFlags.DEFAULT_FLAGS));

    /** See {@link Kitchen}. Only there while the hunter waits for a dish. Kept through death: it was paid. */
    public static final Supplier<AttachmentType<Order>> ORDER = ATTACHMENTS.register("dish_order",
            () -> AttachmentType.builder(() -> Order.of(FISH_SOUP.getId().toString())).serialize(Kitchen.CODEC).copyOnDeath().build());

    private Folk() {}

    public static void register(IEventBus modBus) {
        for (var register : List.of(ENTITIES, ITEMS, MENUS, ATTACHMENTS)) {
            register.register(modBus);
        }
        Roles.register(modBus);
        modBus.addListener(Shop::register);
        modBus.addListener(Dish::register);
        modBus.addListener((EntityAttributeCreationEvent event) -> event.put(TOWNSFOLK.get(), Mob.createMobAttributes().build()));
        modBus.addListener((BuildCreativeModeTabContentsEvent event) -> {
            if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) {
                TownsfolkEgg.all().forEach(event::accept);
            } else if (event.getTabKey() == CreativeModeTabs.FOOD_AND_DRINKS) {
                event.accept(FISH_SOUP);
            }
        });
    }
}
