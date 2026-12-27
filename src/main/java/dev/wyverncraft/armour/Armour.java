package dev.wyverncraft.armour;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.armour.rules.ArmourPiece;
import dev.wyverncraft.armour.rules.ArmourSet;
import dev.wyverncraft.armour.rules.Protection;
import dev.wyverncraft.armour.rules.Worn;
import dev.wyverncraft.damage.Names;
import dev.wyverncraft.damage.rules.Element;
import dev.wyverncraft.equipment.Equipment;
import dev.wyverncraft.equipment.Place;
import io.netty.buffer.ByteBuf;
import net.minecraft.Util;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.Registry;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DataPackRegistryEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;

/** What an item is worth as armour, and the skills and sets that data packs define. */
public final class Armour {
    /** Far above any use, and low enough for every sum. */
    private static final int MOST_DEFENCE = 1000, MOST_LEVELS = 100;

    private static final List<EquipmentSlot> SLOTS = List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET);

    /** A skill, in {@code data/<namespace>/wyverncraft/skill/<name>.json}. Its name is the text {@code skill.<namespace>.<name>}. */
    public record Skill(int maxLevel) {}

    private static final Codec<String> ID = ResourceLocation.CODEC.xmap(ResourceLocation::toString, ResourceLocation::parse);
    private static final Codec<Map<String, Integer>> LEVELS = Codec.unboundedMap(ID, Codec.intRange(1, MOST_LEVELS));
    static final Codec<ArmourPiece> CODEC = RecordCodecBuilder.create(fields -> fields.group(
            Codec.intRange(0, MOST_DEFENCE).optionalFieldOf("defence", 0).forGetter(ArmourPiece::defence),
            Codec.unboundedMap(Names.codec(Element.values()), Codec.intRange(-100, 100)).optionalFieldOf("resistances", Map.of())
                    .forGetter(ArmourPiece::resistances),
            LEVELS.optionalFieldOf("skills", Map.of()).forGetter(ArmourPiece::skills),
            ID.optionalFieldOf("set").forGetter(ArmourPiece::set)).apply(fields, ArmourPiece::new));
    static final StreamCodec<ByteBuf, ArmourPiece> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, ArmourPiece::defence,
            ByteBufCodecs.map(HashMap::new, Names.streamCodec(Element.values()), ByteBufCodecs.VAR_INT), ArmourPiece::resistances,
            ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.VAR_INT), ArmourPiece::skills,
            ByteBufCodecs.optional(ByteBufCodecs.STRING_UTF8), ArmourPiece::set,
            ArmourPiece::new);

    static final Codec<Skill> SKILL_CODEC = RecordCodecBuilder.create(fields -> fields.group(
            Codec.intRange(1, MOST_LEVELS).fieldOf("max_level").forGetter(Skill::maxLevel)).apply(fields, Skill::new));
    static final Codec<ArmourSet> SET_CODEC = RecordCodecBuilder.create(fields -> fields.group(
            RecordCodecBuilder.<ArmourSet.Bonus>create(bonus -> bonus.group(
                    Codec.intRange(2, 6).fieldOf("pieces").forGetter(ArmourSet.Bonus::pieces),
                    LEVELS.fieldOf("skills").forGetter(ArmourSet.Bonus::skills)).apply(bonus, ArmourSet.Bonus::new))
                    .listOf().optionalFieldOf("bonuses", List.of()).forGetter(ArmourSet::bonuses)).apply(fields, ArmourSet::new));

    public static final ResourceKey<Registry<Skill>> SKILLS = ResourceKey.createRegistryKey(Wyverncraft.id("skill"));
    public static final ResourceKey<Registry<ArmourSet>> SETS = ResourceKey.createRegistryKey(Wyverncraft.id("armour_set"));

    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, Wyverncraft.ID);
    public static final Supplier<DataComponentType<ArmourPiece>> PIECE = COMPONENTS.registerComponentType("armour",
            type -> type.persistent(CODEC).networkSynchronized(STREAM_CODEC));

    private static final DeferredRegister<ArmorMaterial> MATERIALS = DeferredRegister.create(Registries.ARMOR_MATERIAL, Wyverncraft.ID);
    /** Shared by all our pieces: the game asks for one, but only its sound is used. */
    static final DeferredHolder<ArmorMaterial, ArmorMaterial> MATERIAL = MATERIALS.register("hunting", () -> new ArmorMaterial(Map.of(), 0,
            SoundEvents.ARMOR_EQUIP_LEATHER, () -> Ingredient.EMPTY, List.of(new ArmorMaterial.Layer(Wyverncraft.id("hunting"))), 0, 0));

    private Armour() {}

    public static void register(IEventBus modBus) {
        COMPONENTS.register(modBus);
        MATERIALS.register(modBus);
        // Clients get them too, for the tooltips.
        modBus.addListener((DataPackRegistryEvent.NewRegistry event) -> {
            event.dataPackRegistry(SKILLS, SKILL_CODEC, SKILL_CODEC);
            event.dataPackRegistry(SETS, SET_CODEC, SET_CODEC);
        });
    }

    /** Null for an item that is not armour of ours. */
    @Nullable
    public static ArmourPiece piece(ItemStack stack) {
        return stack.get(PIECE.get());
    }

    /** The same for an item of the game or of another mod that is worn there, from its own numbers. Its enchantments do not count. */
    @Nullable
    public static ArmourPiece piece(ItemStack stack, EquipmentSlot slot) {
        ArmourPiece ours = piece(stack);
        if (ours != null) {
            return ours;
        }
        double[] sums = new double[2];
        stack.getAttributeModifiers().forEach(slot, (attribute, modifier) -> {
            if (modifier.operation() == AttributeModifier.Operation.ADD_VALUE) {
                sums[0] += attribute.is(Attributes.ARMOR) ? modifier.amount() : 0;
                sums[1] += attribute.is(Attributes.ARMOR_TOUGHNESS) ? modifier.amount() : 0;
            }
        });
        int defence = Protection.vanillaDefence(sums[0], sums[1]);
        return defence > 0 ? new ArmourPiece(defence, Map.of(), Map.of(), Optional.empty()) : null;
    }

    /** All that this player wears, both on the server and on the clients that see the player. */
    public static Worn worn(Player player) {
        List<ArmourPiece> pieces = new ArrayList<>();
        for (EquipmentSlot slot : SLOTS) {
            pieces.add(piece(player.getItemBySlot(slot), slot));
        }
        for (Place place : List.of(Place.BELT, Place.TALISMAN)) {
            pieces.add(piece(Equipment.of(player).get(place)));
        }
        pieces.removeIf(Objects::isNull);
        var registries = player.registryAccess();
        return Worn.of(pieces, skill -> maxLevel(registries, skill), set -> set(registries, set).orElse(null));
    }

    /** 0 for a skill that no data pack defines. */
    public static int maxLevel(RegistryAccess registries, String skill) {
        return registries.registry(SKILLS).map(skills -> skills.get(ResourceLocation.parse(skill))).map(Skill::maxLevel).orElse(0);
    }

    public static Optional<ArmourSet> set(RegistryAccess registries, String set) {
        return registries.registry(SETS).map(sets -> sets.get(ResourceLocation.parse(set)));
    }

    public static MutableComponent skillName(String skill) {
        return Component.translatable(Util.makeDescriptionId("skill", ResourceLocation.parse(skill)));
    }

    public static MutableComponent setName(String set) {
        return Component.translatable(Util.makeDescriptionId("armour_set", ResourceLocation.parse(set)));
    }
}
