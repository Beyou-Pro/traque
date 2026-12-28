package dev.wyverncraft.hub;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.hub.rules.GuildOdds;
import dev.wyverncraft.mixin.SinglePoolElementAccessor;
import dev.wyverncraft.mixin.StructureTemplatePoolAccessor;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * The guild of a village: a Forge, a hunting board and a shop, among its houses. {@code tools/hub/make_guild.py} makes the structures.
 * It joins the houses of the game when a server starts, instead of taking the place of their files, which other mods change too.
 * An abandoned village has none: its houses are others.
 */
@EventBusSubscriber(modid = Wyverncraft.ID)
public final class VillageGuild {
    private static final String FOLDER = "village/", NAME = "_guild";

    private VillageGuild() {}

    @SubscribeEvent
    static void onServerAboutToStart(ServerAboutToStartEvent event) {
        Registry<StructureTemplatePool> pools = event.getServer().registryAccess().registryOrThrow(Registries.TEMPLATE_POOL);
        for (GuildOdds kind : GuildOdds.values()) {
            StructureTemplatePool houses = pools.get(houses(kind));
            if (houses == null) {
                Wyverncraft.LOGGER.warn("No guild in the villages: {} is missing", houses(kind));
                continue;
            }
            StructurePoolElement guild = StructurePoolElement.single(structure(kind).toString()).apply(StructureTemplatePool.Projection.RIGID);
            ((StructureTemplatePoolAccessor) houses).wyverncraft$templates().add(guild);
        }
    }

    public static ResourceLocation houses(GuildOdds kind) {
        return ResourceLocation.withDefaultNamespace("village/" + name(kind) + "/houses");
    }

    public static ResourceLocation structure(GuildOdds kind) {
        return Wyverncraft.id(FOLDER + name(kind) + NAME);
    }

    private static String name(GuildOdds kind) {
        return kind.name().toLowerCase(Locale.ROOT);
    }

    public static boolean isGuild(StructurePoolElement element) {
        return kind(element) != null;
    }

    /** Of which villages this is the guild. Null for anything else. */
    @Nullable
    private static GuildOdds kind(StructurePoolElement element) {
        ResourceLocation id = element instanceof SinglePoolElementAccessor single ? single.wyverncraft$template().left().orElse(null) : null;
        if (id == null || !id.getNamespace().equals(Wyverncraft.ID)) {
            return null;
        }
        return Arrays.stream(GuildOdds.values()).filter(kind -> structure(kind).equals(id)).findFirst().orElse(null);
    }

    /**
     * A village chooses its next house. Left to luck, a guild would nearly never find room among the others. So a village that wants one tries it first,
     * close to its middle, until it stands. The game would also let it have several.
     *
     * @param next the houses, in the order in which they are tried
     * @param pieces what the village already has. The first one is its middle
     */
    public static List<StructurePoolElement> choose(List<StructurePoolElement> next, List<?> pieces) {
        StructurePoolElement guild = next.stream().filter(VillageGuild::isGuild).findFirst().orElse(null);
        if (guild == null) {
            return next;
        }
        List<StructurePoolElement> chosen = new ArrayList<>(next);
        chosen.removeIf(VillageGuild::isGuild);
        if (!pieces.isEmpty() && pieces.getFirst() instanceof PoolElementStructurePiece middle
                && kind(guild).isWanted(RandomSource.create(middle.getPosition().asLong()).nextDouble())
                && pieces.stream().noneMatch(piece -> piece instanceof PoolElementStructurePiece one && isGuild(one.getElement()))) {
            chosen.addFirst(guild);
        }
        return chosen;
    }
}
