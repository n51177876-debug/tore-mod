package com.thorhammer.network;

import com.thorhammer.ThorHammerMod;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

public record ThorUltimatePayload() implements CustomPayload {
    public static final CustomPayload.Id<ThorUltimatePayload> ID =
        new CustomPayload.Id<>(Identifier.of(ThorHammerMod.MOD_ID, "thor_ultimate"));

    public static final PacketCodec<RegistryByteBuf, ThorUltimatePayload> CODEC =
        PacketCodec.unit(new ThorUltimatePayload());

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
