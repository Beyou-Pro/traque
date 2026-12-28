package dev.wyverncraft.bestiary;

import dev.wyverncraft.hunt.rules.Tally;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;

import java.util.List;

/** What only the server can tell of a species that the player knows. The client reads the rest in its own data. */
public record BeastPage(ResourceLocation species, Tally tally, List<Material> materials) {
    /** @param sources the best one first, never empty */
    public record Material(Item item, List<Source> sources) {
        static final StreamCodec<RegistryFriendlyByteBuf, Material> CODEC = StreamCodec.composite(
                ByteBufCodecs.registry(Registries.ITEM), Material::item,
                Source.CODEC.apply(ByteBufCodecs.list()), Material::sources, Material::new);
    }

    /**
     * One way to get a material.
     *
     * @param part    kind of the part to break, or {@link #CARVING}
     * @param percent chances each time, from 1 to 100
     * @param least   how many come together, up to {@code most}
     */
    public record Source(String part, int percent, int least, int most) {
        /** The dead body. It is not the name of a part. */
        public static final String CARVING = "";

        static final StreamCodec<ByteBuf, Source> CODEC = StreamCodec.composite(ByteBufCodecs.STRING_UTF8, Source::part, ByteBufCodecs.VAR_INT, Source::percent,
                ByteBufCodecs.VAR_INT, Source::least, ByteBufCodecs.VAR_INT, Source::most, Source::new);

        public boolean isCarving() {
            return part.equals(CARVING);
        }
    }

    private static final StreamCodec<ByteBuf, Tally> TALLY =
            StreamCodec.composite(ByteBufCodecs.VAR_INT, Tally::hunts, ByteBufCodecs.FLOAT, Tally::tallest, Tally::new);
    static final StreamCodec<RegistryFriendlyByteBuf, BeastPage> CODEC = StreamCodec.composite(ResourceLocation.STREAM_CODEC, BeastPage::species,
            TALLY, BeastPage::tally, Material.CODEC.apply(ByteBufCodecs.list()), BeastPage::materials, BeastPage::new);
}
