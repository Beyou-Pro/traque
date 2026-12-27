package dev.wyverncraft.net;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.damage.Names;
import dev.wyverncraft.equipment.Place;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.item.ItemStack;

/** Server to clients: what this player now wears in one slot, or the same weapon after some wear. */
public record EquipmentChanged(int playerId, Place place, ItemStack stack) implements CustomPacketPayload {
    public static final Type<EquipmentChanged> TYPE = new Type<>(Wyverncraft.id("equipment_changed"));
    public static final StreamCodec<RegistryFriendlyByteBuf, EquipmentChanged> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, EquipmentChanged::playerId,
            Names.streamCodec(Place.values()), EquipmentChanged::place,
            ItemStack.OPTIONAL_STREAM_CODEC, EquipmentChanged::stack,
            EquipmentChanged::new);

    @Override
    public Type<EquipmentChanged> type() {
        return TYPE;
    }
}
