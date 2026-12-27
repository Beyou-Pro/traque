package dev.wyverncraft.net;

import dev.wyverncraft.Wyverncraft;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.item.ItemStack;

/** Server to clients: the weapon this player is equipped with, or that same weapon after some wear. */
public record WeaponChanged(int playerId, ItemStack weapon) implements CustomPacketPayload {
    public static final Type<WeaponChanged> TYPE = new Type<>(Wyverncraft.id("weapon_changed"));
    public static final StreamCodec<RegistryFriendlyByteBuf, WeaponChanged> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, WeaponChanged::playerId,
            ItemStack.OPTIONAL_STREAM_CODEC, WeaponChanged::weapon,
            WeaponChanged::new);

    @Override
    public Type<WeaponChanged> type() {
        return TYPE;
    }
}
