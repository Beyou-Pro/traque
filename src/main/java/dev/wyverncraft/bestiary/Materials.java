package dev.wyverncraft.bestiary;

import dev.wyverncraft.beast.BeastPart;
import dev.wyverncraft.beast.GreatBeast;
import dev.wyverncraft.beast.carving.Rewards;
import dev.wyverncraft.beast.rules.BodyPart;
import dev.wyverncraft.bestiary.BeastPage.Material;
import dev.wyverncraft.bestiary.BeastPage.Source;
import dev.wyverncraft.bestiary.rules.Odds;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.ReloadableServerRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Server side. Which materials each species gives, and from where, found out from its loot tables whatever a datapack has made of them. */
public final class Materials {
    private static final long SEED = 5;

    /** The loot tables that the answers below come from. The server has new ones after each {@code /reload}. */
    @Nullable
    private static ReloadableServerRegistries.Holder tables;
    private static final Map<EntityType<?>, List<Material>> FOUND = new HashMap<>();

    private Materials() {}

    /** Without luck. The materials of the game itself come last. */
    public static List<Material> of(ServerPlayer player, EntityType<?> species) {
        MinecraftServer server = player.server;
        if (tables != server.reloadableRegistries()) {
            tables = server.reloadableRegistries();
            FOUND.clear();
        }
        List<Material> known = FOUND.get(species);
        if (known == null) {
            known = species.create(player.serverLevel()) instanceof GreatBeast<?, ?> beast ? find(player, beast) : List.of();
            FOUND.put(species, known);
        }
        return known;
    }

    private static List<Material> find(ServerPlayer player, GreatBeast<?, ?> beast) {
        Map<Item, List<Source>> found = new HashMap<>();
        if (beast.species().carvings() > 0) {
            add(found, player, beast, BodyPart.BODY.name(), Source.CARVING);
        }
        beast.species().parts().stream().filter(part -> part.strength() < Float.POSITIVE_INFINITY).map(BeastPart::kind).distinct()
                .forEach(kind -> add(found, player, beast, kind.name(), kind.name()));
        List<Material> materials = new ArrayList<>();
        found.forEach((item, sources) -> materials.add(new Material(item, sources.stream()
                .sorted(Comparator.comparingInt(Source::percent).thenComparingInt(source -> source.least() + source.most()).reversed()).toList())));
        materials.sort(Comparator.<Material, Boolean>comparing(material -> name(material).getNamespace().equals(ResourceLocation.DEFAULT_NAMESPACE))
                .thenComparing(Comparator.comparingInt(Materials::carved).reversed()).thenComparing(Materials::name));
        return List.copyOf(materials);
    }

    private static void add(Map<Item, List<Source>> found, ServerPlayer player, GreatBeast<?, ?> beast, String loot, String part) {
        LootTable table = player.server.reloadableRegistries().getLootTable(Rewards.table(EntityType.getKey(beast.getType()).withSuffix("_" + loot)));
        LootParams params = new LootParams.Builder(player.serverLevel()).withParameter(LootContextParams.THIS_ENTITY, player)
                .withParameter(LootContextParams.ORIGIN, player.position()).create(LootContextParamSets.GIFT);
        RandomSource random = RandomSource.create(SEED);
        Map<Item, Odds> odds = new LinkedHashMap<>();
        for (int i = 0; i < Odds.TRIES; i++) {
            table.getRandomItems(params, random).stream().filter(stack -> !stack.isEmpty())
                    .collect(Collectors.toMap(ItemStack::getItem, ItemStack::getCount, Integer::sum))
                    .forEach((item, count) -> odds.computeIfAbsent(item, any -> new Odds()).found(count));
        }
        odds.forEach((item, seen) -> found.computeIfAbsent(item, any -> new ArrayList<>())
                .add(new Source(part, seen.percent(Odds.TRIES), seen.least(), seen.most())));
    }

    /** Chances of getting it from the body, 0 when it only comes from what breaks. */
    private static int carved(Material material) {
        return material.sources().stream().filter(Source::isCarving).mapToInt(Source::percent).findFirst().orElse(0);
    }

    private static ResourceLocation name(Material material) {
        return BuiltInRegistries.ITEM.getKey(material.item());
    }
}
