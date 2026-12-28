package dev.wyverncraft.hub.folk;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.damage.Names;
import dev.wyverncraft.hub.folk.rules.Order;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * The orders of the cook. What was paid stays with the hunter, not with the cook: it is saved in the same file as the emeralds that left the inventory,
 * so that neither a departure nor a crash can lose the dish or give both. Whoever left is served when they come back.
 */
@EventBusSubscriber(modid = Wyverncraft.ID)
public final class Kitchen {
    static final Codec<Order> CODEC = RecordCodecBuilder.create(fields -> fields.group(
            OwnNames.CODEC.xmap(ResourceLocation::toString, ResourceLocation::parse).fieldOf("dish").forGetter(Order::dish),
            Codec.INT.fieldOf("ticks").forGetter(Order::ticks)).apply(fields, Order::new));

    private Kitchen() {}

    static void order(ServerPlayer hunter, Townsfolk cook, Holder.Reference<Dish> asked) {
        Dish dish = asked.value();
        Order.Answer answer = Order.answer(dish.price(), hunter.hasData(Folk.ORDER), cook.isCooking(), hunter.getInventory().countItem(Items.EMERALD));
        if (answer == Order.Answer.ACCEPTED) {
            hunter.getInventory().clearOrCountMatchingItems(stack -> stack.is(Items.EMERALD), dish.price(), hunter.inventoryMenu.getCraftSlots());
            hunter.setData(Folk.ORDER, Order.of(asked.key().location().toString()));
            cook.startCooking();
        }
        hunter.displayClientMessage(Component.translatable("cook.wyverncraft." + Names.of(answer), dish.item().getHoverName()), true);
    }

    /** The dead wait until they are back: they are about to lose their inventory. */
    @SubscribeEvent
    static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer hunter) || !hunter.hasData(Folk.ORDER) || !hunter.isAlive()) {
            return;
        }
        Order order = hunter.getData(Folk.ORDER).tick();
        if (!order.isReady()) {
            hunter.setData(Folk.ORDER, order);
            return;
        }
        hunter.removeData(Folk.ORDER);
        Dish known = hunter.registryAccess().registryOrThrow(Dish.DISHES).get(ResourceLocation.parse(order.dish()));
        if (known == null) {
            // Its mod or its data pack was taken away meanwhile.
            hunter.displayClientMessage(Component.translatable("cook.wyverncraft.unknown"), true);
            return;
        }
        ItemStack dish = known.item().copy();
        hunter.displayClientMessage(Component.translatable("cook.wyverncraft.served", dish.getHoverName()), true);
        if (!hunter.getInventory().add(dish)) {
            hunter.drop(dish, false);
        }
        hunter.level().playSound(null, hunter.getX(), hunter.getY(), hunter.getZ(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.4f, 1.2f);
    }
}
