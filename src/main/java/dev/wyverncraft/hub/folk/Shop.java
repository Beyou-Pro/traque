package dev.wyverncraft.hub.folk;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.damage.Names;
import dev.wyverncraft.hub.folk.rules.Role;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.neoforged.neoforge.registries.DataPackRegistryEvent;

import java.util.List;
import java.util.Optional;

/** What a role trades, in {@code data/wyverncraft/wyverncraft/shop/<role>.json}. Read when the world opens. The stock never ends. */
public record Shop(List<Trade> trades) {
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

    public static final Codec<Shop> CODEC = ExtraCodecs.nonEmptyList(Trade.CODEC.listOf()).fieldOf("trades").xmap(Shop::new, Shop::trades).codec();

    static void register(DataPackRegistryEvent.NewRegistry event) {
        event.dataPackRegistry(SHOPS, CODEC);
    }

    /** Empty when a data pack took it away. */
    static MerchantOffers offers(RegistryAccess registries, Role role) {
        var offers = new MerchantOffers();
        Shop shop = registries.registryOrThrow(SHOPS).get(Wyverncraft.id(Names.of(role)));
        if (shop != null) {
            shop.trades.forEach(trade -> offers.add(trade.offer()));
        }
        return offers;
    }
}
