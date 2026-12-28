package dev.wyverncraft.hub.folk;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.damage.Names;
import dev.wyverncraft.hub.folk.rules.Dish;
import dev.wyverncraft.hub.folk.rules.Order;
import dev.wyverncraft.hub.folk.rules.Role;
import dev.wyverncraft.vitals.SupplyItem;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/** Everything the game has to know about the people of the hub, except their look. Their menus need no message of our own. */
public final class Folk {
    private static final String NAME = "townsfolk";
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, Wyverncraft.ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Wyverncraft.ID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, Wyverncraft.ID);
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, Wyverncraft.ID);

    public static final Supplier<EntityType<Townsfolk>> TOWNSFOLK = ENTITIES.register(NAME,
            () -> EntityType.Builder.of(Townsfolk::new, MobCategory.MISC)
                    .sized(0.6f, 1.9f).eyeHeight(1.62f).fireImmune().clientTrackingRange(6)
                    .build("wyverncraft:townsfolk"));
    public static final Map<Role, DeferredItem<Item>> EGGS = eggs();

    public static final DeferredItem<Item> FISH_SOUP =
            ITEMS.registerItem("fish_soup", properties -> SupplyItem.meal(properties.stacksTo(4), Dish.SOUP_MINUTES));
    public static final Supplier<MenuType<CookMenu>> COOK_MENU = MENUS.register("cook", () -> new MenuType<>(CookMenu::new, FeatureFlags.DEFAULT_FLAGS));

    /** See {@link Kitchen}. Only there while the hunter waits for a dish. Kept through death: it was paid. */
    public static final Supplier<AttachmentType<Order>> ORDER = ATTACHMENTS.register("dish_order",
            () -> AttachmentType.builder(() -> Order.of(Dish.FISH_SOUP)).serialize(Kitchen.CODEC).copyOnDeath().build());

    private Folk() {}

    public static void register(IEventBus modBus) {
        for (var register : List.of(ENTITIES, ITEMS, MENUS, ATTACHMENTS)) {
            register.register(modBus);
        }
        modBus.addListener(Shop::register);
        modBus.addListener((EntityAttributeCreationEvent event) -> event.put(TOWNSFOLK.get(), Mob.createMobAttributes().build()));
        modBus.addListener((BuildCreativeModeTabContentsEvent event) -> {
            if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) {
                EGGS.values().forEach(event::accept);
            } else if (event.getTabKey() == CreativeModeTabs.FOOD_AND_DRINKS) {
                event.accept(FISH_SOUP);
            }
        });
    }

    private static Map<Role, DeferredItem<Item>> eggs() {
        var eggs = new EnumMap<Role, DeferredItem<Item>>(Role.class);
        eggs.put(Role.SMITH, egg(Role.SMITH, 0x6B4A2F, 0x2B2B2E));
        eggs.put(Role.MERCHANT, egg(Role.MERCHANT, 0x2F5D50, 0xD9A860));
        eggs.put(Role.COOK, egg(Role.COOK, 0xE8E0D0, 0xB23A32));
        eggs.put(Role.ANGLER, egg(Role.ANGLER, 0xD8BE7A, 0x3A6A8C));
        eggs.put(Role.CHAMPION, egg(Role.CHAMPION, 0xC98A5E, 0x7A2430));
        return eggs;
    }

    private static DeferredItem<Item> egg(Role role, int shell, int spots) {
        var who = new CompoundTag();
        who.putString("id", Wyverncraft.id(NAME).toString());
        who.putString("Role", Names.of(role));
        return ITEMS.registerItem(Names.of(role) + "_spawn_egg", properties -> new DeferredSpawnEggItem(TOWNSFOLK, shell, spots,
                properties.component(DataComponents.ENTITY_DATA, CustomData.of(who))));
    }
}
