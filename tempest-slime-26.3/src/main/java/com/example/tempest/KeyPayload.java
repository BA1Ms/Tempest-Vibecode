package com.example.tempest;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record KeyPayload(int action) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<KeyPayload> TYPE =
			new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath("tempestslime", "key"));
	public static final StreamCodec<RegistryFriendlyByteBuf, KeyPayload> CODEC =
			StreamCodec.composite(ByteBufCodecs.VAR_INT, KeyPayload::action, KeyPayload::new);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
