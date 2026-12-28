package dev.wyverncraft.armour;

import com.mojang.serialization.Codec;
import dev.wyverncraft.HunterData;
import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.armour.rules.ArmourGroup;
import dev.wyverncraft.armour.rules.ArmourPiece;
import dev.wyverncraft.armour.rules.ArmourSet;
import dev.wyverncraft.armour.rules.Carrier;
import dev.wyverncraft.armour.rules.Jewel;
import dev.wyverncraft.armour.rules.Protection;
import dev.wyverncraft.armour.rules.Reinforcement;
import dev.wyverncraft.armour.rules.Skill;
import dev.wyverncraft.armour.rules.Worn;
import dev.wyverncraft.equipment.Equipment;
import dev.wyverncraft.equipment.Place;
import dev.wyverncraft.equipment.Rarity;
import net.minecraft.Util;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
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
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DataPackRegistryEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;

/** What an item is worth as armour, what is in its sockets, and the skills, sets and groups that data packs define. */
public final class Armour {
    private static final List<EquipmentSlot> SLOTS = List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET);

    /** In {@code data/<namespace>/wyverncraft/skill/<name>.json}. The name of a skill is the text {@code skill.<namespace>.<name>}. */
    public static final ResourceKey<Registry<Skill>> SKILLS = ResourceKey.createRegistryKey(Wyverncraft.id("skill"));
    public static final ResourceKey<Registry<ArmourSet>> SETS = ResourceKey.createRegistryKey(Wyverncraft.id("armour_set"));
    public static final ResourceKey<Registry<ArmourGroup>> GROUPS = ResourceKey.createRegistryKey(Wyverncraft.id("armour_group"));

    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, Wyverncraft.ID);
    /** Also on a weapon or a talisman, for its skills and its sockets. */
    public static final Supplier<DataComponentType<ArmourPiece>> PIECE = component("armour", ArmourData.PIECE, ArmourData.PIECE_STREAM);
    /** From 1 to 12, on a weapon, a piece of armour or a talisman. Read it with {@link Rarity#of}. */
    public static final Supplier<DataComponentType<Integer>> RARITY = component("rarity", Rarity.CODEC, ByteBufCodecs.VAR_INT);
    /** On an item that goes in a socket. */
    public static final Supplier<DataComponentType<Jewel>> JEWEL = component("jewel", ArmourData.JEWEL, ArmourData.JEWEL_STREAM);
    /** The jewels in place, each one under the number of its socket. Read it with {@link #jewels}. */
    public static final Supplier<DataComponentType<ItemContainerContents>> JEWELS =
            component("jewels", ItemContainerContents.CODEC, ItemContainerContents.STREAM_CODEC);
    public static final Supplier<DataComponentType<Reinforcement>> REINFORCEMENT =
            component("reinforcement", ArmourData.REINFORCEMENT, ArmourData.REINFORCEMENT_STREAM);
    /** Read it with {@link #reinforced}. */
    public static final Supplier<DataComponentType<Reinforcement.State>> REINFORCED =
            component("reinforced", ArmourData.REINFORCED, ArmourData.REINFORCED_STREAM);

    private static final DeferredRegister<ArmorMaterial> MATERIALS = DeferredRegister.create(Registries.ARMOR_MATERIAL, Wyverncraft.ID);
    /** Shared by all our pieces: the game asks for one, but only its sound is used. */
    static final DeferredHolder<ArmorMaterial, ArmorMaterial> MATERIAL = MATERIALS.register("hunting", () -> new ArmorMaterial(Map.of(), 0,
            SoundEvents.ARMOR_EQUIP_LEATHER, () -> Ingredient.EMPTY, List.of(new ArmorMaterial.Layer(Wyverncraft.id("hunting"))), 0, 0));

    /** The last total of a player, and what it was made of: it is added up again only when that changes. */
    public record Known(List<Worn.Source> sources, Worn worn) {
        public static final Known NOTHING = new Known(List.of(), Worn.NOTHING);
    }

    private Armour() {}

    private static <T> Supplier<DataComponentType<T>> component(String name, Codec<T> codec, StreamCodec<? super RegistryFriendlyByteBuf, T> packets) {
        return COMPONENTS.registerComponentType(name, type -> type.persistent(codec).networkSynchronized(packets));
    }

    public static void register(IEventBus modBus) {
        COMPONENTS.register(modBus);
        MATERIALS.register(modBus);
        // Clients get them too, for the tooltips and for what they do before the server answers.
        modBus.addListener((DataPackRegistryEvent.NewRegistry event) -> {
            event.dataPackRegistry(SKILLS, ArmourData.SKILL, ArmourData.SKILL);
            event.dataPackRegistry(SETS, ArmourData.SET, ArmourData.SET);
            event.dataPackRegistry(GROUPS, ArmourData.GROUP, ArmourData.GROUP);
        });
    }

    /** With what its reinforcement adds. Null for an item that is not armour of ours. */
    @Nullable
    public static ArmourPiece piece(ItemStack stack) {
        ArmourPiece piece = stack.get(PIECE.get());
        Reinforcement reinforcement = stack.get(REINFORCEMENT.get());
        int level = reinforced(stack).level();
        return piece == null || reinforcement == null || level == 0 ? piece : new ArmourPiece(piece.defence() + level * reinforcement.defence(),
                piece.resistances(), piece.skills(), piece.set(), piece.groups(), piece.sockets());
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

    /** How far this piece has been reinforced. */
    public static Reinforcement.State reinforced(ItemStack stack) {
        Reinforcement reinforcement = stack.get(REINFORCEMENT.get());
        Reinforcement.State state = stack.get(REINFORCED.get());
        return reinforcement == null || state == null ? Reinforcement.State.NEW : reinforcement.clamp(state);
    }

    /** Copies of the jewels in the sockets, empty stacks where there is none. */
    public static List<ItemStack> jewels(ItemStack stack) {
        ArmourPiece piece = stack.get(PIECE.get());
        var kept = stack.getOrDefault(JEWELS.get(), ItemContainerContents.EMPTY);
        List<ItemStack> jewels = new ArrayList<>();
        for (int i = 0; i < Math.max(piece == null ? 0 : piece.sockets().size(), kept.getSlots()); i++) {
            jewels.add(i < kept.getSlots() ? kept.getStackInSlot(i) : ItemStack.EMPTY);
        }
        return jewels;
    }

    /** What the place of an item in the equipment lets it give. */
    public static Carrier carrier(ItemStack stack) {
        Place place = Place.of(stack);
        return place == Place.WEAPON ? Carrier.WEAPON : place == Place.TALISMAN ? Carrier.TALISMAN : Carrier.ARMOUR;
    }

    /** An item that a player wears, and what it counts for. */
    public record Equipped(ItemStack stack, Worn.Source source) {}

    private static void add(List<Equipped> equipped, Carrier carrier, ItemStack stack, @Nullable ArmourPiece piece) {
        if (piece != null) {
            List<Jewel> jewels = new ArrayList<>();
            if (stack.has(JEWELS.get())) {
                var inPlace = jewels(stack);
                for (int i = 0; i < piece.sockets().size(); i++) {
                    Jewel jewel = inPlace.get(i).get(JEWEL.get());
                    if (jewel != null && piece.sockets().get(i).accepts(jewel)) {
                        jewels.add(jewel);
                    }
                }
            }
            equipped.add(new Equipped(stack, new Worn.Source(carrier, piece, jewels)));
        }
    }

    /** From head to foot, then the weapon, the belt and the talisman. */
    public static List<Equipped> equipped(Player player) {
        List<Equipped> equipped = new ArrayList<>();
        for (EquipmentSlot slot : SLOTS) {
            ItemStack stack = player.getItemBySlot(slot);
            add(equipped, Carrier.ARMOUR, stack, piece(stack, slot));
        }
        for (Place place : Place.values()) {
            ItemStack stack = Equipment.of(player).get(place);
            add(equipped, carrier(stack), stack, piece(stack));
        }
        return equipped;
    }

    /** All that this player wears, both on the server and on the clients that see the player. */
    public static Worn worn(Player player) {
        List<Worn.Source> sources = equipped(player).stream().map(Equipped::source).toList();
        Known known = player.getData(HunterData.WORN);
        if (!known.sources().equals(sources)) {
            known = new Known(sources, Worn.of(sources, catalogue(player.registryAccess())));
            player.setData(HunterData.WORN, known);
        }
        return known.worn();
    }

    public static Worn.Catalogue catalogue(RegistryAccess registries) {
        return new Worn.Catalogue() {
            @Override
            public Skill skill(String id) {
                return find(SKILLS, id);
            }

            @Override
            public ArmourSet set(String id) {
                return find(SETS, id);
            }

            @Override
            public ArmourGroup group(String id) {
                return find(GROUPS, id);
            }

            private <T> T find(ResourceKey<Registry<T>> registry, String id) {
                return registries.registry(registry).map(known -> known.get(ResourceLocation.parse(id))).orElse(null);
            }
        };
    }

    public static MutableComponent skillName(String skill) {
        return name("skill", skill);
    }

    public static MutableComponent setName(String set) {
        return name("armour_set", set);
    }

    public static MutableComponent groupName(String group) {
        return name("armour_group", group);
    }

    private static MutableComponent name(String kind, String id) {
        return Component.translatable(Util.makeDescriptionId(kind, ResourceLocation.parse(id)));
    }
}
