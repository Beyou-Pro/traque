package dev.wyverncraft.hub.folk;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.wyverncraft.Wyverncraft;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.neoforged.neoforge.registries.DataPackRegistryEvent;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * What a role trades, in {@code data/<namespace>/wyverncraft/shop/<name>.json}, as many files as wanted. Read when the world opens. The stock never ends.
 *
 * @param role whose trades these are. Without it, the role that has the name of the file.
 */
public record Shop(Optional<ResourceLocation> role, List<Trade> trades) {
    static final ResourceKey<Registry<Shop>> SHOPS = ResourceKey.createRegistryKey(Wyverncraft.id("shop"));

    /** @param pays what the hunter hands over, for {@code gets} */
    public record Trade(ItemCost pays, ItemStack gets) {
        private static final Codec<Trade> CODEC = RecordCodecBuilder.create(fields -> fields.group(
                ItemCost.CODEC.fieldOf("pays").forGetter(Trade::pays),
                ItemStack.STRICT_CODEC.fieldOf("gets").forGetter(Trade::gets)).apply(fields, Trade::new));

        private MerchantOffer offer() {
            return new MerchantOffer(pays, Optional.empty(), gets.copy(), 0, Integer.MAX_VALUE, 0, 0);
        }
    }

    public static final Codec<Shop> CODEC = RecordCodecBuilder.create(fields -> fields.group(
            OwnNames.CODEC.optionalFieldOf("role").forGetter(Shop::role),
            ExtraCodecs.nonEmptyList(Trade.CODEC.listOf()).fieldOf("trades").forGetter(Shop::trades)).apply(fields, Shop::new));

    static void register(DataPackRegistryEvent.NewRegistry event) {
        event.dataPackRegistry(SHOPS, CODEC);
    }

    /** From the file of the role itself, then from the others by name. */
    static MerchantOffers offers(RegistryAccess registries, ResourceLocation role) {
        var offers = new MerchantOffers();
        registries.registryOrThrow(SHOPS).holders().filter(shop -> shop.value().role.orElse(shop.key().location()).equals(role))
                .sorted(Comparator.<Holder.Reference<Shop>, Boolean>comparing(shop -> !shop.key().location().equals(role)).thenComparing(shop -> shop.key().location()))
                .forEach(shop -> shop.value().trades.forEach(trade -> offers.add(trade.offer())));
        return offers;
    }
}
