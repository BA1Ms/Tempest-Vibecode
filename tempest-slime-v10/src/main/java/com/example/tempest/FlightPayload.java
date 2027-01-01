package com.example.tempest;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record FlightPayload(boolean impact, int speed) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<FlightPayload> TYPE =
			new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath("tempestslime", "flight"));
	public static final StreamCodec<RegistryFriendlyByteBuf, FlightPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.BOOL, FlightPayload::impact,
			ByteBufCodecs.VAR_INT, FlightPayload::speed,
			FlightPayload::new);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
