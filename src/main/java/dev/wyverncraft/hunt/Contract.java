package dev.wyverncraft.hunt;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.hunt.rules.Hunt;
import net.minecraft.Util;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.storage.loot.LootTable;
import net.neoforged.neoforge.registries.DataPackRegistryEvent;
import org.jetbrains.annotations.Nullable;

/**
 * A hunt that the board offers, in {@code data/<namespace>/wyverncraft/contract/<name>.json}. Its name is the text
 * {@code contract.<namespace>.<name>}, and what the board says of its reward {@code contract.<namespace>.<name>.reward}. It gives the points of its
 * species, and this loot table on top.
 *
 * @param species a {@link Quarry} with a {@link dev.wyverncraft.beast.BeastSpawning.Habitat habitat}: the site is looked for there
 * @param stars  how dangerous it is, only to tell the hunters
 * @param faints how many times they may die, all together
 */
public record Contract(EntityType<?> species, int stars, int ticks, int faints, ResourceKey<LootTable> reward) {
    public static final ResourceKey<Registry<Contract>> CONTRACTS = ResourceKey.createRegistryKey(Wyverncraft.id("contract"));

    private static final Codec<Contract> CODEC = RecordCodecBuilder.create(fields -> fields.group(
            BuiltInRegistries.ENTITY_TYPE.byNameCodec().fieldOf("species").forGetter(Contract::species),
            Codec.intRange(1, 10).fieldOf("stars").forGetter(Contract::stars),
            ExtraCodecs.POSITIVE_INT.optionalFieldOf("ticks", Hunt.TICKS).forGetter(Contract::ticks),
            ExtraCodecs.NON_NEGATIVE_INT.optionalFieldOf("faints", 2).forGetter(Contract::faints),
            ResourceKey.codec(Registries.LOOT_TABLE).fieldOf("reward").forGetter(Contract::reward)).apply(fields, Contract::new));

    static void register(DataPackRegistryEvent.NewRegistry event) {
        event.dataPackRegistry(CONTRACTS, CODEC, CODEC);
    }

    public static Registry<Contract> all(RegistryAccess registries) {
        return registries.registryOrThrow(CONTRACTS);
    }

    /** Null for one that a data pack took away. */
    @Nullable
    static Contract of(RegistryAccess registries, String id) {
        ResourceLocation name = ResourceLocation.tryParse(id);
        return name == null ? null : all(registries).get(name);
    }

    public static Component name(ResourceLocation id) {
        return Component.translatable(Util.makeDescriptionId("contract", id));
    }

    /** The same for what a save holds, which may be anything. */
    static Component name(String id) {
        ResourceLocation name = ResourceLocation.tryParse(id);
        return name == null ? Component.literal(id) : name(name);
    }

    /** Whether the beast can be reserved and fought for a contract. Made only to look at it: it never enters the world. */
    boolean isHuntable(ServerLevel level) {
        return species.create(level) instanceof Mob beast && beast instanceof Quarry;
    }
}
